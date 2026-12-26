package com.pos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.ConfiguracionPrueba;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Paquete;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.GestorTema;
import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.TamanoLetra;
import com.pos.modulos.comun.BloqNum;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Sonido;
import com.pos.modulos.comun.TeclaSostenida;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Recorridos completos con puro teclado y lector, como los hace quien atiende: ningún paso toca el ratón. */
class SinRatonTest {

    private static final String CLAVE = "tortillas2026";

    @TempDir
    static Path carpeta;

    private static final AtomicInteger sonidos = new AtomicInteger();
    private static Usuario ana;
    private static Usuario jefe;
    private static long leche;
    private static long jabon;

    @BeforeAll
    static void preparar() throws Exception {
        Assumptions.assumeTrue(System.getenv("DISPLAY") != null || System.getenv("WAYLAND_DISPLAY") != null,
                "Sin entorno gráfico: se omiten las pruebas de vistas");
        CompletableFuture<Void> listo = new CompletableFuture<>();
        try {
            Platform.startup(() -> listo.complete(null));
        } catch (IllegalStateException yaIniciado) {
            listo.complete(null);
        }
        listo.get(15, TimeUnit.SECONDS);
        Sonido.usar(sonidos::incrementAndGet);
        BloqNum.usar(() -> true); // el teclado de quien corre las pruebas no decide
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        Files.createDirectories(Path.of("target", "capturas"));
        Contenedor.inicializar(new ConexionBD(carpeta.resolve("tienda.db")));
        Contenedor.configuracion().completar(ConfiguracionPrueba.datos("Abarrotes Mary", "Don Beto", CLAVE, CLAVE,
                List.of(new CajeroNuevo("Ana López", "4821"))));
        ana = Contenedor.usuarios().listarActivos().stream().filter(u -> !u.esJefe()).findFirst().orElseThrow();
        jefe = Contenedor.usuarios().listarActivos().stream().filter(Usuario::esJefe).findFirst().orElseThrow();
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        leche = producto("7501000000301", "Leche de cabra 1 L", 4_200, 3_000, 10_000);
        jabon = producto("7501000000302", "Jabón de barra 200 g", 2_450, 1_700, 3_000);
        producto("7501000000303", "Galletas de avena 170 g", 1_850, 1_200, 25_000);
        producto("7501000000304", "Refresco de limón 600 ml", 1_900, 1_300, 48_000);
    }

    /** Solo esos permisos para Ana, con la sesión del jefe abierta. */
    private static void permisosDeAna(Permiso... permisos) {
        Contenedor.usuarios().cambiarPermisos(ana.id(), Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(),
                Set.of()), Set.of(permisos));
    }

    private static long producto(String codigo, String nombre, long precio, long costo, long existencia) {
        return Contenedor.productos().crear(new DatosProducto(codigo, nombre, null, null, Unidad.PIEZA, precio, costo,
                5_000, false), existencia).id();
    }

    @BeforeEach
    void contarDesdeCero() {
        sonidos.set(0);
    }

    @AfterAll
    static void dejarComoEstaba() {
        Sonido.usar(() -> { });
        com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
        if (Sesion.activa()) {
            Sesion.cerrar();
        }
    }

    // ---------- La pantalla, como se usa ----------

    /** Una pantalla abierta (sin ventana). Después de cada tecla corre lo que quedó encolado, como el foco de un diálogo. */
    private static final class Pantalla {

        private Parent raiz;
        private Scene escena;

        Pantalla(Vista vista, Apariencia apariencia, int ancho, int alto) {
            enFx(() -> {
                raiz = Navegador.cargar(vista);
                escena = new Scene(raiz, ancho, alto);
                GestorTema.aplicar(escena, apariencia);
                TeclaSostenida.cuidar(escena); // como la ventana de verdad
                return null;
            });
            reposar();
        }

        private static <T> T enFx(Supplier<T> paso) {
            CompletableFuture<T> hecho = new CompletableFuture<>();
            Platform.runLater(() -> {
                try {
                    hecho.complete(paso.get());
                } catch (Throwable t) {
                    hecho.completeExceptionally(t);
                }
            });
            try {
                return hecho.get(15, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new AssertionError(e.getCause() == null ? e : e.getCause());
            }
        }

        private void reposar() {
            for (int i = 0; i < 3; i++) {
                enFx(() -> {
                    raiz.applyCss();
                    raiz.layout();
                    return null;
                });
            }
        }

        /** Como JavaFX: si el control que tenía el foco ya se quitó, la tecla le llega a la pantalla. */
        private Node foco() {
            Node f = escena.getFocusOwner();
            return f != null && f.getScene() == escena ? f : raiz;
        }

        Pantalla teclas(KeyCode... teclas) {
            for (KeyCode t : teclas) {
                tecla(t, false);
            }
            return this;
        }

        Pantalla control(KeyCode letra) {
            return tecla(letra, true);
        }

        private Pantalla tecla(KeyCode t, boolean control) {
            enFx(() -> {
                foco().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", t, false, control, false, false));
                foco().fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", t, false, control, false, false));
                return null;
            });
            reposar();
            return this;
        }

        /** El dedo se queda en la tecla: el teclado manda la misma pulsación hasta que la suelta. */
        Pantalla mantener(KeyCode t) {
            enFx(() -> {
                for (int i = 0; i < 4; i++) {
                    foco().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", t, false, false, false, false));
                }
                foco().fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", t, false, false, false, false));
                return null;
            });
            reposar();
            return this;
        }

        /** Lleva el foco a ese control de la ventana de arriba, como con Tab. */
        Pantalla enfocar(String estilo) {
            enFx(() -> {
                arriba().lookupAll(estilo).stream().filter(Pantalla::seVe).findFirst().orElseThrow().requestFocus();
                return null;
            });
            return this;
        }

        /** Escribe a mano donde esté el cursor, encima de lo seleccionado. */
        Pantalla escribir(String texto) {
            enFx(() -> {
                ((TextInputControl) foco()).replaceSelection(texto);
                return null;
            });
            reposar();
            return this;
        }

        /** En Caja, tecla por tecla: ahí un número va a su renglón y no al campo del código. */
        Pantalla teclear(String texto) {
            for (char letra : texto.toCharArray()) {
                enFx(() -> {
                    foco().fireEvent(new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(letra), "", KeyCode.UNDEFINED, false,
                            false, false, false));
                    return null;
                });
            }
            reposar();
            return this;
        }

        /** Como el lector: todas las teclas de corrido y su propio Enter, a donde esté el foco. */
        Pantalla escanear(String codigo) {
            enFx(() -> {
                for (char letra : codigo.toCharArray()) {
                    foco().fireEvent(new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(letra), "", KeyCode.UNDEFINED, false,
                            false, false, false));
                }
                foco().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
                foco().fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.ENTER, false, false, false, false));
                return null;
            });
            reposar();
            return this;
        }

        /** Recién abierta una ventana, lo que llega junto no cuenta como el lector. */
        Pantalla esperar() throws InterruptedException {
            Thread.sleep(750);
            return this;
        }

        /** Lo que dice el campo donde está el cursor, o qué control tiene el foco. */
        String cursor() {
            return enFx(() -> foco() instanceof TextInputControl c ? c.getText() : foco().getClass().getSimpleName());
        }

        /** Cuántas ventanas hay abiertas encima de la pantalla. */
        int ventanas() {
            return enFx(() -> ((StackPane) raiz.lookup("#capas")).getChildren().size() - 1);
        }

        private Parent arriba() {
            var capas = ((StackPane) raiz.lookup("#capas")).getChildren();
            return capas.size() > 1 ? (Parent) capas.get(capas.size() - 1) : raiz;
        }

        /** Lo que se lee en la ventana de arriba (o en la pantalla, si no hay ninguna). */
        String textos() {
            return enFx(() -> arriba().lookupAll(".label").stream().filter(n -> n instanceof Label && seVe(n))
                    .map(n -> ((Label) n).getText()).filter(t -> t != null && !t.isBlank()).collect(Collectors.joining("\n")));
        }

        /** Los botones que se ven en la ventana de arriba y su tecla. */
        List<String> botones() {
            return enFx(() -> arriba().lookupAll(".button").stream().filter(Pantalla::seVe).map(n -> (ButtonBase) n)
                    .map(b -> (BotonTecla.teclaDe(b) + " " + b.getText()).trim()).toList());
        }

        String elegido(String estilo) {
            return enFx(() -> arriba().lookupAll(estilo).stream().map(n -> (ToggleButton) n).filter(ToggleButton::isSelected)
                    .map(ToggleButton::getText).collect(Collectors.joining(",")));
        }

        @SuppressWarnings("unchecked")
        Producto productoElegido() {
            return enFx(() -> ((TableView<Producto>) raiz.lookup(".seccion-desplazable .table-view")).getSelectionModel()
                    .getSelectedItem());
        }

        /** Los productos del ticket en pantalla (Caja). */
        @SuppressWarnings("unchecked")
        String enTicket() {
            return enFx(() -> ((TableView<Renglon>) raiz.lookup(".tabla-venta")).getItems().stream()
                    .map(r -> r.nombre()).collect(Collectors.joining(", ")));
        }

        int renglones() {
            return enFx(() -> ((TableView<?>) raiz.lookup(".seccion-desplazable .table-view")).getItems().size());
        }

        private static boolean seVe(Node n) {
            for (Node x = n; x != null; x = x.getParent()) {
                if (!x.isVisible()) {
                    return false;
                }
            }
            return true;
        }

        /** Ningún botón de la ventana de arriba queda recortado ni fuera de la pantalla. Guarda la captura. */
        Pantalla foto(String nombre) throws Exception {
            BufferedImage png = enFx(() -> {
                for (Node n : Nodos.todos(arriba(), ".button", ".toggle-button")) {
                    ButtonBase b = (ButtonBase) n;
                    if (seVe(b) && !b.isWrapText()) {
                        assertTrue(b.getWidth() + 0.5 >= b.prefWidth(-1), "Recortado: " + b.getText());
                    }
                }
                Cifras.completas(raiz);
                Anillos.completos(raiz);
                return aPng(escena.snapshot(null));
            });
            javax.imageio.ImageIO.write(png, "png", Path.of("target", "capturas", nombre + ".png").toFile());
            return this;
        }
    }

    private static BufferedImage aPng(WritableImage fx) {
        int w = (int) fx.getWidth();
        int h = (int) fx.getHeight();
        BufferedImage png = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                png.setRGB(x, y, fx.getPixelReader().getArgb(x, y));
            }
        }
        return png;
    }

    private static Pantalla panel() {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        return new Pantalla(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, 1280, 800);
    }

    private static Producto leer(long id) {
        return Contenedor.productos().buscar(id);
    }

    // ---------- Recorridos ----------

    /** Abrir, vender con tarjeta, pagar un gasto, devolver y cerrar: un turno entero sin soltar el teclado. */
    @Test
    void unTurnoCompleto() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        permisosDeAna(Permiso.MOVER_DINERO, Permiso.VER_INVENTARIO, Permiso.FIADO);
        for (String nombre : List.of("Doña Mary", "Luis de la tortillería")) {
            Contenedor.fiado().guardarCliente(() -> Contenedor.clientes().crear(nombre, "", ""), true, 30_000L);
        }
        long jabones = leer(jabon).existencia();
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        Pantalla caja = new Pantalla(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, 1280, 800);
        assertEquals(1, caja.ventanas(), "Sin turno, lo primero es abrir la caja");
        caja.mantener(KeyCode.ENTER);
        assertEquals(1, caja.ventanas(), "El dedo pesado no confirma lo que apenas se está preguntando");
        assertTrue(caja.textos().contains("Vas a abrir la caja sin nada de cambio. Si está bien, Enter otra vez."), caja.textos());
        caja.escribir("500").teclas(KeyCode.ENTER);
        assertEquals(0, caja.ventanas());
        caja.escanear("7501000000301").escanear("7501000000303").escanear("7501000000304").mantener(KeyCode.DELETE);
        assertEquals("Leche de cabra 1 L, Galletas de avena 170 g", caja.enTicket(), "Y Supr quita uno solo");
        caja.teclas(KeyCode.DELETE, KeyCode.DELETE);

        // Tres jabones y unas galletas, con tarjeta
        caja.escanear("7501000000302").teclear("3").teclas(KeyCode.ENTER).escanear("7501000000303").teclas(KeyCode.F12);
        assertEquals("92.00", caja.cursor(), "Lo que se debe, listo para escribir encima");
        assertEquals("Efectivo", caja.elegido(".chip"));
        caja.teclas(KeyCode.F7);
        assertEquals("Tarjeta", caja.elegido(".chip"));
        caja.foto("30a-cobro-con-teclas").teclas(KeyCode.F1);
        var venta = Contenedor.ventas().ventasDelTurno().get(0);
        assertEquals("9200 Tarjeta", venta.totalCentavos() + " " + venta.metodos());

        // Un gasto: el motivo con su tecla y Enter avanza por lo que falta
        caja.teclas(KeyCode.F8, KeyCode.F6).foto("30b-salida-con-teclas").escribir("35").teclas(KeyCode.ENTER);
        assertEquals("", caja.cursor(), "Falta decir en qué se gastó");
        assertFalse(caja.textos().contains("Escribe"), "Avanzar no es un error");
        caja.escribir("Bolsas").teclas(KeyCode.ENTER);
        assertEquals(0, caja.ventanas(), caja.ventanas() == 0 ? "" : caja.textos());
        MovimientoDinero gasto = Contenedor.dinero().delTurno().get(0);
        assertEquals("Gasto 3500 Bolsas", gasto.concepto().etiqueta() + " " + gasto.montoCentavos() + " " + gasto.detalle());

        // Devolver un jabón desde las ventas del día (Supr sobre la venta)
        caja.teclas(KeyCode.F9).foto("30c-ventas-del-dia").teclas(KeyCode.DELETE);
        assertEquals("", caja.cursor(), "En la primera cantidad");
        caja.escribir("1").teclas(KeyCode.ENTER).escribir(CLAVE).teclas(KeyCode.ENTER);
        assertEquals(0, caja.ventanas(), caja.ventanas() == 0 ? "" : caja.textos());
        assertEquals(jabones - 2_000, leer(jabon).existencia(), "Se llevó 3 y regresó 1");

        // Fiado: se elige a quién y, si no era, F10 lo cambia
        caja.escanear("7501000000304").teclas(KeyCode.F12, KeyCode.F6).escribir("mary").teclas(KeyCode.ENTER);
        assertTrue(caja.textos().contains("Se le fía a Doña Mary."), caja.textos());
        caja.teclas(KeyCode.F10).escribir("luis").teclas(KeyCode.ENTER).teclas(KeyCode.F1);
        assertEquals(0, caja.ventanas(), caja.ventanas() == 0 ? "" : caja.textos());
        assertEquals("Doña Mary 0, Luis de la tortillería 1900", Contenedor.fiado().cuentas().stream()
                .map(c -> c.nombre() + " " + c.debeCentavos()).sorted().collect(Collectors.joining(", ")));

        // Corte: 500 de fondo − 35 del gasto − 24.50 de la devolución
        caja.control(KeyCode.T);
        assertTrue(caja.textos().contains("$440.50"), caja.textos());
        caja.escribir("440.50").teclas(KeyCode.ENTER, KeyCode.ENTER);
        assertTrue(Contenedor.turnos().abierto().isEmpty());
    }

    /** El PIN entra solo con el cuarto dígito; el Enter que se da por costumbre guarda y entra, no regresa al inicio de sesión. */
    @Test
    void laPrimeraVezEnterEntra() {
        Sesion.iniciar(ana, null);
        Pantalla p = new Pantalla(Vista.ASISTENTE_APARIENCIA, Apariencia.PREDETERMINADA, 1280, 800);
        assertEquals("Guardar y entrar", Pantalla.enFx(() -> ((ButtonBase) p.foco()).getText()));
    }

    /** Al cobrar, un Enter de más no da por recibido lo que falta; y lo que el lector no encontró se pregunta y no se arrastra. */
    @Test
    void unEnterDeMasNoCobraLoQueFalta() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        producto("7501000000361", "Arroz 1 kg", 2_800, 2_100, 50_000);
        producto("12", "Chicle de menta", 200, 100, 50_000);
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        Contenedor.turnos().abrir(50_000);
        Pantalla caja = new Pantalla(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, 1280, 800);

        caja.escanear("7501000000361").teclear("10").teclas(KeyCode.ENTER, KeyCode.F12);
        assertEquals("280.00", caja.cursor(), "Exacto, en un paso");
        caja.escribir("200").teclas(KeyCode.ENTER, KeyCode.ENTER);
        assertEquals(1, caja.ventanas(), "Solo le dieron 200");
        assertTrue(caja.textos().contains("Falta:\n$80.00") && caja.textos().contains("Todavía faltan $80.00."), caja.textos());
        caja.foto("30m-cobro-falta").teclas(KeyCode.F7);
        assertEquals("80.00", caja.cursor(), "El resto con tarjeta sí es exacto");
        assertFalse(caja.textos().contains("Todavía faltan"), "Ese aviso era por el Enter de antes");
        caja.teclas(KeyCode.F5).escribir("100").teclas(KeyCode.ENTER);
        assertEquals(0, caja.ventanas(), caja.ventanas() == 0 ? "" : caja.textos());
        assertTrue(caja.textos().contains("Cambio: $20.00"), caja.textos());
        assertEquals(28_000, Contenedor.ventas().ventasDelTurno().get(0).totalCentavos());

        // «+» ya es otro cambio: no se ofrece deshacer el número de antes
        caja.escanear("7501000000361").teclear("12").teclas(KeyCode.ENTER);
        assertTrue(caja.textos().contains("«Chicle de menta»"), caja.textos());
        caja.teclear("+");
        assertFalse(caja.textos().contains("«Chicle de menta»"), caja.textos());

        // El lector no encontró uno y se siguió con lo demás
        caja.escanear("7509999999990").escanear("7501000000361").teclas(KeyCode.F12);
        assertEquals(0, caja.ventanas(), "Primero pregunta por lo que no entró");
        assertTrue(caja.textos().contains("El código «7509999999990» no se ha agregado. Búscalo con F10, o F12 otra vez para "
                + "cobrar sin él."), caja.textos());
        caja.teclas(KeyCode.F12, KeyCode.ENTER);
        assertEquals(14 * 2_800, Contenedor.ventas().ventasDelTurno().get(0).totalCentavos());
        assertFalse(caja.textos().contains("7509999999990"), "Ya es otra venta");

        caja.escanear("7509999999990").escanear("7501000000361").teclas(KeyCode.F6, KeyCode.ENTER);
        assertFalse(caja.textos().contains("7509999999990"), "Tampoco si se dejó pendiente");
        caja.teclas(KeyCode.F5, KeyCode.ENTER, KeyCode.F12, KeyCode.ENTER);
        assertEquals(3, Contenedor.ventas().ventasDelTurno().size());
        caja.control(KeyCode.T).escribir("1200").teclas(KeyCode.ENTER, KeyCode.ENTER);
        assertTrue(Contenedor.turnos().abierto().isEmpty(), caja.ventanas() == 0 ? "" : caja.textos());
    }

    /** Con Bloq Num apagado los números de la derecha no escriben: se avisa, y ni el punto borra ni el Enter cobra. */
    @Test
    void conBloqNumApagadoSeAvisa() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        producto("7501000000371", "Avena 400 g", 3_000, 2_100, 50_000);
        producto("7501000000372", "Sardina en tomate 425 g", 2_500, 1_700, 50_000);
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        Contenedor.turnos().abrir(50_000);
        Pantalla caja = new Pantalla(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, 1280, 800);
        caja.escanear("7501000000371").escanear("7501000000372");
        BloqNum.usar(() -> false);
        try {
            caja.teclas(KeyCode.CLEAR, KeyCode.ENTER); // 5 Enter
            assertTrue(caja.textos().contains(BloqNum.AVISO), caja.textos());
            caja.foto("30n-bloq-num").teclas(KeyCode.ESCAPE);
            assertFalse(caja.textos().contains(BloqNum.AVISO), "Esc lo quita");
            caja.teclas(KeyCode.DOWN, KeyCode.ENTER); // 2 Enter: la flecha pudo ser la flecha, pero no se escribió nada
            assertTrue(caja.textos().contains(BloqNum.AVISO), caja.textos());

            // 81.5 Enter y 0.35 Enter: el 8 es la flecha hacia arriba, el 0 es Ins y el punto es Supr
            caja.teclas(KeyCode.UP, KeyCode.END, KeyCode.DELETE, KeyCode.CLEAR, KeyCode.ENTER);
            caja.teclas(KeyCode.INSERT, KeyCode.DELETE, KeyCode.PAGE_DOWN, KeyCode.CLEAR, KeyCode.ENTER);
            assertEquals("Avena 400 g, Sardina en tomate 425 g", caja.enTicket(), "El punto no borró nada");

            BloqNum.usar(() -> true); // el 8 había movido la flecha, pero sigue elegida la sardina
            caja.teclear("3").teclas(KeyCode.ENTER);
            BloqNum.usar(() -> false);

            // «Pagó Con» trae el total: el Enter lo habría cobrado como si dieran exacto
            caja.teclas(KeyCode.F12, KeyCode.DOWN, KeyCode.INSERT, KeyCode.INSERT, KeyCode.ENTER); // 200 Enter
            assertEquals(1, caja.ventanas(), "No cobró");
            assertTrue(caja.textos().contains(BloqNum.AVISO), caja.textos());
        } finally {
            BloqNum.usar(() -> true);
        }
        caja.escribir("200").teclas(KeyCode.ENTER); // encima del total, aunque el 2 de antes fuera una flecha
        assertEquals(0, caja.ventanas(), caja.ventanas() == 0 ? "" : caja.textos());
        assertTrue(caja.textos().contains("Cambio: $95.00"), caja.textos());

        // En una computadora sin números a la derecha siempre está apagado: flechas, Supr y elegir en una lista siguen igual
        BloqNum.usar(() -> false);
        try {
            caja.escanear("7501000000371").escanear("7501000000372").teclas(KeyCode.UP, KeyCode.DELETE);
            assertEquals("Sardina en tomate 425 g", caja.enTicket());
            caja.teclas(KeyCode.F10).escribir("avena").teclas(KeyCode.DOWN, KeyCode.ENTER);
            assertEquals("Sardina en tomate 425 g, Avena 400 g", caja.enTicket());
            caja.teclas(KeyCode.F12, KeyCode.ENTER);
        } finally {
            BloqNum.usar(() -> true);
        }
        assertEquals(2, Contenedor.ventas().ventasDelTurno().size());
        caja.control(KeyCode.T).escribir("660").teclas(KeyCode.ENTER, KeyCode.ENTER);
        assertTrue(Contenedor.turnos().abierto().isEmpty(), caja.ventanas() == 0 ? "" : caja.textos());
    }

    /** Buscar, cambiar el precio, recibir mercancía y dar de alta lo que no está: todo en Productos. */
    @Test
    void productosEnUnaSolaPantalla() throws Exception {
        Pantalla p = panel().teclas(KeyCode.F4); // la de «Inventario», que ya es la misma
        assertEquals("", p.cursor(), "Listo para escanear");
        p.foto("30d-productos");

        // Escanear lo deja elegido; Enter lo abre en el precio; al guardar, otra vez en la lista
        p.escanear("7501000000301");
        assertEquals("Leche de cabra 1 L", p.productoElegido().nombre());
        p.teclas(KeyCode.ENTER);
        assertEquals("42.00", p.cursor());
        p.escribir("45").teclas(KeyCode.ENTER);
        assertEquals(4_500, leer(leche).precioCentavos());
        assertTrue(p.textos().contains("Se guardaron los cambios de «Leche de cabra 1 L»."), p.textos());

        // Con el foco en la lista, escanear busca el siguiente; Ctrl+E registra lo que llegó
        p.escanear("7501000000304").control(KeyCode.E).escribir("24").teclas(KeyCode.ENTER);
        assertTrue(p.textos().contains("«Refresco de limón 600 ml» pasó de 48 a 72."), p.textos());

        // Supr pregunta antes de desactivar y Esc lo deja como estaba; otro Esc vuelve a mostrar todo
        p.teclas(KeyCode.DELETE);
        assertTrue(p.textos().contains("¿Desactivar «Refresco de limón 600 ml»?"), p.textos());
        p.teclas(KeyCode.ESCAPE);
        assertEquals(1, p.renglones());
        p.teclas(KeyCode.ESCAPE);
        assertEquals("", p.cursor());
        assertTrue(p.renglones() >= 4);

        // Lo que no está se da de alta con el código que se acaba de escanear, sin volver a escribirlo
        p.escanear("7501000000395");
        assertTrue(p.textos().contains("Con Ctrl+N lo das de alta con ese código."), p.textos());
        p.control(KeyCode.N);
        assertEquals("", p.cursor(), "Falta el nombre");
        p.escribir("Atún en agua 140 g").teclas(KeyCode.ENTER).escribir("23.50").teclas(KeyCode.F9).enfocar(".check-box")
                .teclas(KeyCode.ENTER); // sobre una casilla, Enter también guarda
        Producto atun = Contenedor.productos().listar(new FiltroProductos("7501000000395", null, false, false)).get(0);
        assertEquals("Atún en agua 140 g 2350", atun.nombre() + " " + atun.precioCentavos());

        // Lo de vez en cuando también tiene su tecla, aunque «Ver más» esté recogido
        p.control(KeyCode.M);
        assertTrue(p.textos().contains("Movimientos de Atún en agua 140 g"), p.textos());
        p.foto("30e-movimientos").teclas(KeyCode.ESCAPE).control(KeyCode.J);
        assertTrue(p.textos().contains("Ajustar existencia"), p.textos());
        p.teclas(KeyCode.F6).foto("30f-ajuste").teclas(KeyCode.ESCAPE, KeyCode.F9).foto("30g-productos-todo");
        assertTrue(p.botones().contains("CTRL+J Ajustar existencia"), p.botones().toString());
        p.teclas(KeyCode.F9);
    }

    /** El peor espacio: 1000 × 640, la letra más grande y botones táctiles, en oscuro. */
    @Test
    void productosEnUnaPantallaChica() throws Exception {
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL)
                .conModo(ModoColor.OSCURO);
        Sesion.iniciar(jefe, grande);
        new Pantalla(Vista.PANEL_ADMINISTRADOR, grande, 1000, 640).teclas(KeyCode.F3).foto("30h-productos-1000x640")
                .teclas(KeyCode.F9).foto("30i-productos-todo-1000x640").teclas(KeyCode.F9);
    }

    /** El lector escribe donde esté el cursor: en una ventana abierta el código nunca queda como cantidad, precio o nombre. */
    @Test
    void elLectorNoEscribeDondeNoVa() throws Exception {
        Pantalla p = panel().teclas(KeyCode.F3).escanear("7501000000303").control(KeyCode.J).esperar();
        p.escanear("7501000000301");
        assertEquals("", p.cursor(), "Lo que cayó en la cantidad se quitó");
        assertEquals(1, p.ventanas(), "Y su Enter no guardó nada");
        assertTrue(p.textos().contains("no se tomó en cuenta"), p.textos());
        assertEquals(1, sonidos.get());
        p.teclas(KeyCode.ESCAPE, KeyCode.ENTER).esperar().escanear("7501000000301"); // editar: cursor en el precio
        assertEquals("18.50", p.cursor());
        assertEquals(1, p.ventanas());
        p.teclas(KeyCode.ESCAPE);

        // En un alta sí se sabe para qué es: cae en su campo aunque el cursor esté en otro
        p.control(KeyCode.N).teclas(KeyCode.F6).esperar();
        p.enFx(() -> {
            p.foco().getScene().getRoot().lookupAll(".text-field").stream().map(n -> (TextField) n)
                    .filter(t -> !t.isDisabled() && t.getPromptText().startsWith("Por ejemplo")).findFirst().orElseThrow().requestFocus();
            return null;
        });
        String antes = p.cursor();
        p.escanear("7501000000388");
        assertEquals(antes, p.cursor());
        assertEquals("7501000000388", p.enFx(() -> ((TextField) p.arriba().lookupAll(".text-field").iterator().next()).getText()));
        p.teclas(KeyCode.ESCAPE);
        assertEquals("Galletas de avena 170 g", Contenedor.productos().listar(new FiltroProductos("7501000000303", null, false,
                false)).get(0).nombre());

        // En una compra, escanear lleva a la cantidad de ese producto (y lo agrega si no estaba)
        Contenedor.proveedores().crear("Lácteos del Golfo", "", "", 0);
        p.control(KeyCode.D).control(KeyCode.E).esperar().escanear("7501000000301").escribir("6").escanear("7501000000302").escribir("12");
        assertTrue(p.textos().contains("Leche de cabra 1 L") && p.textos().contains("Jabón de barra 200 g"), p.textos());
        p.teclas(KeyCode.F6).foto("30j-compra-con-teclas").teclas(KeyCode.F12);
        assertEquals(0, p.ventanas(), p.ventanas() == 0 ? "" : p.textos());
        assertEquals("Con otro dinero", Contenedor.compras().deProveedor(Contenedor.proveedores().listar(false).get(0).id())
                .get(0).pago().etiqueta());
    }

    /** Lo que tiene el código de un paquete, y lo que sí existe pero no está a la vista: se dice, no se da de alta otra vez. */
    @Test
    void elCodigoDelSixYLoDesactivado() throws Exception {
        long agua = producto("7501000000319", "Agua mineral 355 ml", 1_400, 0, 12_000);
        Contenedor.paquetes().guardar(null, new Paquete(0, agua, "Six", 6, 7_800, "7501000000326"));
        Pantalla p = panel().teclas(KeyCode.F3).escanear("7501000000326");
        assertEquals("Agua mineral 355 ml", p.productoElegido().nombre());

        // En una compra se cuenta en piezas: cuatro six no son 4
        Contenedor.proveedores().crear("Aguas del Puerto", "", "", 0);
        p.control(KeyCode.D).control(KeyCode.E).esperar().escanear("7501000000326");
        assertTrue(p.textos().contains("Ese código es de «Six», que trae 6 piezas. Si llegaron 4, escribe 4x6."), p.textos());
        p.escribir("4x6");
        assertTrue(p.textos().contains("Si todavía no tienes los productos a la mano"), p.textos()); // nada suma: sin costo
        p.escanear("7501000000301").escribir("2");
        assertTrue(p.textos().contains("Es la suma de los productos; a uno le falta el costo."), p.textos());
        p.foto("30m-compra-six").teclas(KeyCode.F6, KeyCode.F12);
        assertEquals(36_000, leer(agua).existencia());

        // Desactivado, o tapado por un filtro
        p.teclas(KeyCode.F3).escanear("7501000000319").teclas(KeyCode.ENTER, KeyCode.ESCAPE, KeyCode.DELETE, KeyCode.ENTER)
                .escanear("7501000000319");
        assertEquals(0, p.renglones());
        assertTrue(p.textos().contains("«Agua mineral 355 ml» está desactivado. Para verlo, en «Ver más» elige mostrar «Todos»."),
                p.textos());
    }

    /** Un cero de más se pregunta una vez; si de verdad era así, otro Enter lo guarda. */
    @Test
    void unDedazoSePregunta() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        long id = producto("7501000000305", "Azúcar 1 kg", 2_950, 2_400, 12_000);
        Pantalla p = panel().teclas(KeyCode.F3).escanear("7501000000305").teclas(KeyCode.ENTER);
        p.escribir("2950").teclas(KeyCode.ENTER);
        assertTrue(p.textos().contains("El precio pasa de $29.50 a $2,950.00. Si está bien, Enter otra vez."), p.textos());
        assertEquals(2_950, leer(id).precioCentavos());
        p.escribir("20").teclas(KeyCode.ENTER);
        assertTrue(p.textos().contains("Se vende a $20.00 y cuesta $24.00: pierdes dinero."), p.textos());
        p.teclas(KeyCode.ENTER);
        assertEquals(2_000, leer(id).precioCentavos(), "De verdad lo iba a vender así");

        p.control(KeyCode.E).escribir("7501").teclas(KeyCode.ENTER);
        assertTrue(p.textos().contains("¿Llegaron 7501 piezas de «Azúcar 1 kg»? Si está bien, Enter otra vez."), p.textos());
        p.escribir("75").teclas(KeyCode.ENTER);
        assertEquals(87_000, leer(id).existencia());

        // Dar de alta lo que ya existe, y con un número mal tecleado: se dicen las dos cosas y no se guarda
        p.teclas(KeyCode.ESCAPE).control(KeyCode.N).escribir("7501000000350").teclas(KeyCode.ENTER).escribir("AZUCAR  1 kg")
                .teclas(KeyCode.ENTER).escribir("29.50").teclas(KeyCode.ENTER);
        assertTrue(p.textos().contains("El código no cuadra: quizá se tecleó mal un número. Escanéalo o revísalo. Ya tienes otro "
                + "«Azúcar 1 kg», a $20.00 y con el código 7501000000305. Si está bien, Enter otra vez."), p.textos());
        assertEquals("7501000000350", p.cursor(), "Listo para corregirlo");
        p.foto("30l-alta-repetida").teclas(KeyCode.ESCAPE);
        assertEquals(1, Contenedor.productos().listar(new FiltroProductos("Azúcar 1 kg", null, true, false)).size());
    }

    /** A quien solo recibe mercancía, Enter le abre la entrada; no ve costos ni lo del jefe. */
    @Test
    void elCajeroTambienRecibeMercancia() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        permisosDeAna(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        long antes = leer(leche).existencia();
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        Pantalla p = new Pantalla(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, 1280, 800);
        p.teclas(KeyCode.F9).foto("30k-productos-cajero");
        assertFalse(p.botones().stream().anyMatch(b -> b.contains("Desactivar") || b.contains("Editar") || b.contains("Excel")
                || b.contains("Nuevo") || b.contains("Ajustar")), p.botones().toString());
        p.teclas(KeyCode.F9).escanear("7501000000301").teclas(KeyCode.ENTER).escribir("6").teclas(KeyCode.ENTER);
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        assertEquals(antes + 6_000, leer(leche).existencia());
    }
}
