package com.pos.core.service;

import com.pos.core.firebird.LectorFirebird;
import com.pos.core.model.Unidad;
import com.pos.core.service.ImportacionService.Fila;
import com.pos.core.util.Codigos;
import com.pos.core.util.Textos;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * El catálogo de «Abarrotes Punto de Venta» y eleventa (archivo {@code pdvdata.fdb}) puesto en las columnas de la
 * plantilla de OKZO, para que pase por la misma vista previa que un Excel.
 *
 * <p>Quien importa no puede corregir ese archivo: lo que OKZO no acepta tal cual (un código con espacios, medio peso de
 * centavo, una pieza y media) se acomoda aquí y se dice en la vista previa.
 */
final class CatalogoAbarrotes {

    static final int MAX_PRODUCTOS = 30_000;

    private static final Pattern CODIGO_LIMPIO = Pattern.compile("[^\\p{Alnum}.\\-]");
    /**
     * Ese programa no distingue el alcohol y OKZO sí (horario y ley seca): se reconoce por el nombre. Solo marcas y palabras
     * que no se confunden con otra cosa: «Manzanita Sol», «Sopa Estrella» y «Clamato» no son alcohol.
     */
    private static final Pattern ALCOHOL = Pattern.compile("\\b(cervezas?|caguamas?|caguamon|corona|coronita|modelo especial|"
            + "negra modelo|michelob|victoria|vicky|pacifico|tecate|indio|heineken|dos equis|xx lager|carta blanca|bohemia|"
            + "budweiser|bud|barrilito|miller|new mix|caribe cooler|vina real|bacardi|smirnoff|absolut|jose cuervo|jimador|"
            + "tequila|mezcal|vodka|ron|brandy|whisky|ginebra|vino tinto|vino blanco|vino rosado|sidra)\\b");

    /** @param aviso lo que conviene saber de todo el archivo, o vacío */
    record Leido(List<Fila> filas, String aviso) {
    }

    private CatalogoAbarrotes() {
    }

    static Leido leer(Path archivo, boolean conExistencias) {
        try (LectorFirebird base = new LectorFirebird(archivo)) {
            if (!base.tiene("PRODUCTOS")) {
                throw new ValidacionException("Esta base no es de Abarrotes Punto de Venta: no trae productos. El archivo se "
                        + "llama pdvdata.fdb.");
            }
            Map<Long, String> departamentos = departamentos(base);
            Map<String, Double> porHistorial = conExistencias ? existenciasDelHistorial(base) : Map.of();
            List<Map<String, Object>> productos = new ArrayList<>();
            base.leer("PRODUCTOS", p -> {
                if (productos.size() >= MAX_PRODUCTOS) {
                    throw new ValidacionException("El archivo pasa de " + MAX_PRODUCTOS + " productos.");
                }
                productos.add(p);
            });
            if (productos.isEmpty()) {
                throw new ValidacionException("El archivo no trae productos.");
            }
            productos.sort(Comparator.comparing(p -> Textos.normalizar(texto(p, "DESCRIPCION"))));
            return convertir(productos, departamentos, porHistorial, conExistencias, clientes(base));
        } catch (LectorFirebird.FormatoException e) {
            throw new ValidacionException("No se pudo leer el archivo: " + e.getMessage() + ". OKZO lee el pdvdata.fdb de "
                    + "Abarrotes Punto de Venta. Cierra ese programa, copia otra vez el archivo y elígelo.");
        } catch (IOException e) {
            throw new ValidacionException("No se pudo leer el archivo. Cierra el otro punto de venta, copia el archivo y "
                    + "elige la copia.");
        }
    }

    private static Leido convertir(List<Map<String, Object>> productos, Map<Long, String> departamentos,
                                   Map<String, Double> porHistorial, boolean conExistencias, int clientes) {
        List<Fila> filas = new ArrayList<>();
        Set<String> usados = new HashSet<>();
        // Los códigos que ya están bien van primero: uno corregido nunca le quita el suyo a otro producto
        productos.forEach(p -> {
            String codigo = texto(p, "CODIGO");
            if (!CODIGO_LIMPIO.matcher(codigo).find()) {
                usados.add(Codigos.sinCeros(codigo));
            }
        });
        int alcohol = 0;
        int delHistorial = 0;
        for (Map<String, Object> p : productos) {
            List<String> notas = new ArrayList<>();
            Map<String, String> celdas = new HashMap<>();
            String original = texto(p, "CODIGO");
            String codigo = codigo(original, usados);
            if (!codigo.equals(original)) {
                notas.add(codigo.isEmpty() ? "Su código «" + original + "» no se puede usar: queda sin código."
                        : "Su código era «" + original + "».");
            }
            celdas.put("Código de barras", codigo);
            String nombre = texto(p, "DESCRIPCION");
            if (nombre.isEmpty()) {
                nombre = "Sin nombre " + original;
                notas.add("No tenía nombre: pónselo en Productos.");
            } else if (nombre.length() > ProductoService.MAX_NOMBRE) {
                nombre = nombre.substring(0, ProductoService.MAX_NOMBRE).trim();
                notas.add("Su nombre se recortó.");
            }
            celdas.put("Nombre", nombre);
            celdas.put("Categoría", departamentos.getOrDefault(Math.round(numero(p, "DEPT")), ""));
            Unidad unidad = "D".equalsIgnoreCase(texto(p, "TVENTA")) ? Unidad.KG : Unidad.PIEZA;
            celdas.put("Unidad", unidad.etiqueta());

            double precio = numero(p, "PVENTA");
            double costo = Math.max(0, numero(p, "PCOSTO"));
            double maximo = ProductoService.MAX_PRECIO_CENTAVOS / 100.0;
            String motivo = null;
            if (pesos(precio).signum() <= 0) {
                motivo = "no tiene precio de venta";
            } else if (precio > maximo) {
                motivo = "su precio pasa de lo que acepta OKZO";
            }
            if (costo > maximo) {
                costo = 0;
                notas.add("Su costo no era creíble: queda sin costo.");
            } else if (costo > precio) {
                notas.add("Ojo: cuesta más de lo que se vende.");
            }
            celdas.put("Precio", pesos(Math.max(0, precio)).toPlainString());
            celdas.put("Costo", pesos(costo).toPlainString());
            celdas.put("Stock mínimo", cantidad(numero(p, "DINVMINIMO"), unidad));

            double existencia = numero(p, "DINVENTARIO");
            if (existencia < 0 && porHistorial.getOrDefault(original, 0.0) > 0) {
                existencia = porHistorial.get(original);
                delHistorial++;
            }
            celdas.put("Cantidad que entra", conExistencias ? cantidad(existencia, unidad) : "");

            boolean esAlcohol = ALCOHOL.matcher(Textos.normalizar(nombre)).find();
            celdas.put("Alcohol", esAlcohol ? "Sí" : "No");
            if (esAlcohol && motivo == null) {
                alcohol++;
            }
            if (!texto(p, "COMPONENTES").isEmpty()) {
                notas.add("Allá descontaba piezas de otro producto (" + texto(p, "COMPONENTES").replace(";", "") + "): si quieres "
                        + "que siga así, véndelo como paquete.");
            }
            BigDecimal mayoreo = pesos(numero(p, "MAYOREO"));
            Long centavos = mayoreo.signum() > 0 && mayoreo.compareTo(pesos(precio)) < 0
                    ? mayoreo.movePointRight(2).longValueExact() : null;
            filas.add(new Fila(filas.size() + 1, celdas, String.join(" ", notas), motivo, centavos, true));
        }
        List<String> avisos = new ArrayList<>();
        if (delHistorial > 0) {
            avisos.add("La existencia de " + delHistorial + (delHistorial == 1 ? " producto" : " productos") + " se calculó con el historial de inventario, porque el "
                    + "archivo la trae borrada (-1).");
        }
        if (alcohol > 0) {
            avisos.add((alcohol == 1 ? "A 1 producto se le" : "A " + alcohol + " productos se les")
                    + " pondrá «Alcohol» por su nombre: revísalo en Productos.");
        }
        if (clientes > 0) {
            avisos.add("El archivo también trae " + clientes + (clientes == 1 ? " cliente" : " clientes")
                    + ": no se pasan, captúralos en Clientes con lo que deben.");
        }
        return new Leido(filas, String.join(" ", avisos));
    }

    // ---------- Otras tablas ----------

    /** Los nombres de los departamentos; el 0 es «Sin Departamento» y no pasa como categoría. */
    private static Map<Long, String> departamentos(LectorFirebird base) throws IOException {
        Map<Long, String> nombres = new HashMap<>();
        if (base.tiene("DEPARTAMENTOS")) {
            base.leer("DEPARTAMENTOS", d -> {
                long id = Math.round(numero(d, "ID"));
                String nombre = texto(d, "NOMBRE");
                if (id != 0 && !nombre.isEmpty()) {
                    nombres.put(id, nombre.length() <= CategoriaService.MAX_NOMBRE ? nombre
                            : nombre.substring(0, CategoriaService.MAX_NOMBRE).trim());
                }
            });
        }
        return nombres;
    }

    /**
     * Cómo quedó cada producto después de su último movimiento. Cada renglón dice cuánto había y, según el tipo, cuánto
     * salió (s), entró (e), se devolvió (d) o a cuánto se ajustó (a).
     */
    private static Map<String, Double> existenciasDelHistorial(LectorFirebird base) throws IOException {
        Map<String, Double> quedan = new HashMap<>();
        Map<String, Double> ultimo = new HashMap<>();
        if (base.tiene("HISTORIAL_INVENTARIO")) {
            base.leer("HISTORIAL_INVENTARIO", m -> {
                String codigo = texto(m, "CODIGO_PRODUCTO");
                double id = numero(m, "ID");
                if (ultimo.getOrDefault(codigo, -1.0) >= id) {
                    return;
                }
                double habia = numero(m, "HABIA");
                double cantidad = numero(m, "CANTIDAD");
                Double queda = switch (texto(m, "TIPO")) {
                    case "s" -> habia - cantidad;
                    case "e", "d" -> habia + cantidad;
                    case "a" -> cantidad;
                    default -> null;
                };
                if (queda != null) {
                    ultimo.put(codigo, id);
                    quedan.put(codigo, queda);
                }
            });
        }
        return quedan;
    }

    private static int clientes(LectorFirebird base) throws IOException {
        int[] cuantos = new int[1];
        if (base.tiene("CLIENTES")) {
            base.leer("CLIENTES", c -> cuantos[0]++);
        }
        return cuantos[0];
    }

    // ---------- Valores ----------

    private static String texto(Map<String, Object> fila, String columna) {
        return fila.get(columna) instanceof String s ? s.replaceAll("\\s+", " ").trim() : "";
    }

    private static double numero(Map<String, Object> fila, String columna) {
        return fila.get(columna) instanceof Double d && Double.isFinite(d) ? d : 0;
    }

    private static BigDecimal pesos(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }

    /** Como la escribiría el jefe: piezas completas, o kilos con 3 decimales. Lo negativo o absurdo es cero. */
    private static String cantidad(double valor, Unidad unidad) {
        if (valor <= 0 || valor > ProductoService.MAX_CANTIDAD / (double) Unidad.MIL) {
            return "0";
        }
        return BigDecimal.valueOf(valor).setScale(unidad == Unidad.PIEZA ? 0 : 3,
                unidad == Unidad.PIEZA ? RoundingMode.DOWN : RoundingMode.HALF_UP).toPlainString();
    }

    /** El código como lo acepta OKZO («CHILE SECO» → «CHILE-SECO»), o vacío si no queda uno propio. */
    private static String codigo(String original, Set<String> usados) {
        if (!CODIGO_LIMPIO.matcher(original).find() && original.length() <= ProductoService.MAX_CODIGO) {
            return original;
        }
        String limpio = CODIGO_LIMPIO.matcher(original.replace(' ', '-')).replaceAll("");
        return limpio.isEmpty() || limpio.length() > ProductoService.MAX_CODIGO || !usados.add(Codigos.sinCeros(limpio))
                ? "" : limpio;
    }
}
