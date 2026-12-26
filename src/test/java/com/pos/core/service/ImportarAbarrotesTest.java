package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseFirebirdPrueba;
import com.pos.BaseFirebirdPrueba.Columna;
import com.pos.BaseFirebirdPrueba.Estado;
import com.pos.BaseFirebirdPrueba.Tipo;
import com.pos.CajaPrueba;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.ImportacionService.Accion;
import com.pos.core.service.ImportacionService.Analisis;
import com.pos.core.service.ImportacionService.Renglon;
import com.pos.core.session.Sesion;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Importar el catálogo de Abarrotes Punto de Venta (pdvdata.fdb), con una base inventada. */
class ImportarAbarrotesTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.jefe, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static Columna c(String nombre, Tipo tipo) {
        return new Columna(nombre, tipo);
    }

    /** Productos: código, nombre, U/D, costo, precio, departamento, mayoreo, existencia, mínimo, componentes. */
    private static BaseFirebirdPrueba conProductos() {
        return new BaseFirebirdPrueba()
                .tabla("DEPARTAMENTOS", c("ID", Tipo.ENTERO), c("NOMBRE", Tipo.VARCHAR))
                .fila(0, "- Sin Departamento -").fila(2, "Refrescos").fila(3, "Verduras ").fila(4, "REFRESCOS")
                .tabla("PRODUCTOS", c("CODIGO", Tipo.VARCHAR), c("DESCRIPCION", Tipo.VARCHAR), c("TVENTA", Tipo.CHAR),
                        c("PCOSTO", Tipo.DOBLE), c("PVENTA", Tipo.DOBLE), c("DEPT", Tipo.ENTERO), c("MAYOREO", Tipo.DOBLE),
                        c("DINVENTARIO", Tipo.DOBLE), c("DINVMINIMO", Tipo.DOBLE), c("COMPONENTES", Tipo.VARCHAR));
    }

    private Path escribir(BaseFirebirdPrueba base) throws Exception {
        return base.escribir(carpeta.resolve("pdvdata.fdb"));
    }

    private static Renglon de(Analisis a, String nombre) {
        return a.renglones().stream().filter(r -> r.nombre().equals(nombre)).findFirst().orElseThrow();
    }

    private Producto guardado(String nombre) {
        return caja.productos.listar(FiltroProductos.TODOS).stream().filter(p -> p.nombre().equals(nombre)).findFirst()
                .orElseThrow();
    }

    @Test
    void daDeAltaLosProductosConSuDepartamentoPrecioCostoYExistencia() throws Exception {
        Path f = escribir(conProductos()
                .fila("7500001", "Refresco de limón 600 ml", "U", 12.329999923706055, 17.0, 2, 15.0, 24.0, 6.0, "")
                .fila(Estado.PARTIDO, "7500002", "Refresco de piña 2 L", "U", 20.0, 32.5, 4, 0.0, 3.0, 1.0, "")
                .fila("3", "Jitomate Kg", "D", 26.0, 80.0, 3, 0.0, 1.85, 0.0, null)
                .fila("9", "Chicle", "U", 0.5, 1.0, 0, 0.0, 0.0, 0.0, ""));
        int antes = caja.productos.listar(FiltroProductos.TODOS).size();
        Analisis a = caja.importacion.analizar(f);
        assertTrue(a.deOtroPunto());
        assertEquals(4, a.cuantos(Accion.NUEVO), a.renglones().toString());
        assertEquals(antes, caja.productos.listar(FiltroProductos.TODOS).size(), "La vista previa no guarda nada");

        caja.importacion.importar(f, a);
        Producto limon = guardado("Refresco de limón 600 ml");
        assertEquals("7500001", limon.codigoBarras());
        assertEquals(1_700, limon.precioCentavos());
        assertEquals(1_233, limon.costoCentavos(), "12.3299999 es 12.33");
        assertEquals(24_000, limon.existencia());
        assertEquals(6_000, limon.stockMinimo());
        assertEquals(1_500, limon.mayoreoCentavos());
        Producto pina = guardado("Refresco de piña 2 L");
        assertEquals(limon.categoriaId(), pina.categoriaId(), "«Refrescos» y «REFRESCOS» son la misma categoría");
        assertNull(pina.mayoreoCentavos());
        Producto jitomate = guardado("Jitomate Kg");
        assertEquals(Unidad.KG, jitomate.unidad());
        assertEquals(1_850, jitomate.existencia());
        assertNull(guardado("Chicle").categoriaId(), "«Sin Departamento» no es una categoría");

        // Otra vez: no duplica ni suma existencias
        Analisis otra = caja.importacion.analizar(f);
        assertEquals(4, otra.cuantos(Accion.SIN_CAMBIO));
        assertFalse(otra.sePuedeImportar());
    }

    /** Ese programa guarda sin su cero los códigos que empiezan con cero; el lector sí lo manda. */
    @Test
    void loQuePerdioSuCeroSeEscaneaIgualYNoSeDaDeAltaOtraVez() throws Exception {
        Path f = escribir(conProductos().fila("12345678905", "Avena en hojuelas 400 g", "U", 15.0, 22.0, 0, 0.0, 4.0, 0.0, ""));
        caja.importacion.importar(f, caja.importacion.analizar(f));
        assertEquals("Avena en hojuelas 400 g", caja.catalogo.porCodigo("012345678905").nombre());
        String yaEsDe = assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(new DatosProducto("012345678905",
                "Avena", null, null, Unidad.PIEZA, 2_200, 0, 0, false), 0)).getMessage();
        assertEquals("El código 012345678905 ya es de «Avena en hojuelas 400 g».", yaEsDe);
    }

    @Test
    void soloSeLeeLoQueQuedoConfirmado() throws Exception {
        Path f = escribir(conProductos()
                .fila("1", "Vigente", "U", 1.0, 2.0, 0, 0.0, 1.0, 0.0, "")
                .fila(Estado.BORRADO, "2", "Borrado", "U", 1.0, 2.0, 0, 0.0, 1.0, 0.0, "")
                .fila(Estado.ALTA_CANCELADA, "3", "Alta cancelada", "U", 1.0, 2.0, 0, 0.0, 1.0, 0.0, "")
                .fila(Estado.CAMBIO_CANCELADO, "4", "Cambio cancelado", "U", 1.0, 2.0, 0, 0.0, 7.0, 0.0, "")
                .fila(Estado.CAMBIO_CANCELADO_CON_DIFERENCIAS, "5", "Con diferencias", "U", 1.0, 3.0, 0, 0.0, 8.0, 0.0, ""));
        Analisis a = caja.importacion.analizar(f);
        assertEquals(java.util.List.of("Cambio cancelado", "Con diferencias", "Vigente"),
                a.renglones().stream().map(Renglon::nombre).toList());
        caja.importacion.importar(f, a);
        assertEquals(7_000, guardado("Cambio cancelado").existencia());
        assertEquals(300, guardado("Con diferencias").precioCentavos());
    }

    @Test
    void muchosProductosEnVariasPaginas() throws Exception {
        BaseFirebirdPrueba base = conProductos();
        for (int i = 0; i < 300; i++) {
            base.fila("88" + i, "Producto inventado " + i, "U", 5.0, 9.0, 2, 0.0, i, 0.0, "");
        }
        Analisis a = caja.importacion.analizar(escribir(base));
        assertEquals(300, a.cuantos(Accion.NUEVO));
    }

    /** Con la existencia borrada (-1), sale del último movimiento del historial. */
    @Test
    void laExistenciaBorradaSaleDelHistorial() throws Exception {
        BaseFirebirdPrueba base = conProductos()
                .fila("1", "Vendido", "U", 1.0, 2.0, 0, 0.0, -1.0, 0.0, "")
                .fila("2", "Ajustado", "U", 1.0, 2.0, 0, 0.0, -1.0, 0.0, "")
                .fila("3", "Recibido", "U", 1.0, 2.0, 0, 0.0, -1.0, 0.0, "")
                .fila("4", "Sin historial", "U", 1.0, 2.0, 0, 0.0, -1.0, 0.0, "")
                .fila("5", "Con existencia", "U", 1.0, 2.0, 0, 0.0, 4.0, 0.0, "")
                .tabla("HISTORIAL_INVENTARIO", c("ID", Tipo.ENTERO), c("TIPO", Tipo.VARCHAR), c("HABIA", Tipo.DOBLE),
                        c("CANTIDAD", Tipo.DOBLE), c("CODIGO_PRODUCTO", Tipo.VARCHAR))
                .fila(12, "s", 10.0, 3.0, "1").fila(3, "a", 0.0, 50.0, "1") // el orden en el archivo no importa
                .fila(5, "a", 8.0, 22.0, "2").fila(6, "e", 2.0, 5.0, "3").fila(7, "a", 0.0, 99.0, "5");
        Path f = escribir(base);
        Analisis a = caja.importacion.analizar(f);
        assertTrue(a.aviso().contains("La existencia de 3 productos se calculó con el historial"), a.aviso());
        // Sin existencias, si el jefe prefiere contar
        Analisis sin = caja.importacion.analizar(f, false);
        assertTrue(de(sin, "Vendido").detalle().contains("sin existencia"), de(sin, "Vendido").detalle());
        caja.importacion.importar(f, a);
        assertEquals(7_000, guardado("Vendido").existencia());
        assertEquals(22_000, guardado("Ajustado").existencia());
        assertEquals(7_000, guardado("Recibido").existencia());
        assertEquals(0, guardado("Sin historial").existencia());
        assertEquals(4_000, guardado("Con existencia").existencia());
    }

    @Test
    void loQueOkzoNoAceptaTalCualSeAcomodaYSeDice() throws Exception {
        Path f = escribir(conProductos()
                .fila("CHILE SECO", "Chile seco", "D", 90.0, 120.0, 3, 0.0, 0.5, 0.0, "")
                .fila("|1", "Atole", "U", 9.0, 12.0, 0, 0.0, 1.0, 0.0, "")
                .fila("1", "Azúcar", "U", 20.0, 28.0, 0, 0.0, 2.0, 0.0, "")
                .fila("77", "", "U", 5.0, 8.0, 0, 0.0, 2.5, 0.0, "")
                .fila("78", "Al revés", "U", 50.0, 8.0, 0, 9.0, 2.0, 0.0, "")
                .fila("79", "Sin precio", "U", 50.0, 0.0, 0, 0.0, 2.0, 0.0, "")
                .fila("80", "Cinco chicles", "U", 3.0, 5.0, 0, 0.0, 0.0, 0.0, "CH1=5;")
                .fila("81", "Cerveza clara 355 ml", "U", 15.0, 22.0, 0, 0.0, 12.0, 0.0, "")
                .fila("82", "Refresco Manzanita Sol 600 ml", "U", 12.0, 18.0, 0, 0.0, 12.0, 0.0, "")
                .tabla("CLIENTES", c("NOMBRE", Tipo.VARCHAR)).fila("Cliente inventado"));
        Analisis a = caja.importacion.analizar(f);
        assertEquals(1, a.cuantos(Accion.OMITIDO));
        assertTrue(a.sePuedeImportar(), "Uno sin precio no detiene a los demás: ese archivo no se puede corregir");
        assertTrue(de(a, "Chile seco").detalle().contains("Código CHILE-SECO."), de(a, "Chile seco").detalle());
        assertTrue(de(a, "Atole").detalle().contains("queda sin código"), "El 1 ya es del azúcar");
        assertTrue(de(a, "Sin nombre 77").detalle().contains("con 2 en existencia"), "Las piezas van completas");
        assertTrue(de(a, "Al revés").detalle().contains("cuesta más de lo que se vende"));
        assertFalse(de(a, "Al revés").detalle().contains("Mayoreo"), "Un mayoreo más caro que el normal no pasa");
        assertTrue(de(a, "Sin precio").detalle().contains("no tiene precio de venta"));
        assertTrue(de(a, "Cinco chicles").detalle().contains("CH1=5"));
        assertTrue(a.aviso().contains("A 1 producto se le pondrá «Alcohol»"), a.aviso());
        assertTrue(a.aviso().contains("trae 1 cliente"), a.aviso());
        caja.importacion.importar(f, a);
        assertTrue(guardado("Cerveza clara 355 ml").esAlcohol());
        assertFalse(guardado("Refresco Manzanita Sol 600 ml").esAlcohol());
        assertEquals("1", guardado("Azúcar").codigoBarras());
    }

    @Test
    void unArchivoQueNoSePuedeLeerSeExplica() throws Exception {
        Path nueva = conProductos().version(0x800C).escribir(carpeta.resolve("nueva.fdb"));
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(nueva)).getMessage()
                .contains("otra versión de Firebird"));
        Path otra = new BaseFirebirdPrueba().tabla("ALUMNOS", c("NOMBRE", Tipo.VARCHAR)).fila("Nadie")
                .escribir(carpeta.resolve("otra.fdb"));
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(otra)).getMessage()
                .contains("no es de Abarrotes Punto de Venta"));
        // Una copia que se cortó a la mitad
        byte[] entera = Files.readAllBytes(escribir(conProductos().fila("1", "Uno", "U", 1.0, 2.0, 0, 0.0, 1.0, 0.0, "")));
        for (int paginas : new int[] {1, 2, 5, 9, entera.length / 4096 - 1}) {
            Path cortada = Files.write(carpeta.resolve("cortada.fdb"), java.util.Arrays.copyOf(entera, paginas * 4096));
            assertThrows(ValidacionException.class, () -> caja.importacion.analizar(cortada), paginas + " páginas");
        }
    }
}
