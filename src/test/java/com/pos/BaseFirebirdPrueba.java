package com.pos;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Escribe una base de Firebird 2 mínima (ODS 11) con datos inventados, para probar la lectura sin llevar al repositorio la
 * base de nadie. Trae lo que una real: versiones anteriores, borrados, cambios cancelados y registros partidos en dos páginas.
 */
public final class BaseFirebirdPrueba {

    /** Tipo de columna como lo guarda Firebird, y su largo. */
    public enum Tipo {
        VARCHAR(3, 82), CHAR(1, 1), ENTERO(9, 4), DOBLE(12, 8);

        private final int codigo;
        private final int largo;

        Tipo(int codigo, int largo) {
            this.codigo = codigo;
            this.largo = largo;
        }
    }

    public record Columna(String nombre, Tipo tipo) {
    }

    /** Qué le pasó a un registro. */
    public enum Estado {
        NORMAL,
        /** Ya no existe. */
        BORRADO,
        /** Se dio de alta y se canceló: nunca existió. */
        ALTA_CANCELADA,
        /** Un cambio posterior se canceló: vale la versión anterior, guardada entera. */
        CAMBIO_CANCELADO,
        /** Igual, con la versión anterior guardada como diferencias. */
        CAMBIO_CANCELADO_CON_DIFERENCIAS,
        /** No cupo en su página: sigue en otra. */
        PARTIDO
    }

    private record Fila(Estado estado, Object[] valores) {
    }

    private static final class Tabla {
        private final String nombre;
        private final List<Columna> columnas;
        private final List<Fila> filas = new ArrayList<>();
        private int id;

        Tabla(String nombre, List<Columna> columnas) {
            this.nombre = nombre;
            this.columnas = columnas;
        }
    }

    private static final int TAMANO = 4096;
    private static final int CONFIRMADA = 2;
    private static final int CANCELADA = 5;
    private static final Charset TEXTO = Charset.forName("windows-1252");

    private final List<Tabla> tablas = new ArrayList<>();
    private final List<ByteBuffer> paginas = new ArrayList<>();
    private int version = 0x800B;

    public BaseFirebirdPrueba tabla(String nombre, Columna... columnas) {
        tablas.add(new Tabla(nombre, List.of(columnas)));
        return this;
    }

    /** Un registro en la última tabla. */
    public BaseFirebirdPrueba fila(Object... valores) {
        return fila(Estado.NORMAL, valores);
    }

    public BaseFirebirdPrueba fila(Estado estado, Object... valores) {
        tablas.get(tablas.size() - 1).filas.add(new Fila(estado, valores));
        return this;
    }

    /** Otra versión del formato en disco (p. ej. 0x800C, Firebird 3). */
    public BaseFirebirdPrueba version(int ods) {
        version = ods;
        return this;
    }

    public Path escribir(Path archivo) throws IOException {
        nueva(1); // encabezado
        int estados = nueva(3);
        for (int tx = 0; tx < 40; tx++) {
            ByteBuffer p = paginas.get(estados);
            int byteDe = 20 + tx / 4;
            p.put(byteDe, (byte) (p.get(byteDe) | (tx == CANCELADA ? 2 : 3) << 2 * (tx % 4)));
        }
        Escritor dePaginas = new Escritor(0);
        Escritor relaciones = new Escritor(6);
        Escritor campos = new Escritor(5);
        Escritor formatos = new Escritor(8);
        List<Escritor> todos = new ArrayList<>(List.of(dePaginas, relaciones, campos, formatos));
        int id = 128;
        for (Tabla t : tablas) {
            t.id = id++;
            byte[] relacion = new byte[80];
            corto(relacion, 32, t.id);
            nombre(relacion, 42, t.nombre);
            relaciones.registro(relacion);
            ByteArrayOutputStream descripcion = new ByteArrayOutputStream();
            int desde = 4;
            for (int i = 0; i < t.columnas.size(); i++) {
                Columna c = t.columnas.get(i);
                byte[] campo = new byte[310];
                nombre(campo, 4, c.nombre());
                nombre(campo, 35, t.nombre);
                corto(campo, 306, i);
                campos.registro(campo);
                ByteBuffer d = bytes(12);
                d.put((byte) c.tipo().codigo).put((byte) 0).putShort((short) c.tipo().largo).putInt(4, 0).putInt(8, desde);
                descripcion.writeBytes(d.array());
                desde += c.tipo().largo + 3 & ~3;
            }
            long numero = formatos.blob(descripcion.toByteArray());
            byte[] formato = new byte[16];
            corto(formato, 4, t.id);
            corto(formato, 6, 1);
            corto(formato, 8, 8);
            ByteBuffer.wrap(formato).order(ByteOrder.LITTLE_ENDIAN).putInt(12, (int) numero);
            formatos.registro(formato);
            Escritor e = new Escritor(t.id);
            todos.add(e);
            for (Fila f : t.filas) {
                e.fila(f.estado(), datos(t, f.valores(), desde), datos(t, cambiada(f.valores()), desde));
            }
        }
        for (Escritor e : todos) {
            dePaginas.registro(pagina(e.relacion, e.puntero, 4));
        }
        dePaginas.registro(pagina(0, estados, 3));
        ByteBuffer cero = paginas.get(0);
        cero.putShort(16, (short) TAMANO).putShort(18, (short) version).putInt(20, dePaginas.puntero).putInt(36, 40);
        ByteArrayOutputStream todo = new ByteArrayOutputStream();
        paginas.forEach(p -> todo.writeBytes(p.array()));
        return Files.write(archivo, todo.toByteArray());
    }

    /** Lo que dejó escrito un cambio que se canceló: si el lector lo mostrara, se notaría. */
    private static Object[] cambiada(Object[] valores) {
        Object[] otra = valores.clone();
        for (int i = 0; i < otra.length; i++) {
            otra[i] = otra[i] instanceof String ? "CANCELADO" : otra[i] instanceof Number ? (Object) 999.0 : null;
        }
        return otra;
    }

    private static byte[] datos(Tabla t, Object[] valores, int largo) {
        ByteBuffer d = bytes(largo);
        int desde = 4;
        for (int i = 0; i < t.columnas.size(); i++) {
            Tipo tipo = t.columnas.get(i).tipo();
            Object v = i < valores.length ? valores[i] : null;
            if (v == null) {
                d.put(i / 8, (byte) (d.get(i / 8) | 1 << i % 8));
            } else {
                switch (tipo) {
                    case VARCHAR -> {
                        byte[] s = v.toString().getBytes(TEXTO);
                        d.putShort(desde, (short) s.length).put(desde + 2, s);
                    }
                    case CHAR -> d.put(desde, (byte) v.toString().charAt(0));
                    case ENTERO -> d.putInt(desde, ((Number) v).intValue());
                    case DOBLE -> d.putDouble(desde, ((Number) v).doubleValue());
                }
            }
            desde += tipo.largo + 3 & ~3;
        }
        return d.array();
    }

    private static byte[] pagina(int relacion, int numero, int tipo) {
        byte[] r = new byte[20];
        ByteBuffer.wrap(r).order(ByteOrder.LITTLE_ENDIAN).putInt(4, numero).putShort(8, (short) relacion)
                .putShort(16, (short) tipo);
        return r;
    }

    private static ByteBuffer bytes(int n) {
        return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static void corto(byte[] b, int donde, int valor) {
        b[donde] = (byte) valor;
        b[donde + 1] = (byte) (valor >> 8);
    }

    private static void nombre(byte[] b, int donde, String nombre) {
        java.util.Arrays.fill(b, donde, donde + 31, (byte) ' ');
        byte[] n = nombre.getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(n, 0, b, donde, n.length);
    }

    private int nueva(int tipo) {
        ByteBuffer p = bytes(TAMANO);
        p.put(0, (byte) tipo);
        paginas.add(p);
        return paginas.size() - 1;
    }

    /** Las páginas de una tabla: la de punteros y las de datos. */
    private final class Escritor {

        private final int relacion;
        private final int puntero = nueva(4);
        private int pagina = -1;
        private int usadas;
        private int libre;

        Escritor(int relacion) {
            this.relacion = relacion;
        }

        void registro(byte[] datos) {
            linea(cabecera(CONFIRMADA, 0, 0, 0, comprimir(datos)));
        }

        void fila(Estado estado, byte[] datos, byte[] cambiado) {
            switch (estado) {
                case NORMAL -> registro(datos);
                case BORRADO -> linea(cabecera(CONFIRMADA, 0, 0, 1, comprimir(datos)));
                case ALTA_CANCELADA -> linea(cabecera(CANCELADA, 0, 0, 0, comprimir(datos)));
                case CAMBIO_CANCELADO -> {
                    int[] antes = linea(cabecera(CONFIRMADA, 0, 0, 2, comprimir(datos)));
                    linea(cabecera(CANCELADA, antes[0], antes[1], 0, comprimir(cambiado)));
                }
                case CAMBIO_CANCELADO_CON_DIFERENCIAS -> {
                    int[] antes = linea(cabecera(CONFIRMADA, 0, 0, 2, comprimir(diferencias(cambiado, datos))));
                    linea(cabecera(CANCELADA, antes[0], antes[1], 32, comprimir(cambiado)));
                }
                case PARTIDO -> {
                    int mitad = datos.length / 2;
                    int[] resto = linea(cabecera(0, 0, 0, 4, comprimir(java.util.Arrays.copyOfRange(datos, mitad, datos.length))));
                    byte[] primera = comprimir(java.util.Arrays.copyOf(datos, mitad));
                    ByteBuffer b = bytes(22 + primera.length);
                    b.putInt(0, CONFIRMADA).putShort(10, (short) 8).put(12, (byte) 1).putInt(16, resto[0])
                            .putShort(20, (short) resto[1]).put(22, primera);
                    linea(b.array());
                }
            }
        }

        /** @return número del BLOB dentro de la tabla */
        long blob(byte[] datos) {
            ByteBuffer b = bytes(30 + datos.length);
            b.putShort(10, (short) 16).putInt(20, datos.length + 2).putShort(28, (short) datos.length).put(30, datos);
            int[] donde = linea(b.array());
            return (long) (usadasPaginas() - 1) * ((TAMANO - 28) / 17) + donde[1];
        }

        private int usadasPaginas() {
            return paginas.get(puntero).getShort(24);
        }

        private int[] linea(byte[] crudo) {
            if (pagina < 0 || libre - crudo.length < 28 + 4 * usadas) {
                pagina = nueva(5);
                usadas = 0;
                libre = TAMANO;
                ByteBuffer indice = paginas.get(puntero);
                indice.putInt(32 + 4 * usadasPaginas(), pagina).putShort(24, (short) (usadasPaginas() + 1));
                paginas.get(pagina).putShort(20, (short) relacion);
            }
            libre -= crudo.length;
            paginas.get(pagina).put(libre, crudo).putShort(24 + 4 * usadas, (short) libre)
                    .putShort(26 + 4 * usadas, (short) crudo.length).putShort(22, (short) (usadas + 1));
            return new int[] {pagina, usadas++};
        }

        private static byte[] cabecera(int tx, int paginaAnterior, int lineaAnterior, int banderas, byte[] datos) {
            ByteBuffer b = bytes(13 + datos.length);
            b.putInt(0, tx).putInt(4, paginaAnterior).putShort(8, (short) lineaAnterior).putShort(10, (short) banderas)
                    .put(12, (byte) 1).put(13, datos);
            return b.array();
        }

        /** Lo repetido va como «-n, byte»; lo demás, tal cual en tramos. */
        private static byte[] comprimir(byte[] d) {
            ByteArrayOutputStream r = new ByteArrayOutputStream();
            int i = 0;
            while (i < d.length) {
                int iguales = 1;
                while (i + iguales < d.length && iguales < 127 && d[i + iguales] == d[i]) {
                    iguales++;
                }
                r.write(iguales > 2 ? -iguales : 1);
                r.write(d[i]);
                i += iguales > 2 ? iguales : 1;
            }
            return r.toByteArray();
        }

        /** Qué cambiar en {@code nuevo} para volver a {@code viejo}. */
        private static byte[] diferencias(byte[] nuevo, byte[] viejo) {
            ByteArrayOutputStream r = new ByteArrayOutputStream();
            for (int i = 0; i < viejo.length; i++) {
                if (nuevo[i] == viejo[i]) {
                    r.write(-1);
                } else {
                    r.write(1);
                    r.write(viejo[i]);
                }
            }
            return r.toByteArray();
        }
    }
}
