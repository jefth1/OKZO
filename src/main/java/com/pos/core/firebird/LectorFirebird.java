package com.pos.core.firebird;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Lee las tablas de una base de Firebird 2 (archivo {@code .fdb}, formato ODS 11) directo del archivo: sin Firebird
 * instalado, sin contraseña y sin escribir nada en él. Sirve para traer el catálogo de otro punto de venta.
 *
 * <p>Solo lee lo que hace falta para eso: textos, números, fechas quedan fuera (valen null) igual que los BLOB. De cada
 * registro toma la última versión confirmada, como lo vería el otro programa; lo borrado no aparece.
 *
 * <p>Los números de las posiciones son los del formato en disco (ods.h de Firebird). Todo es «little endian».
 */
public final class LectorFirebird implements AutoCloseable {

    /** El archivo no es una base que se pueda leer aquí (otra versión, incompleto o dañado). */
    public static final class FormatoException extends IOException {

        private static final long serialVersionUID = 1L;

        FormatoException(String mensaje) {
            super(mensaje);
        }
    }

    private static final int PAGINA_ENCABEZADO = 1;
    private static final int PAGINA_DATOS = 5;
    private static final int PAGINA_BLOB = 8;
    /** ODS 11 de Firebird: el bit alto dice que es Firebird y no InterBase. */
    private static final int ODS_FIREBIRD_2 = 0x800B;

    // Banderas de un registro
    private static final int BORRADO = 1;
    private static final int VERSION_VIEJA = 2;
    private static final int FRAGMENTO = 4;
    private static final int INCOMPLETO = 8;
    private static final int BLOB = 16;
    /** En un registro: su versión anterior está como diferencias. En un BLOB: es corrido (sin segmentos). */
    private static final int DIFERENCIAS = 32;
    private static final int CONFIRMADA = 3;

    // Tablas del sistema
    private static final int RDB_PAGES = 0;
    private static final int RDB_RELATION_FIELDS = 5;
    private static final int RDB_RELATIONS = 6;
    private static final int RDB_FORMATS = 8;

    private static final int PAGINAS_EN_MEMORIA = 256;
    private static final Charset TEXTO = Charset.forName("windows-1252");

    private record Registro(long tx, int paginaAnterior, int lineaAnterior, int banderas, int formato, byte[] datos) {
    }

    private record Columna(int id, String nombre) {
    }

    /** Cómo está guardado un campo dentro del registro. */
    private record Campo(int tipo, int escala, int largo, int desde) {
    }

    private interface AlRegistro {
        void leer(int formato, byte[] datos) throws IOException;
    }

    private final FileChannel canal;
    private final int tamano;
    private final int registrosPorPagina;
    private final int paginasPorPuntero;
    private final Map<Integer, byte[]> cache = new LinkedHashMap<>(64, 0.75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, byte[]> e) {
            return size() > PAGINAS_EN_MEMORIA;
        }
    };
    /** Páginas de punteros de cada tabla, en orden. */
    private final Map<Integer, List<Integer>> punteros = new HashMap<>();
    /** Páginas con el estado de las transacciones, en orden. */
    private final List<Integer> transacciones = new ArrayList<>();
    private final Map<String, Integer> tablas = new HashMap<>();
    private final Map<String, List<Columna>> columnas = new HashMap<>();
    private final Map<Long, List<Campo>> formatos = new HashMap<>();

    /** ¿El archivo empieza como una base de Firebird o InterBase, de cualquier versión? */
    public static boolean esFirebird(byte[] inicio) {
        if (inicio.length < 20 || inicio[0] != PAGINA_ENCABEZADO) {
            return false;
        }
        int tamano = u16(inicio, 16);
        return tamano >= 1024 && Integer.bitCount(tamano) == 1 && (u16(inicio, 18) & 0x7FFF) < 100;
    }

    public LectorFirebird(Path archivo) throws IOException {
        canal = FileChannel.open(archivo, StandardOpenOption.READ);
        try {
            byte[] inicio = leer(0, 40);
            if (!esFirebird(inicio)) {
                throw new FormatoException("no es una base de Firebird");
            }
            if (u16(inicio, 18) != ODS_FIREBIRD_2) {
                throw new FormatoException("es de otra versión de Firebird (ODS " + (u16(inicio, 18) & 0x7FFF) + ")");
            }
            tamano = u16(inicio, 16);
            registrosPorPagina = (tamano - 28) / 17;
            paginasPorPuntero = (tamano - 32) * 8 / 34;
            leerEstructura(i32(inicio, 20));
        } catch (IOException | RuntimeException e) {
            canal.close();
            throw danado(e);
        }
    }

    @Override
    public void close() throws IOException {
        canal.close();
    }

    public boolean tiene(String tabla) {
        return tablas.containsKey(tabla) && columnas.containsKey(tabla);
    }

    /**
     * Pasa cada registro vigente de la tabla: columna → valor. Los textos son {@link String}, los números
     * {@link Double}; null si está vacío o es de un tipo que no se lee.
     */
    public void leer(String tabla, Consumer<Map<String, Object>> alRegistro) throws IOException {
        if (!tiene(tabla)) {
            throw new FormatoException("no tiene la tabla " + tabla);
        }
        int relacion = tablas.get(tabla);
        List<Columna> suyas = columnas.get(tabla);
        try {
            recorrer(relacion, (formato, datos) -> {
                List<Campo> campos = formatos.get(clave(relacion, formato));
                if (campos == null) {
                    throw new FormatoException("falta el formato " + formato + " de " + tabla);
                }
                Map<String, Object> fila = new HashMap<>();
                for (Columna c : suyas) {
                    boolean vacio = c.id() >= campos.size() || (datos[c.id() / 8] >> (c.id() % 8) & 1) == 1;
                    fila.put(c.nombre(), vacio ? null : valor(datos, campos.get(c.id())));
                }
                alRegistro.accept(fila);
            });
        } catch (RuntimeException e) {
            throw danado(e);
        }
    }

    /** Un archivo cortado o dañado se nota como un índice fuera de lugar: se dice así, no como un error del programa. */
    private static IOException danado(Exception e) {
        if (e instanceof IOException io) {
            return io;
        }
        if (e instanceof IndexOutOfBoundsException || e instanceof NegativeArraySizeException
                || e instanceof NullPointerException) {
            FormatoException f = new FormatoException("está incompleto o dañado");
            f.initCause(e);
            return f;
        }
        throw (RuntimeException) e;
    }

    // ---------- Estructura ----------

    private void leerEstructura(int primeraDePaginas) throws IOException {
        // RDB$PAGES dice dónde están las páginas de punteros (4) de cada tabla y las de transacciones (3). Aún no se puede
        // saber qué transacción se confirmó: se leen todos sus registros
        Map<Integer, TreeMap<Integer, Integer>> porTabla = new HashMap<>();
        TreeMap<Integer, Integer> estados = new TreeMap<>();
        Set<Integer> vistas = new HashSet<>();
        for (int p = primeraDePaginas; p != 0 && vistas.add(p); p = i32(pagina(p), 20)) {
            recorrerPuntero(p, false, (formato, d) -> {
                int tipo = i16(d, 16);
                if (tipo == 4) {
                    porTabla.computeIfAbsent(i16(d, 8), k -> new TreeMap<>()).put(i32(d, 12), i32(d, 4));
                } else if (tipo == 3) {
                    estados.put(i32(d, 12), i32(d, 4));
                }
            });
        }
        porTabla.forEach((tabla, paginas) -> punteros.put(tabla, List.copyOf(paginas.values())));
        punteros.putIfAbsent(RDB_PAGES, List.copyOf(vistas));
        transacciones.addAll(estados.values());

        recorrer(RDB_RELATIONS, (f, d) -> tablas.put(nombre(d, 42), i16(d, 32)));
        recorrer(RDB_RELATION_FIELDS, (f, d) -> columnas.computeIfAbsent(nombre(d, 35), k -> new ArrayList<>())
                .add(new Columna(i16(d, 306), nombre(d, 4))));
        recorrer(RDB_FORMATS, (f, d) -> {
            byte[] descripcion = blob(RDB_FORMATS, d, 8);
            List<Campo> campos = new ArrayList<>();
            for (int i = 0; i + 12 <= descripcion.length; i += 12) {
                campos.add(new Campo(descripcion[i], descripcion[i + 1], u16(descripcion, i + 2), i32(descripcion, i + 8)));
            }
            formatos.put(clave(i16(d, 4), i16(d, 6)), campos);
        });
    }

    private static long clave(int relacion, int formato) {
        return (long) relacion << 16 | formato;
    }

    private static String nombre(byte[] d, int desde) {
        return new String(d, desde, 31, StandardCharsets.ISO_8859_1).replace('\0', ' ').trim();
    }

    // ---------- Registros ----------

    private void recorrer(int relacion, AlRegistro alRegistro) throws IOException {
        for (int p : punteros.getOrDefault(relacion, List.of())) {
            recorrerPuntero(p, true, alRegistro);
        }
    }

    private void recorrerPuntero(int puntero, boolean soloConfirmados, AlRegistro alRegistro) throws IOException {
        byte[] indice = pagina(puntero);
        int cuantas = u16(indice, 24);
        for (int i = 0; i < cuantas; i++) {
            int numero = i32(indice, 32 + 4 * i);
            if (numero == 0) {
                continue;
            }
            int lineas = u16(pagina(numero), 22);
            for (int l = 0; l < lineas; l++) {
                byte[] crudo = linea(numero, l);
                if (crudo == null || (u16(crudo, 10) & (VERSION_VIEJA | FRAGMENTO | BLOB)) != 0) {
                    continue;
                }
                Registro r = registro(crudo);
                if (soloConfirmados) {
                    r = confirmado(r);
                }
                if (r != null && (r.banderas() & BORRADO) == 0) {
                    alRegistro.leer(r.formato(), r.datos());
                }
            }
        }
    }

    /** La versión más nueva cuya transacción se confirmó, o null si ninguna (un alta que se canceló). */
    private Registro confirmado(Registro r) throws IOException {
        Registro actual = r;
        for (int vueltas = 0; estado(actual.tx()) != CONFIRMADA; vueltas++) {
            byte[] crudo = actual.paginaAnterior() == 0 || vueltas > 1000 ? null
                    : linea(actual.paginaAnterior(), actual.lineaAnterior());
            if (crudo == null) {
                return null;
            }
            Registro anterior = registro(crudo);
            actual = (actual.banderas() & DIFERENCIAS) == 0 ? anterior : new Registro(anterior.tx(),
                    anterior.paginaAnterior(), anterior.lineaAnterior(), anterior.banderas(), anterior.formato(),
                    conDiferencias(actual.datos(), anterior.datos()));
        }
        return actual;
    }

    private int estado(long tx) throws IOException {
        int porPagina = (tamano - 20) * 4;
        int pagina = (int) (tx / porPagina);
        if (tx == 0 || pagina >= transacciones.size()) {
            return CONFIRMADA; // la 0 es la que creó la base
        }
        int resto = (int) (tx % porPagina);
        return pagina(transacciones.get(pagina))[20 + resto / 4] >> 2 * (resto % 4) & 3;
    }

    /** Un renglón de una página de datos (registro, fragmento o BLOB), o null si ese lugar está libre. */
    private byte[] linea(int numero, int linea) throws IOException {
        byte[] p = pagina(numero);
        if (p[0] != PAGINA_DATOS || linea >= u16(p, 22)) {
            return null;
        }
        int desde = u16(p, 24 + 4 * linea);
        int largo = u16(p, 26 + 4 * linea);
        return desde == 0 || largo == 0 ? null : java.util.Arrays.copyOfRange(p, desde, desde + largo);
    }

    private Registro registro(byte[] crudo) throws IOException {
        ByteArrayOutputStream datos = new ByteArrayOutputStream();
        byte[] parte = crudo;
        // Un registro que no cupo en su página sigue en otra, por fragmentos
        for (int vueltas = 0; ; vueltas++) {
            boolean sigue = (u16(parte, 10) & INCOMPLETO) != 0;
            descomprimir(parte, sigue ? 22 : 13, datos);
            if (!sigue) {
                break;
            }
            parte = vueltas > 1000 ? null : linea(i32(parte, 16), u16(parte, 20));
            if (parte == null) {
                throw new FormatoException("está incompleto o dañado");
            }
        }
        return new Registro(Integer.toUnsignedLong(i32(crudo, 0)), i32(crudo, 4), u16(crudo, 8), u16(crudo, 10),
                crudo[12] & 0xFF, datos.toByteArray());
    }

    /** n positivo: siguen n bytes tal cual. n negativo: el byte que sigue se repite -n veces. */
    private static void descomprimir(byte[] b, int desde, ByteArrayOutputStream salida) {
        int i = desde;
        while (i < b.length) {
            int n = b[i++];
            if (n > 0) {
                int hay = Math.min(n, b.length - i);
                salida.write(b, i, hay);
                i += hay;
            } else if (n < 0 && i < b.length) {
                for (int k = 0; k < -n; k++) {
                    salida.write(b[i]);
                }
                i++;
            }
        }
    }

    /** La versión anterior, a partir de la nueva: n positivo cambia n bytes; n negativo deja -n como están. */
    private static byte[] conDiferencias(byte[] nuevo, byte[] diferencias) {
        byte[] r = nuevo.clone();
        int donde = 0;
        int i = 0;
        while (i < diferencias.length) {
            int n = diferencias[i++];
            if (n > 0) {
                int hay = Math.min(n, Math.min(diferencias.length - i, r.length - donde));
                System.arraycopy(diferencias, i, r, donde, hay);
                i += n;
                donde += n;
            } else {
                donde -= n;
            }
        }
        return r;
    }

    // ---------- Valores ----------

    private static Object valor(byte[] d, Campo c) {
        int o = c.desde();
        return switch (c.tipo()) {
            case 1 -> new String(d, o, c.largo(), TEXTO).stripTrailing();
            case 2 -> {
                String s = new String(d, o, c.largo(), TEXTO);
                yield s.indexOf('\0') < 0 ? s : s.substring(0, s.indexOf('\0'));
            }
            case 3 -> new String(d, o + 2, u16(d, o), TEXTO);
            case 8 -> i16(d, o) * Math.pow(10, c.escala());
            case 9 -> i32(d, o) * Math.pow(10, c.escala());
            case 19 -> i64(d, o) * Math.pow(10, c.escala());
            case 11 -> (double) Float.intBitsToFloat(i32(d, o));
            case 12 -> Double.longBitsToDouble(i64(d, o));
            default -> null;
        };
    }

    private byte[] blob(int relacion, byte[] registro, int desde) throws IOException {
        long numero = Integer.toUnsignedLong(i32(registro, desde + 4)) | (long) (registro[desde + 2] & 0xFF) << 32;
        if (numero == 0 && i32(registro, desde) == 0) {
            return new byte[0];
        }
        long secuencia = numero / registrosPorPagina;
        int puntero = punteros.get(relacion).get((int) (secuencia / paginasPorPuntero));
        int pagina = i32(pagina(puntero), 32 + 4 * (int) (secuencia % paginasPorPuntero));
        byte[] b = linea(pagina, (int) (numero % registrosPorPagina));
        ByteArrayOutputStream crudo = new ByteArrayOutputStream();
        int nivel = b[12];
        if (nivel == 0) {
            crudo.write(b, 28, b.length - 28);
        } else if (nivel == 1) {
            for (int i = 28; i + 4 <= b.length; i += 4) {
                byte[] p = pagina(i32(b, i));
                if (p[0] == PAGINA_BLOB) {
                    crudo.write(p, 28, u16(p, 24));
                }
            }
        } else {
            throw new FormatoException("está incompleto o dañado");
        }
        byte[] todo = crudo.toByteArray();
        if ((u16(b, 10) & DIFERENCIAS) != 0) {
            return todo;
        }
        // Por segmentos: cada uno con su largo adelante
        ByteArrayOutputStream limpio = new ByteArrayOutputStream();
        for (int i = 0; i + 2 <= todo.length; ) {
            int n = Math.min(u16(todo, i), todo.length - i - 2);
            limpio.write(todo, i + 2, n);
            i += 2 + n;
        }
        return limpio.toByteArray();
    }

    // ---------- Archivo ----------

    private byte[] pagina(int numero) throws IOException {
        byte[] p = cache.get(numero);
        if (p == null) {
            p = leer((long) numero * tamano, tamano);
            cache.put(numero, p);
        }
        return p;
    }

    private byte[] leer(long desde, int cuantos) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(cuantos);
        while (b.hasRemaining()) {
            int n = desde < 0 ? -1 : canal.read(b, desde + b.position());
            if (n < 0) {
                throw new FormatoException("está incompleto o dañado");
            }
        }
        return b.array();
    }

    private static int u16(byte[] b, int o) {
        return b[o] & 0xFF | (b[o + 1] & 0xFF) << 8;
    }

    private static int i16(byte[] b, int o) {
        return (short) u16(b, o);
    }

    private static int i32(byte[] b, int o) {
        return u16(b, o) | u16(b, o + 2) << 16;
    }

    private static long i64(byte[] b, int o) {
        return Integer.toUnsignedLong(i32(b, o)) | (long) i32(b, o + 4) << 32;
    }
}
