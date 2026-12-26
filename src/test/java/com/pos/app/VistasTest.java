package com.pos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Usuario;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.Estacion;
import com.pos.core.tema.GestorTema;
import com.pos.core.tema.Opciones.ModoColor;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.TamanoLetra;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.css.CssParser;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Carga cada pantalla real (FXML + controlador + CSS) sin mostrar ventanas y guarda una
 * captura en {@code target/capturas/}. Se omite si no hay entorno gráfico.
 */
class VistasTest {

    @TempDir
    static Path carpeta;

    private static ConexionBD bdConfigurada;
    private static Usuario ana;
    private static Usuario jefe;

    /** Las demás clases de prueba vuelven al reloj del sistema. */
    @org.junit.jupiter.api.AfterAll
    static void relojDelSistema() {
        Contenedor.usarRelojDePrueba(null);
    }

    private static final com.pos.ImpresoraPrueba impresora = new com.pos.ImpresoraPrueba();

    @BeforeAll
    static void preparar() throws Exception {
        boolean hayPantalla = System.getenv("DISPLAY") != null || System.getenv("WAYLAND_DISPLAY") != null;
        Assumptions.assumeTrue(hayPantalla, "Sin entorno gráfico: se omiten las pruebas de vistas");

        CompletableFuture<Void> listo = new CompletableFuture<>();
        try {
            Platform.startup(() -> listo.complete(null));
        } catch (IllegalStateException yaIniciado) {
            listo.complete(null);
        }
        listo.get(10, TimeUnit.SECONDS);
        com.pos.modulos.comun.BloqNum.usar(() -> true); // el teclado de quien corre las pruebas no decide
        // Si una prueba abre y cierra una ventana real, JavaFX no debe terminar al cerrarla
        Platform.setImplicitExit(false);

        // Fecha fija (martes 1 de diciembre de 2026, 11:00) que sigue avanzando: las capturas no dependen del día en que
        // corren, y lo que necesita que pase el tiempo (bloqueos, respaldos) sigue funcionando
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.Instant fija = java.time.LocalDateTime.of(2026, 12, 1, 11, 0).atZone(zona).toInstant();
        Contenedor.usarRelojDePrueba(java.time.Clock.offset(java.time.Clock.system(zona),
                java.time.Duration.between(java.time.Instant.now(), fija)));
        // Nunca se toca la impresora de quien corre las pruebas
        Contenedor.usarImpresoraDePrueba(impresora);
        com.pos.modulos.comun.Sonido.usar(() -> { });
        bdConfigurada = new ConexionBD(carpeta.resolve("vistas.db"));
        Contenedor.inicializar(bdConfigurada);
        Contenedor.configuracion().completar(com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto",
                "tortillas2026", "tortillas2026",
                List.of(new CajeroNuevo("Ana López", "4821"), new CajeroNuevo("Luis Mora", "1357"),
                        new CajeroNuevo("Marta Ruiz", "2468"))));
        List<Usuario> usuarios = Contenedor.usuarios().listarActivos();
        ana = usuarios.get(0);
        jefe = usuarios.get(usuarios.size() - 1);
        Files.createDirectories(Path.of("target", "capturas"));
    }

    @Test
    void configuracionInicial() throws Exception {
        Sesion.cerrar();
        capturar(Vista.CONFIGURACION_INICIAL, Apariencia.PREDETERMINADA, "1-configuracion-inicial");
    }

    @Test
    void recuperacionAlArrancar() throws Exception {
        Sesion.cerrar();
        // Falta la base y la computadora ya usaba OKZO (motivo por omisión)
        capturar(Vista.RECUPERACION, Apariencia.PREDETERMINADA, "0-recuperacion");
        // Texto distinto de «EMPEZAR DE CERO»: no hace nada y lo explica
        capturar(Vista.RECUPERACION, Apariencia.PREDETERMINADA, "0b-recuperacion-confirmacion-1000x640", raiz -> {
            ((TextField) raiz.lookup(".text-field")).setText("empezar");
            ((Button) raiz.lookupAll(".button").stream()
                    .filter(n -> "Empezar de cero".equals(((Button) n).getText()))
                    .findFirst().orElseThrow()).fire();
            assertTrue(raiz.lookupAll(".mensaje-error").stream().anyMatch(Node::isVisible));
        }, 1000, 640);
    }

    @Test
    void avisoDeArranque() throws Exception {
        Sesion.cerrar();
        PuestaEnMarcha.anotarAviso("Estos datos son de una versión más nueva de OKZO",
                "Los datos de la tienda los guardó una versión más nueva de OKZO. Instala esa versión (o una "
                        + "más reciente) para seguir. Esta versión no tocó nada.");
        capturar(Vista.AVISO_ARRANQUE, Apariencia.PREDETERMINADA, "0c-aviso-arranque-version-nueva");
    }

    @Test
    void inicioAvisaSiHayOtraBaseAnterior() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        Contenedor.anotarOtraBaseAnterior(true);
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "5b-jefe-inicio-otra-base",
                    raiz -> assertTrue(raiz.lookupAll(".mensaje-aviso").stream()
                            .anyMatch(n -> ((Label) n).getText().startsWith("Hay otra base"))));
        } finally {
            Contenedor.anotarOtraBaseAnterior(false);
        }
    }

    @Test
    void login() throws Exception {
        Sesion.cerrar();
        capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "2-login");
        // Al tocar la tarjeta de Ana aparece su teclado de PIN; la del jefe pide contraseña
        capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "2b-login-pin-cajero",
                raiz -> ((ToggleButton) raiz.lookupAll(".tarjeta-usuario").iterator().next()).fire());
        // Con Bloq Num apagado, el 5 de la derecha no escribe: se dice por qué, y al escribir se quita
        com.pos.modulos.comun.BloqNum.usar(() -> false);
        try {
            CompletableFuture<String> visto = new CompletableFuture<>();
            capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "2c-login-bloq-num", raiz -> {
                ((ToggleButton) raiz.lookupAll(".tarjeta-usuario").iterator().next()).fire();
                TextField pin = (TextField) raiz.lookup("#campoPin");
                Consumer<javafx.scene.input.KeyCode> tecla = t -> pin.fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", t, false, false, false, false));
                tecla.accept(javafx.scene.input.KeyCode.CLEAR);
                String alTeclear = textos(raiz);
                pin.setText("4");
                visto.complete(alTeclear.contains(com.pos.modulos.comun.BloqNum.AVISO) + " "
                        + textos(raiz).contains(com.pos.modulos.comun.BloqNum.AVISO));
                pin.clear();
                tecla.accept(javafx.scene.input.KeyCode.CLEAR);
            });
            assertEquals("true false", visto.get());
        } finally {
            com.pos.modulos.comun.BloqNum.usar(() -> true);
        }
    }

    @Test
    void asistenteDeAparienciaDelJefe() throws Exception {
        Sesion.iniciar(jefe, null);
        capturar(Vista.ASISTENTE_APARIENCIA, Apariencia.PREDETERMINADA, "3-asistente-jefe");
    }

    @Test
    void panelesConAparienciaPersonal() throws Exception {
        Apariencia deAna = Apariencia.PREDETERMINADA.conEstacion(Estacion.OTONO).conModo(ModoColor.OSCURO);
        Sesion.iniciar(ana, deAna);
        capturar(Vista.PANEL_TRABAJADOR, deAna, "4-caja-ana-otono-oscuro");
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "5-panel-jefe");
    }

    @Test
    void configuracionInicialMuestraLosAvisosAlTerminar() throws Exception {
        Sesion.cerrar();
        // Jefe y cajero con el mismo nombre (en una tienda NUEVA): el aviso va junto a la lista de cajeros
        Contenedor.inicializar(new ConexionBD(carpeta.resolve("tienda-nueva.db")));
        try {
            capturar(Vista.CONFIGURACION_INICIAL, Apariencia.PREDETERMINADA, "1b-configuracion-nombre-repetido", raiz -> {
                ((TextField) raiz.lookup("#nombreJefe")).setText("Ana");
                ((TextField) raiz.lookup("#contrasena")).setText("tortillas2026");
                ((TextField) raiz.lookup("#confirmacion")).setText("tortillas2026");
                @SuppressWarnings("unchecked")
                ListView<CajeroNuevo> lista = (ListView<CajeroNuevo>) raiz.lookup("#listaCajeros");
                lista.getItems().add(new CajeroNuevo("ana", "1234"));
                botonTerminar(raiz).fire();
                Label aviso = (Label) raiz.lookup("#mensajeCajero");
                assertTrue(aviso.isVisible() && aviso.getText().contains("igual que el jefe"), aviso.getText());
            });
        } finally {
            Contenedor.inicializar(bdConfigurada);
        }
        // Datos válidos pero la tienda ya está configurada: el aviso general debe quedar visible
        capturar(Vista.CONFIGURACION_INICIAL, Apariencia.PREDETERMINADA, "1c-configuracion-ya-configurada", raiz -> {
            ((TextField) raiz.lookup("#nombreJefe")).setText("Pepe");
            ((TextField) raiz.lookup("#contrasena")).setText("tortillas2026");
            ((TextField) raiz.lookup("#confirmacion")).setText("tortillas2026");
            botonTerminar(raiz).fire();
            Label aviso = (Label) raiz.lookup("#mensaje");
            assertTrue(aviso.isVisible() && aviso.isManaged() && !aviso.getText().isEmpty(), "Aviso general oculto");
        });
    }

    @Test
    void siOtraVentanaYaConfiguroLaTiendaSeOfreceIrAlLogin() throws Exception {
        Sesion.cerrar();
        CompletableFuture<Boolean> llegoAlLogin = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Stage ventana = new Stage();
                Navegador.iniciar(ventana);
                Navegador.mostrar(Vista.CONFIGURACION_INICIAL);
                Parent raiz = ventana.getScene().getRoot();
                raiz.applyCss(); // crea las pieles: el contenido del ScrollPane ya se puede buscar
                raiz.layout();
                // Formulario vacío: aun así debe ofrecer la salida, sin pedir datos que ya no sirven
                botonTerminar(raiz).fire();
                Button irALogin = (Button) raiz.lookup("#botonIrALogin");
                assertTrue(irALogin.isVisible(), "Debe ofrecerse la salida al inicio de sesión");
                irALogin.fire();
                // El login tiene el selector de usuarios
                Parent login = ventana.getScene().getRoot();
                login.applyCss();
                login.layout();
                llegoAlLogin.complete(login.lookup("#usuarios") != null);
            } catch (Throwable t) {
                llegoAlLogin.completeExceptionally(t);
            }
        });
        assertTrue(llegoAlLogin.get(15, TimeUnit.SECONDS));
    }

    private static Button botonTerminar(Parent raiz) {
        return raiz.lookupAll(".button").stream()
                .map(n -> (Button) n)
                .filter(b -> "Terminar configuración".equals(b.getText()))
                .findFirst().orElseThrow();
    }

    /** Caja con una venta en curso, el cobro y el corte (datos de ejemplo en la base de pruebas). */
    @Test
    void cajaConVentaCobroYCorte() throws Exception {
        bdConfigurada.usar(c -> {
            var st = c.createStatement();
            st.executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre, unidad, precio_centavos) VALUES "
                    + "('7501', 'Leche entera 1 L', 'PIEZA', 2950), ('7502', 'Refresco de cola 600 ml', 'PIEZA', 2100), "
                    + "('7503', 'Cerveza lata 355 ml', 'PIEZA', 2200)");
            st.executeUpdate("UPDATE productos SET es_alcohol = 1 WHERE codigo_barras = '7503'");
            // Solo en esta base de pruebas: la captura no depende de la hora en que corre
            st.executeUpdate("UPDATE regla_alcohol SET hora_inicio = '00:00', hora_fin = '23:59'");
            return null;
        });
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        Consumer<Parent> venta = raiz -> {
            TextField codigo = (TextField) raiz.lookup("#campoCodigo");
            for (String c : new String[]{"7501", "7501", "7502", "7503"}) {
                codigo.setText(c);
                codigo.fireEvent(new javafx.event.ActionEvent());
            }
        };
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "7-caja-venta", venta);
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "7b-caja-cobro",
                venta.andThen(raiz -> ((Button) raiz.lookup("#botonCobrar")).fire()));
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA.conEstacion(Estacion.VERANO), "7c-caja-corte-verano",
                raiz -> raiz.lookupAll(".button").stream().map(n -> (Button) n)
                        .filter(b -> "Corte".equals(b.getText())).findFirst().orElseThrow().fire());
    }

    /** Los productos de una prueba ya no salen en las listas de las demás (comparten la base). */
    private static void ocultarProductos(String codigos) {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET activo = 0 WHERE codigo_barras LIKE '" + codigos + "'"));
    }

    /** 1.2.4: con un producto en la lista, un número y Enter es siempre su cantidad: nunca agrega otro producto. */
    @Test
    void unNumeroYEnterEsLaCantidadYNuncaOtroProducto() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre,"
                + " unidad, precio_centavos) VALUES ('6601', 'Galletas de avena', 'PIEZA', 2000),"
                + " ('6602', 'Agua natural 1 L', 'PIEZA', 1200), ('5', 'Dulce de a cinco', 'PIEZA', 500),"
                + " ('6603', 'Limón', 'KG', 4000), ('6604000000017', 'Jugo de manzana 1 L', 'PIEZA', 2800)"));
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.BiConsumer<Parent, String> teclas = (raiz, texto) -> texto.chars()
                .forEach(l -> teclear(raiz, String.valueOf((char) l)));
        KeyCode enter = KeyCode.ENTER;
        KeyCode abajo = KeyCode.DOWN;
        KeyCode arriba = KeyCode.UP;
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "28a-caja-cantidad", raiz -> {
                TextField codigo = (TextField) raiz.lookup("#campoCodigo");
                StringBuilder pasos = new StringBuilder();
                escanear(raiz, "6601");
                teclas.accept(raiz, "5"); // hay un producto con código 5: aun así es la cantidad, y solo se dice abajo
                tecla(raiz, enter, false);
                pasos.append(ticket(raiz)).append('|').append(textoDe(raiz, "#pista")).append('|');
                tecla(raiz, enter, false); // un Enter de más no hace nada
                pasos.append(ticket(raiz)).append(((Label) raiz.lookup("#mensaje")).isVisible()).append('|');
                teclas.accept(raiz, "12"); // se ve en su renglón, con lo que costaría, antes de Enter
                esperar(150);
                refrescar(raiz);
                pasos.append(textoDe(raiz, ".cantidad-elegida")).append(textoDe(raiz, "#total")).append(textoDe(raiz, "#cuantos"))
                        .append(ticket(raiz)).append('|');
                tecla(raiz, abajo, false); // otra tecla también lo deja puesto
                pasos.append(ticket(raiz)).append('|');
                teclas.accept(raiz, "6602"); // al cuarto dígito ya es un código, y la cantidad no se toca
                pasos.append(codigo.getText()).append('|');
                codigo.fireEvent(new javafx.event.ActionEvent());
                pasos.append(ticket(raiz)).append('|');
                teclas.accept(raiz, "4");
                tecla(raiz, KeyCode.ESCAPE, false); // se arrepintió
                teclas.accept(raiz, "7");
                tecla(raiz, KeyCode.DELETE, false); // borra lo tecleado, no el renglón
                tecla(raiz, arriba, false);
                pasos.append(ticket(raiz)).append('|');
                refrescar(raiz);
                sinRecortes(raiz);
                tecla(raiz, KeyCode.DELETE, false); // ahora sí el renglón, y queda elegido otro
                teclas.accept(raiz, "3");
                tecla(raiz, enter, false);
                pasos.append(ticket(raiz));
                visto.set(pasos.toString());
            });
            assertEquals("[Galletas de avena 5]|¿Querías agregar «Dulce de a cinco», código 5? Teclea * y Enter|"
                    + "[Galletas de avena 5]false|12▏$240.0012[Galletas de avena 5]|[Galletas de avena 12]|6602|"
                    + "[Galletas de avena 12, Agua natural 1 L 1]|[Galletas de avena 12, Agua natural 1 L 1]|"
                    + "[Agua natural 1 L 3]", visto.get());

            // Un código corto se agrega con * ; si ya se dio Enter queriendo el código, * y Enter lo corrige
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "28b-caja-codigo-corto", raiz -> {
                StringBuilder pasos = new StringBuilder();
                escanear(raiz, "5"); // con la lista vacía no hay de quién sea la cantidad: es el código
                escanear(raiz, "6601");
                escanear(raiz, "*5");
                pasos.append(ticket(raiz)).append('|');
                tecla(raiz, abajo, false);
                teclas.accept(raiz, "5");
                tecla(raiz, enter, false);
                pasos.append(ticket(raiz)).append('|');
                teclas.accept(raiz, "*");
                ((TextField) raiz.lookup("#campoCodigo")).fireEvent(new javafx.event.ActionEvent());
                pasos.append(ticket(raiz)).append('|');
                escanear(raiz, "*");
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                escanear(raiz, "3*");
                pasos.append(textoDe(raiz, "#mensaje"));
                visto.set(pasos.toString());
            });
            assertEquals("[Dulce de a cinco 2, Galletas de avena 1]|[Dulce de a cinco 2, Galletas de avena 5]|"
                    + "[Dulce de a cinco 3, Galletas de avena 1]|Después del * va el código, por ejemplo *5.|"
                    + "Falta el código: 3*código.", visto.get());

            // El lector sin haber dado Enter: primero queda el número y luego entra lo escaneado. Con la lista vacía son
            // tantos de lo que se escanea. «5*» a mano y después el lector también vale
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "28b2-caja-cantidad-y-lector", raiz -> {
                StringBuilder pasos = new StringBuilder();
                teclas.accept(raiz, "2");
                esperar(200);
                lector(raiz, "6604000000017");
                pasos.append(ticket(raiz)).append('|');
                teclas.accept(raiz, "4");
                esperar(200);
                lector(raiz, "6604000000017");
                pasos.append(ticket(raiz)).append('|');
                escanear(raiz, "6601");
                teclas.accept(raiz, "3*");
                esperar(200);
                lector(raiz, "6604000000017");
                pasos.append(ticket(raiz)).append(((Label) raiz.lookup("#mensaje")).isVisible()).append('|');
                teclas.accept(raiz, "660"); // la computadora se traba a medio código: no se parte en «660» y otro código
                esperar(200);
                lector(raiz, "4000000017");
                pasos.append(ticket(raiz));
                visto.set(pasos.toString());
            });
            assertEquals("[Jugo de manzana 1 L 2]|[Jugo de manzana 1 L 5]|"
                    + "[Jugo de manzana 1 L 8, Galletas de avena 1]false|[Jugo de manzana 1 L 9, Galletas de avena 1]", visto.get());

            // Lo que el lector leyó y no entró suena y se recuerda, aunque lo siguiente sí entre; y al cobrar se pregunta
            java.util.concurrent.atomic.AtomicInteger sonidos = new java.util.concurrent.atomic.AtomicInteger();
            com.pos.modulos.comun.Sonido.usar(sonidos::incrementAndGet);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "28b3-caja-no-entro", raiz -> {
                StringBuilder pasos = new StringBuilder();
                TextField codigo = (TextField) raiz.lookup("#campoCodigo");
                escanear(raiz, "6601");
                lector(raiz, "7509999999990");
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                ((Button) raiz.lookup("#botonCobrar")).fire();
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                codigo.selectAll(); // como queda al devolverle el foco: lo que sigue lo reemplaza
                lector(raiz, "6604000000017");
                pasos.append(ticket(raiz)).append(textoDe(raiz, "#mensaje")).append('|');
                refrescar(raiz);
                sinRecortes(raiz);
                tecla(raiz, KeyCode.ESCAPE, false);
                pasos.append(((Label) raiz.lookup("#mensaje")).isVisible());
                visto.set(pasos.toString());
            });
            assertEquals("No encontramos el código «7509999999990». Búscalo por nombre con F10.|"
                    + "El código «7509999999990» no se ha agregado. Enter para agregarlo, o F12 otra vez para cobrar sin él.|"
                    + "[Galletas de avena 1, Jugo de manzana 1 L 1]No se agregó el código 7509999999990. Búscalo con F10, o Esc si "
                    + "ya no va.|false", visto.get());
            esperarA(() -> sonidos.get() == 1);

            // Por kilo: queda en la lista esperando su peso, que se teclea ahí mismo; sin él no se puede cobrar
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA.conModo(com.pos.core.tema.Opciones.ModoColor.OSCURO),
                    "28c-caja-pide-el-peso-oscuro", raiz -> {
                escanear(raiz, "6601");
                escanear(raiz, "6603");
                refrescar(raiz);
                sinRecortes(raiz);
                visto.set(((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().size() + "|"
                        + textoDe(raiz, ".cantidad-elegida") + "|" + textoDe(raiz, "#aviso") + "|" + textoDe(raiz, "#total"));
            });
            assertEquals("1|▏ kg|¿Cuánto pesa? Teclea los kilos, por ejemplo 0.350, y Enter.|$20.00", visto.get());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "28c2-caja-peso", raiz -> {
                StringBuilder pasos = new StringBuilder();
                escanear(raiz, "6601");
                escanear(raiz, "6603");
                refrescar(raiz);
                ((Button) raiz.lookup("#botonCobrar")).fire();
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                teclas.accept(raiz, "0,35"); // la coma vale por el punto
                tecla(raiz, enter, false);
                pasos.append(ticket(raiz)).append(textoDe(raiz, "#total")).append('|');
                teclas.accept(raiz, "1.5"); // el renglón sigue elegido: otro número es otro peso
                tecla(raiz, abajo, false);
                pasos.append(ticket(raiz)).append('|');
                teclas.accept(raiz, "350"); // en gramos: no se puede, y se dice cómo
                tecla(raiz, enter, false);
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                teclas.accept(raiz, "35");
                tecla(raiz, enter, false);
                pasos.append(textoDe(raiz, "#mensaje")).append('|');
                teclas.accept(raiz, "1.5");
                tecla(raiz, enter, false);
                escanear(raiz, "6603");
                tecla(raiz, KeyCode.ESCAPE, false); // no lo quiso
                pasos.append(ticket(raiz)).append(textoDe(raiz, "#aviso")).append('|');
                escanear(raiz, "6603");
                teclas.accept(raiz, "0.2");
                esperar(200);
                lector(raiz, "6604000000017"); // escaneó lo siguiente sin dar Enter: el peso queda y lo otro entra
                pasos.append(ticket(raiz)).append('|');
                escanear(raiz, "6603");
                lector(raiz, "6604000000017"); // sin peso no se sigue
                pasos.append(textoDe(raiz, "#mensaje"));
                visto.set(pasos.toString());
            });
            assertEquals("Falta el peso de «Limón». Tecléalo y Enter, o Esc para no agregarlo.|"
                    + "[Galletas de avena 1, Limón 0.350 kg]$34.00|[Galletas de avena 1, Limón 1.500 kg]|"
                    + "Son demasiados kilos: el máximo es 100. Si eran gramos, teclea 0.350 y Enter.|"
                    + "Quedaron 35.000 kg de «Limón». Si eran gramos, teclea 0.035 y Enter.|"
                    + "[Galletas de avena 1, Limón 1.500 kg]|"
                    + "[Galletas de avena 1, Limón 1.500 kg, Limón 0.200 kg, Jugo de manzana 1 L 1]|"
                    + "Falta el peso de «Limón». Tecléalo y Enter, o Esc para no agregarlo.", visto.get());
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
            capturar(Vista.PANEL_TRABAJADOR, grande, "28d-caja-1000x640", raiz -> {
                escanear(raiz, "6601");
                escanear(raiz, "6602");
            }, 1000, 640);
        } finally {
            com.pos.modulos.comun.Sonido.usar(() -> { });
            ocultarProductos("660%");
            ocultarProductos("5");
            Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
            for (var v : Contenedor.ventas().pausadas()) {
                if (v.nota().startsWith("Pausada al salir")) {
                    Contenedor.ventas().cancelarPausada(v.id(), Contenedor.auth().autorizarJefe("tortillas2026",
                            com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_PAUSADA));
                }
            }
            Sesion.cerrar();
        }
    }

    /** Espera a algo que corre en otro hilo (p. ej. el sonido). */
    private static void esperarA(java.util.function.BooleanSupplier listo) throws InterruptedException {
        for (int i = 0; i < 50 && !listo.getAsBoolean(); i++) {
            Thread.sleep(20);
        }
        assertTrue(listo.getAsBoolean());
    }

    /** 1.2.3: cada pantalla abre con lo esencial; «Ver más» despliega el resto y OKZO recuerda cómo lo dejó cada quien. */
    @Test
    void verMasDespliegaYSeRecuerdaPorPersona() throws Exception {
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.Function<Parent, String> columnas = raiz -> ((javafx.scene.control.TableView<?>) raiz
                .lookup(".table-view")).getVisibleLeafColumns().stream().map(javafx.scene.control.TableColumn::getText)
                .toList().toString();
        java.util.function.Function<Parent, String> botones = raiz ->
                botonesALaVista((Parent) raiz.lookup(".seccion-desplazable")).toString();
        java.util.function.Function<Parent, javafx.scene.control.ToggleButton> verMas = raiz ->
                (javafx.scene.control.ToggleButton) raiz.lookup(".seccion-desplazable .desglose");
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        productoJefe("6811", "Salsa de prueba 220 g", null, com.pos.core.model.Unidad.PIEZA, 1900, 1100, 0, 5_000, false);
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "29a-productos-desplegado", raiz -> {
                navegar(raiz, "Productos");
                refrescar(raiz);
                javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) raiz.lookup(".table-view");
                tabla.getSelectionModel().select(0);
                String recogido = columnas.apply(raiz) + botones.apply(raiz) + aLaVista(raiz.lookup(".combo-box"));
                verMas.apply(raiz).fire();
                refrescar(raiz);
                visto.set(recogido + "|" + columnas.apply(raiz) + botones.apply(raiz) + aLaVista(raiz.lookup(".combo-box")));
                sinRecortes(raiz);
                cabenLasColumnas(raiz);
            });
            assertEquals("[Producto, Precio, Existencia][CTRL+N Nuevo producto, ENTER Editar, CTRL+E Registrar entrada]false|"
                    + "[Código, Producto, Categoría, Precio, Costo, Existencia, Mínimo][CTRL+N Nuevo producto, "
                    + "Editar categorías…, Importar productos…, Exportar a Excel, ENTER Editar, CTRL+E Registrar entrada, "
                    + "CTRL+J Ajustar existencia, CTRL+M Movimientos, DEL Desactivar]true", visto.get());
            // Al volver a entrar sigue como lo dejó; con un filtro puesto, recogerlo no esconde el filtro
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "29b-productos-con-filtro", raiz -> {
                navegar(raiz, "Productos");
                refrescar(raiz);
                String recordado = columnas.apply(raiz);
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<Object> mostrar = (javafx.scene.control.ComboBox<Object>) raiz
                        .lookupAll(".combo-box").stream().skip(1).findFirst().orElseThrow();
                mostrar.getSelectionModel().select(1);
                verMas.apply(raiz).fire();
                refrescar(raiz);
                visto.set(recordado + "|" + columnas.apply(raiz) + aLaVista(mostrar));
            });
            assertEquals("[Código, Producto, Categoría, Precio, Costo, Existencia, Mínimo]|[Producto, Precio, Existencia]true",
                    visto.get());
            assertFalse(Contenedor.apariencia().desglosado("PRODUCTOS"));
            Contenedor.apariencia().desglosar("DINERO", true);
            Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
            assertFalse(Contenedor.apariencia().desglosado("DINERO"), "Lo del jefe no cambia lo de Ana");
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            for (String seccion : new String[] {"Dinero", "Reportes", "Inicio", "Proveedores", "Clientes", "Usuarios", "Cortes de caja",
                    "Configuración"}) {
                capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "29c-" + seccion.toLowerCase() + "-desplegado", raiz -> {
                    navegar(raiz, seccion);
                    refrescar(raiz);
                    if (seccion.equals("Configuración")) {
                        raiz.lookupAll(".titulo-apartado").stream().limit(3).map(n -> (javafx.scene.control.ToggleButton) n)
                                .forEach(javafx.scene.control.ToggleButton::fire);
                    } else if (verMas.apply(raiz) != null && !verMas.apply(raiz).isSelected()) {
                        verMas.apply(raiz).fire();
                    }
                    refrescar(raiz);
                    sinRecortes(raiz.lookup(".seccion-desplazable"));
                    cabenLasColumnas(raiz);
                });
            }
        } finally {
            for (String clave : new String[] {"PRODUCTOS", "DINERO", "REPORTES", "INICIO"}) {
                Contenedor.apariencia().desglosar(clave, false);
            }
            ocultarProductos("6811");
            Sesion.cerrar();
        }
    }

    /** 1.2.3: al elegir un renglón y luego otro, las letras del primero vuelven a su color (en claro y en oscuro). */
    @Test
    void lasLetrasDeLaTablaSeLeenAlCambiarDeRenglon() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        for (int i = 1; i <= 4; i++) {
            productoJefe("67" + i, "Contraste " + i, null, com.pos.core.model.Unidad.PIEZA, 1000 + i, 500, i == 2 ? 0 : 5_000, 0, false);
        }
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.Function<Parent, java.util.Map<String, Object>> colores = raiz -> {
            java.util.Map<String, Object> m = new java.util.TreeMap<>();
            raiz.lookupAll(".table-row-cell").stream().map(n -> (javafx.scene.control.TableRow<?>) n)
                    .filter(f -> f.getItem() instanceof com.pos.core.model.Producto && f.getIndex() < 6)
                    .forEach(f -> f.lookupAll(".text").stream().map(n -> (javafx.scene.text.Text) n)
                            .filter(t -> !t.getText().isBlank())
                            .forEach(t -> m.put(f.getIndex() + " " + t.getText(), t.getFill())));
            return m;
        };
        try {
            for (var modo : com.pos.core.tema.Opciones.ModoColor.values()) {
                Apariencia a = Apariencia.PREDETERMINADA.conModo(modo);
                Sesion.iniciar(jefe, a);
                capturar(Vista.PANEL_ADMINISTRADOR, a, "27-seleccion-" + modo.name().toLowerCase(), raiz -> {
                    navegar(raiz, "Productos");
                    javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) raiz.lookup(".table-view");
                    tabla.getSelectionModel().clearSelection();
                    refrescar(raiz);
                    var antes = colores.apply(raiz);
                    tabla.requestFocus();
                    for (int i : new int[] {0, 1, 2}) {
                        tabla.getSelectionModel().clearAndSelect(i);
                        refrescar(raiz);
                    }
                    var despues = colores.apply(raiz);
                    antes.keySet().removeIf(c -> c.startsWith("2 "));
                    despues.keySet().removeIf(c -> c.startsWith("2 "));
                    visto.set(antes + "\n" + despues);
                });
                String[] v = visto.get().split("\n");
                assertTrue(v[0].contains("Contraste") || v[0].length() > 20, v[0]);
                assertEquals(v[0], v[1], "En " + modo + ", cada letra vuelve a su color");
            }
        } finally {
            ocultarProductos("67_");
            Sesion.cerrar();
        }
    }

    /** 1.2.2: los botones y las teclas de Caja, acomodados como en Abarrotes Punto de Venta. */
    @Test
    void cajaAcomodadaComoAbarrotesPuntoDeVenta() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre,"
                + " unidad, precio_centavos, precio_mayoreo_centavos, existencia) VALUES ('7701', 'Galletas de nuez 90 g',"
                + " 'PIEZA', 2000, 1800, 40000), ('7702', 'Atún en agua 140 g', 'PIEZA', 2100, NULL, 12000),"
                + " ('7703', 'Aguacate', 'KG', 9000, NULL, 3500)"));
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        Contenedor.usuarios().cambiarPermisos(ana.id(),
                Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()),
                com.pos.core.model.Permiso.porOmision());
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        int pendientesAntes = Contenedor.ventas().pausadas().size();
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.Function<Parent, String> renglones = raiz -> ((javafx.scene.control.TableView<?>) raiz.lookup("#tabla"))
                .getItems().stream().map(x -> (com.pos.core.model.Caja.Renglon) x)
                .map(x -> x.nombre() + " " + x.unidad().formato(x.cantidad()) + " a " + x.precioUnitarioCentavos()).toList().toString();
        javafx.scene.input.KeyCode insertar = javafx.scene.input.KeyCode.INSERT;
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26a-caja-abarrotes", raiz -> {
                refrescar(raiz);
                assertEquals(List.of("F1 Ventas", "F2 Clientes", "F3 Productos", "F4 Inventario", "CTRL+D Proveedores",
                        "CTRL+T Corte", "CTRL+Q Salir", "ENTER Agregar Producto", "INS Varios", "CTRL+P Art. Común", "F10 Buscar",
                        "F11 Mayoreo", "F7 Entradas", "F8 Salidas", "DEL Borrar Art.", "F5 Cambiar", "F6 Pendiente",
                        "CTRL+DEL Eliminar", "F12 Cobrar", "F9 Ventas del día y Devoluciones"),
                        raiz.lookupAll(".button").stream().map(n -> (Button) n)
                                .filter(b -> aLaVista(b) && !b.getStyleClass().contains("pestana-ticket"))
                                .map(b -> conSuTecla(b).replaceAll(" \\(\\d+\\)$", "")).toList(),
                        "Todos a la vista, como en la foto y con su tecla");
                assertEquals(List.of("Código de Barras", "Producto", "Precio", "Cant.", "Importe", "Existencia"),
                        ((javafx.scene.control.TableView<?>) raiz.lookup("#tabla")).getVisibleLeafColumns().stream()
                                .map(javafx.scene.control.TableColumn::getText).toList());
                escanear(raiz, "3*7701"); // tres de un jalón
                escanear(raiz, "7702");
                refrescar(raiz);
                tecla(raiz, insertar, false); // Varios: la cantidad, en su renglón
                teclear(raiz, "2");
                tecla(raiz, javafx.scene.input.KeyCode.ENTER, false);
                teclear(raiz, "+");
                teclear(raiz, "+");
                teclear(raiz, "-");
                tecla(raiz, javafx.scene.input.KeyCode.P, true);
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "Por ejemplo: Dulces").setText("Dulces sueltos");
                campoConAyuda(deArriba(raiz), "En pesos").setText("4.50");
                boton(deArriba(raiz), "Agregar").fire();
                tecla(raiz, javafx.scene.input.KeyCode.UP, false);
                tecla(raiz, javafx.scene.input.KeyCode.UP, false);
                tecla(raiz, javafx.scene.input.KeyCode.F11, false);
                refrescar(raiz);
                visto.set(renglones.apply(raiz) + "|" + ((Label) raiz.lookup("#cuantos")).getText() + "|"
                        + ((Label) raiz.lookup("#total")).getText() + "|" + ((Label) raiz.lookup("#aviso")).getText());
                sinRecortes(raiz);
            });
            assertEquals("[Galletas de nuez 90 g 3 a 1800, Atún en agua 140 g 3 a 2100, Dulces sueltos 1 a 450]|7|$121.50|"
                    + "Galletas de nuez 90 g a precio de mayoreo: $18.00.", visto.get());

            // F6 deja el ticket en su pestaña; la pestaña lo trae de vuelta y el que estaba queda pendiente
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26b-caja-tickets", raiz -> {
                escanear(raiz, "7702");
                tecla(raiz, javafx.scene.input.KeyCode.F6, false);
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "Por ejemplo: Señora").setText("Señora del 5");
                boton(deArriba(raiz), "Dejar pendiente").fire();
                escanear(raiz, "7701");
                String antes = ((Button) raiz.lookup(".pestana-actual")).getText();
                boton(raiz, "Señora del 5").fire();
                refrescar(raiz);
                visto.set(antes.replaceAll("\\d+", "n") + "|" + ((Button) raiz.lookup(".pestana-actual")).getText() + "|"
                        + renglones.apply(raiz) + "|" + (Contenedor.ventas().pausadas().size() - pendientesAntes));
            });
            assertEquals("Ticket n|Señora del 5|[Atún en agua 140 g 1 a 2100]|1",
                    visto.get().replaceAll("\\|\\d+$", "|1"), visto.get());

            // Cobro: «Pagó Con» trae el total, el cambio se ve al escribir y F2 cobra sin más; abajo queda la última venta
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26c-cobro", raiz -> {
                escanear(raiz, "7701");
                tecla(raiz, javafx.scene.input.KeyCode.F12, false);
                refrescar(raiz);
                TextField pago = campoConAyuda(deArriba(raiz), "Monto");
                String inicial = pago.getText();
                pago.setText("50");
                refrescar(raiz);
                sinRecortes(deArriba(raiz));
                visto.set(inicial + "|" + ((Label) deArriba(raiz).lookup(".cambio")).getText());
            });
            assertEquals("20.00|$30.00", visto.get());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26d-caja-ultima-venta", raiz -> {
                escanear(raiz, "7701");
                tecla(raiz, javafx.scene.input.KeyCode.F12, false);
                refrescar(raiz);
                TextField pago = campoConAyuda(deArriba(raiz), "Monto");
                pago.setText("50");
                pago.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.F2, false, false, false, false));
                refrescar(raiz);
                visto.set(((Label) raiz.lookup("#ultimoTotal")).getText() + "|" + ((Label) raiz.lookup("#ultimoPago")).getText()
                        + "|" + ((Label) raiz.lookup("#ultimoCambio")).getText());
            });
            assertEquals("$20.00|$50.00|$30.00", visto.get());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26e-entradas", raiz -> {
                tecla(raiz, javafx.scene.input.KeyCode.F7, false);
                refrescar(raiz);
                visto.set(String.valueOf(chip(deArriba(raiz), "Entrada: entra dinero").isSelected()));
            });
            assertEquals("true", visto.get());
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
            capturar(Vista.PANEL_TRABAJADOR, grande, "26f-caja-1000x640", raiz -> escanear(raiz, "3*7701"), 1000, 640);
            capturar(Vista.PANEL_TRABAJADOR, grande, "26g-cobro-1000x640", raiz -> {
                escanear(raiz, "7701");
                tecla(raiz, javafx.scene.input.KeyCode.F12, false);
            }, 1000, 640);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "26h-caja-1024x768", raiz -> {
                escanear(raiz, "3*7701");
                escanear(raiz, "7702");
            }, 1024, 768);
        } finally {
            ocultarProductos("770_");
            Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
            for (var v : Contenedor.ventas().pausadas().stream().skip(pendientesAntes).toList()) {
                Contenedor.ventas().cancelarPausada(v.id(), Contenedor.auth().autorizarJefe("tortillas2026",
                        com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_PAUSADA));
            }
            Sesion.cerrar();
        }
    }

    /** Un cambio de más de $500 se confirma, con el foco en «Corregir»; Enter ahí vuelve al cobro sin cobrar. */
    @Test
    void unCambioGrandePideConfirmarConElFocoEnCorregir() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras,"
                + " nombre, unidad, precio_centavos) VALUES ('7501', 'Leche entera 1 L', 'PIEZA', 2950)"));
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        int pausadasAntes = Contenedor.ventas().pausadas().size();
        java.util.concurrent.atomic.AtomicReference<String> foco = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<String> trasCorregir = new java.util.concurrent.atomic.AtomicReference<>();
        // Escanea, abre el cobro, recibe $1000 por $29.50 y presiona Enter otra vez para finalizar
        java.util.function.Function<Parent, javafx.scene.layout.StackPane> hastaLaConfirmacion = raiz -> {
            TextField codigo = (TextField) raiz.lookup("#campoCodigo");
            codigo.setText("7501");
            codigo.fireEvent(new javafx.event.ActionEvent());
            ((Button) raiz.lookup("#botonCobrar")).fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            Parent cobro = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
            raiz.applyCss(); // el cuerpo va en un ScrollPane: su contenido existe hasta que tiene skin
            raiz.layout();
            TextField monto = cobro.lookupAll(".text-field").stream().map(n -> (TextField) n)
                    .filter(t -> t.getPromptText() != null && t.getPromptText().startsWith("Monto")).findFirst()
                    .orElseThrow();
            monto.setText("1000");
            monto.fireEvent(new javafx.event.ActionEvent()); // cubre el total: Enter cobra → pide confirmar
            Parent confirmacion = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
            assertTrue(confirmacion.lookupAll(".label").stream().anyMatch(n ->
                    ((javafx.scene.control.Label) n).getText().equals("¿Dar $970.50 de cambio?")), "Pide confirmar");
            return capas;
        };
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "15a-cobro-cambio-grande", raiz -> {
                hastaLaConfirmacion.apply(raiz);
                // El diálogo pide el foco en el siguiente turno de JavaFX; esto corre justo después
                Platform.runLater(() -> {
                    Node dueno = raiz.getScene().getFocusOwner();
                    foco.set(dueno instanceof Button b ? b.getText() : String.valueOf(dueno));
                });
            });
            assertEquals("Corregir", foco.get(), "El foco empieza en «Corregir»");
            // «Corregir» (Enter): se quita el pago de $1000 y su monto queda listo para reescribirlo; con $100 cobra
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "15b-cobro-tras-corregir", raiz -> {
                javafx.scene.layout.StackPane capas = hastaLaConfirmacion.apply(raiz);
                Platform.runLater(() -> {
                    try {
                        raiz.getScene().getFocusOwner().fireEvent(new javafx.scene.input.KeyEvent(
                                javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ENTER,
                                false, false, false, false));
                        Parent cobro = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                        TextField monto = cobro.lookupAll(".text-field").stream().map(n -> (TextField) n)
                                .filter(t -> t.getPromptText() != null && t.getPromptText().startsWith("Monto"))
                                .findFirst().orElseThrow();
                        boolean sinPagos = cobro.lookupAll(".label").stream().anyMatch(n ->
                                ((javafx.scene.control.Label) n).getText().startsWith("Se quitó el pago de $1,000.00"));
                        trasCorregir.set(capas.getChildren().size() + ":" + monto.getText() + ":" + sinPagos);
                    } catch (Throwable t) {
                        trasCorregir.set(t.toString());
                    }
                });
            });
            assertEquals("2:1000.00:true", trasCorregir.get(), "Corregir quita el pago y deja su monto para reescribirlo");
            java.util.concurrent.atomic.AtomicReference<String> cobrado = new java.util.concurrent.atomic.AtomicReference<>();
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "15c-cobro-corregido-y-cobrado", raiz -> {
                javafx.scene.layout.StackPane capas = hastaLaConfirmacion.apply(raiz);
                Parent confirmacion = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                // Esc también corrige
                confirmacion.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "",
                        "", javafx.scene.input.KeyCode.ESCAPE, false, false, false, false));
                Parent cobro = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                TextField monto = cobro.lookupAll(".text-field").stream().map(n -> (TextField) n)
                        .filter(t -> t.getPromptText() != null && t.getPromptText().startsWith("Monto")).findFirst()
                        .orElseThrow();
                String trasEsc = capas.getChildren().size() + ":" + monto.getText();
                // Un cambio grande que sí es correcto: se elige «Dar el cambio» a propósito
                monto.setText("600");
                monto.fireEvent(new javafx.event.ActionEvent());
                Parent otra = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                boton(otra, "Dar el cambio").fire();
                javafx.scene.control.Label aviso = (javafx.scene.control.Label) raiz.lookup("#aviso");
                cobrado.set(trasEsc + "|" + capas.getChildren().size() + "|" + aviso.getText());
            });
            assertTrue(cobrado.get().startsWith("2:1000.00|1|Folio "), cobrado.get());
            assertTrue(cobrado.get().endsWith("Cambio $570.50"), cobrado.get());
            assertEquals(pausadasAntes, Contenedor.ventas().pausadas().size());
        } finally {
            Sesion.cerrar();
        }
    }

    /** Horario de alcohol: la configuración inicial lo confirma; una tienda que actualizó lo confirma en Configuración. */
    @Test
    void elHorarioDeAlcoholSeConfirmaAlConfigurarYEnConfiguracion() throws Exception {
        Sesion.cerrar();
        ConexionBD nueva = new ConexionBD(carpeta.resolve("tienda-alcohol.db"));
        Contenedor.inicializar(nueva);
        try {
            capturar(Vista.CONFIGURACION_INICIAL, Apariencia.PREDETERMINADA, "16e-configuracion-inicial-alcohol", raiz -> {
                ((TextField) raiz.lookup("#nombreJefe")).setText("Don Beto");
                ((TextField) raiz.lookup("#contrasena")).setText("tortillas2026");
                ((TextField) raiz.lookup("#confirmacion")).setText("tortillas2026");
                TextField desde = (TextField) raiz.lookup("#alcoholDesde");
                TextField hasta = (TextField) raiz.lookup("#alcoholHasta");
                assertEquals("10:00|22:00", desde.getText() + "|" + hasta.getText(), "Sugiere 10:00 a 22:00");
                desde.setText("25");
                botonTerminar(raiz).fire();
                Label aviso = (Label) raiz.lookup("#mensajeAlcohol");
                assertTrue(aviso.isVisible() && aviso.getText().contains("hora de inicio"), aviso.getText());
                assertTrue(Contenedor.configuracion().requiereConfiguracionInicial(), "Nada se guardó");
            });
            // Corregido, termina (pasa al login) y el horario queda guardado y confirmado
            CompletableFuture<Boolean> terminada = new CompletableFuture<>();
            Platform.runLater(() -> {
                try {
                    Stage ventana = new Stage();
                    Navegador.iniciar(ventana);
                    Navegador.mostrar(Vista.CONFIGURACION_INICIAL);
                    Parent raiz = ventana.getScene().getRoot();
                    raiz.applyCss();
                    raiz.layout();
                    ((TextField) raiz.lookup("#nombreJefe")).setText("Don Beto");
                    ((TextField) raiz.lookup("#contrasena")).setText("tortillas2026");
                    ((TextField) raiz.lookup("#confirmacion")).setText("tortillas2026");
                    ((TextField) raiz.lookup("#alcoholDesde")).setText("9");
                    ((TextField) raiz.lookup("#alcoholHasta")).setText("21:30");
                    botonTerminar(raiz).fire();
                    terminada.complete(ventana.getScene().getRoot() != raiz);
                    ventana.hide();
                } catch (Throwable t) {
                    terminada.completeExceptionally(t);
                }
            });
            assertTrue(terminada.get(15, TimeUnit.SECONDS), "Pasó al login");
            var regla = new com.pos.core.dao.ReglaAlcoholDAOSQLite(nueva);
            assertTrue(regla.horarioConfirmado());
            assertEquals("09:00-21:30", regla.horario().inicio() + "-" + regla.horario().fin());
        } finally {
            Contenedor.inicializar(bdConfigurada);
        }
        // Tienda que actualizó desde la 1.0.0: Configuración lo marca sin confirmar; guardar lo confirma
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("UPDATE regla_alcohol SET confirmada = 0"));
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "16f0-inicio-alcohol-sin-confirmar", raiz -> {
                raiz.applyCss();
                raiz.layout();
                visto.set(raiz.lookupAll(".label").stream().filter(javafx.scene.Node::isVisible)
                        .map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("Caja no vende alcohol")).findFirst().orElse("(no está)"));
            });
            assertEquals("Caja no vende alcohol: falta confirmar el horario", visto.get(), "Inicio lo avisa al jefe");
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "16f-configuracion-alcohol-sin-confirmar", raiz -> {
                navegar(raiz, "Configuración");
                String antes = raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("Sin confirmar")).findFirst().orElse("(no está)");
                visto.set(antes);
                sinRecortes(raiz);
            });
            assertTrue(visto.get().startsWith("Sin confirmar: Caja no vende alcohol hasta que revises el horario"),
                    visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "16g-configuracion-alcohol-confirmado", raiz -> {
                navegar(raiz, "Configuración");
                boton(raiz, "Guardar horario").fire();
                visto.set(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("Horario confirmado")).findFirst().orElse("(no está)"));
            });
            assertEquals("Horario confirmado.", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "16g2-configuracion-alcohol-ya-confirmado", raiz -> {
                navegar(raiz, "Configuración");
                visto.set(String.valueOf(raiz.lookupAll(".label").stream().filter(javafx.scene.Node::isVisible)
                        .map(n -> ((Label) n).getText()).anyMatch(t -> t != null && t.startsWith("Verifica que el horario"))));
            });
            assertEquals("false", visto.get(), "Confirmado, ya no pide revisar el reglamento");
            assertTrue(Contenedor.tienda().horarioAlcoholConfirmado());
        } finally {
            bdConfigurada.usar(c -> c.createStatement().executeUpdate("UPDATE regla_alcohol SET confirmada = 1"));
            Sesion.cerrar();
        }
    }

    /** F2: la lista espera 150 ms tras la última tecla, pero Enter siempre agrega del texto actual, nunca de uno viejo. */
    @Test
    void laBusquedaEsperaLaUltimaTeclaYEnterUsaElTextoActual() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras,"
                + " nombre, unidad, precio_centavos) VALUES ('7601', 'Yogur natural 1 kg', 'PIEZA', 4950),"
                + " ('7603', 'Café de olla 250 g', 'PIEZA', 6400), ('7604', 'Yogur griego 500 g', 'PIEZA', 3900)"));
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16d-busqueda-f10", raiz -> {
                boton(raiz, "F10 Buscar").fire();
                raiz.applyCss();
                raiz.layout();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                TextField texto = (TextField) dialogo.lookup(".text-field");
                @SuppressWarnings("unchecked")
                javafx.scene.control.ListView<com.pos.core.model.Articulo> lista =
                        (javafx.scene.control.ListView<com.pos.core.model.Articulo>) dialogo.lookup(".list-view");
                // «yogur» busca en el acto (como si pasara la pausa) y luego se cambia a «cafe»: la lista vieja no vale
                texto.setText("yogur");
                texto.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.DOWN, false, false, false, false));
                String antes = lista.getItems().stream().map(com.pos.core.model.Articulo::nombre).toList().toString();
                // Eligió el natural y editó (se recuerda); lo vuelve a ver elegido, lo desmarca (Ctrl+clic) y edita otra
                // vez: lo que cuenta es lo elegido al empezar esta edición (nada), así que «Agregar» solo resalta
                lista.getSelectionModel().select(1);
                texto.setText("yogurt");
                texto.setText("yogur");
                lista.getSelectionModel().select(1);
                lista.getSelectionModel().clearSelection();
                texto.setText("yogurt");
                texto.setText("yogur");
                boton(dialogo, "Agregar").fire();
                String desmarcado = ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getItems().size()
                        + " " + lista.getSelectionModel().getSelectedItem().nombre();
                // Eligió el natural, editó y volvió; pasa la pausa y se le devuelve el natural; lo desmarca y pulsa
                // «Agregar» sin editar: el recuerdo ya se usó, así que solo se resalta el primero
                lista.getSelectionModel().select(1);
                texto.setText("yogurt");
                texto.setText("yogur");
                pasarPausaDeBusqueda(capas);
                desmarcado += " " + lista.getSelectionModel().getSelectedItem().nombre();
                lista.getSelectionModel().clearSelection();
                boton(dialogo, "Agregar").fire();
                desmarcado += " " + ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getItems().size()
                        + " " + lista.getSelectionModel().getSelectedItem().nombre();
                // Eligió la segunda (Yogur natural), escribe y borra una letra antes de la pausa: se le devuelve la suya
                lista.getSelectionModel().select(1);
                texto.setText("yogurt");
                texto.setText("yogur");
                boton(dialogo, "Agregar").fire();
                boton(raiz, "F10 Buscar").fire(); // el diálogo se cerró al agregar: se abre otro para seguir
                raiz.applyCss();
                raiz.layout();
                dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                texto = (TextField) dialogo.lookup(".text-field");
                lista = (javafx.scene.control.ListView<com.pos.core.model.Articulo>) dialogo.lookup(".list-view");
                texto.setText("yogur");
                texto.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.DOWN, false, false, false, false));
                texto.requestFocus();
                texto.setText("cafe de olla");
                String mientras = lista.getItems().size() + " visibles, esperando";
                // Doble clic o Enter en una fila de la lista vieja: no agrega, renueva la lista y la deja a la vista
                lista.getSelectionModel().select(0);
                lista.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.ENTER, false, false, false, false));
                String trasEnterEnLista = lista.getItems().stream().map(com.pos.core.model.Articulo::nombre).toList()
                        + " elegido " + lista.getSelectionModel().getSelectedItem().nombre() + " "
                        + ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getItems().size();
                // Escribir y borrar una letra antes de la pausa: la lista sigue valiendo y «Agregar» toma la primera
                texto.setText("cafe de oll");
                texto.setText("cafe de olla");
                boton(dialogo, "Agregar").fire();
                // Otra búsqueda: Enter en el campo antes de los 150 ms agrega del texto actual, no de la lista vieja
                boton(raiz, "F10 Buscar").fire();
                raiz.applyCss();
                raiz.layout();
                Parent tercero = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                TextField t3 = (TextField) tercero.lookup(".text-field");
                t3.setText("cafe");
                t3.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.DOWN, false, false, false, false));
                t3.requestFocus();
                t3.setText("yogur griego");
                t3.fireEvent(new javafx.event.ActionEvent());
                String ticket = ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getItems().stream()
                        .map(r -> ((com.pos.core.model.Caja.Renglon) r).nombre()).toList().toString();
                visto.set(antes + "|" + mientras + "|" + ticket + "|" + trasEnterEnLista + "|" + desmarcado);
                // Para la captura: la búsqueda abierta con la lista ya renovada
                boton(raiz, "F10 Buscar").fire();
                raiz.applyCss();
                raiz.layout();
                Parent otro = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                TextField t2 = (TextField) otro.lookup(".text-field");
                t2.setText("yogu");
                t2.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.DOWN, false, false, false, false));
            });
            String[] partes = visto.get().split("\\|");
            assertEquals("[Yogur griego 500 g, Yogur natural 1 kg]", partes[0]);
            assertEquals("2 visibles, esperando", partes[1], "La lista vieja sigue a la vista mientras pasa la pausa");
            assertEquals("[Yogur natural 1 kg, Café de olla 250 g, Yogur griego 500 g]", partes[2],
                    "Escribir y borrar devolvió la fila elegida (el natural, no el primero); luego el café; Enter agregó "
                            + "del texto actual");
            assertEquals("[Café de olla 250 g] elegido Café de olla 250 g 1", partes[3],
                    "Enter en la lista vieja no agregó: renovó la lista con el primero elegido");
            assertEquals("0 Yogur griego 500 g Yogur natural 1 kg 0 Yogur griego 500 g", partes[4],
                    "Lo desmarcado no se recupera: «Agregar» solo resaltó el primero y no agregó");
        } finally {
            Sesion.cerrar();
        }
    }

    /** Al reanudar: aviso de precios cambiados, confirmar quitar lo que ya no se vende, o pausar/cancelar si es todo. */
    @Test
    void alReanudarSeAvisaDePreciosYSeOfreceQuitarLoQueYaNoSeVende() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras,"
                + " nombre, unidad, precio_centavos) VALUES ('7501', 'Leche entera 1 L', 'PIEZA', 2950),"
                + " ('7502', 'Refresco de cola 600 ml', 'PIEZA', 2100)"));
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        com.pos.core.service.Ticket t = new com.pos.core.service.Ticket();
        Contenedor.ventas().agregar(t, Contenedor.catalogo().porCodigo("7501"), 1000);
        Contenedor.ventas().agregar(t, Contenedor.catalogo().porCodigo("7502"), 1000);
        Contenedor.ventas().pausar(t, "Prueba precios");
        Contenedor.ventas().agregar(t, Contenedor.catalogo().porCodigo("7502"), 1000);
        Contenedor.ventas().pausar(t, "Prueba sin productos");
        bdConfigurada.usar(c -> {
            var st = c.createStatement();
            st.executeUpdate("UPDATE productos SET precio_centavos = 3100 WHERE codigo_barras = '7501'");
            st.executeUpdate("UPDATE productos SET activo = 0 WHERE codigo_barras = '7502'");
            return null;
        });
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.BiConsumer<Parent, String> reanudar = (raiz, nota) -> {
            ((Button) raiz.lookup("#botonCambiar")).fire();
            raiz.applyCss();
            raiz.layout();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
            @SuppressWarnings("unchecked")
            javafx.scene.control.ListView<com.pos.core.model.Caja.VentaPausada> lista =
                    (javafx.scene.control.ListView<com.pos.core.model.Caja.VentaPausada>) dialogo.lookup(".list-view");
            lista.getSelectionModel().select(lista.getItems().stream().filter(v -> nota.equals(v.nota()))
                    .findFirst().orElseThrow());
            boton(dialogo, "Cambiar").fire();
        };
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16a-reanudar-precios-y-quitar", raiz -> {
                reanudar.accept(raiz, "Prueba precios");
                Platform.runLater(() -> { // después de que se ofrece quitar
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    Parent arriba = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    visto.set(((javafx.scene.control.Label) raiz.lookup("#aviso")).getText() + "|"
                            + arriba.lookupAll(".button").stream().map(n -> ((Button) n).getText()).toList());
                });
            });
            assertTrue(visto.get().startsWith("Ticket en pantalla: Prueba precios. Cambió el precio en el catálogo: "
                    + "Leche entera 1 L de $29.50 a $31.00."), visto.get());
            assertTrue(visto.get().contains("Quitar del ticket"), visto.get());
            // Confirmar «Quitar del ticket»: el aviso dice qué se quitó y sigue mostrando el precio cambiado
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16a2-reanudar-quitado", raiz -> {
                Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
                reanudar.accept(raiz, "Prueba precios");
                Platform.runLater(() -> {
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    Parent arriba = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    boton(arriba, "Quitar del ticket").fire();
                    visto.set(((javafx.scene.control.Label) raiz.lookup("#aviso")).getText() + "|"
                            + ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getItems().size());
                });
            });
            assertTrue(visto.get().startsWith("Se quitó del ticket lo que ya no se vende: Refresco de cola 600 ml. "
                    + "Cambió el precio en el catálogo: Leche entera 1 L de $29.50 a $31.00."), visto.get());
            assertTrue(visto.get().contains("deja con + en el renglón del precio nuevo todas las piezas (también las "
                    + "del renglón anterior) y después quita el renglón anterior"), visto.get());
            assertTrue(visto.get().endsWith("|1"), visto.get());
            // Por otro camino: «Corregir», luego F12 y «Quitar del ticket» desde ahí; el aviso de precio también queda
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16a3-reanudar-corregir-y-cobrar", raiz -> {
                Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
                reanudar.accept(raiz, "Prueba precios");
                Platform.runLater(() -> {
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    Parent arriba = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    boton(arriba, "Corregir").fire();
                    ((Button) raiz.lookup("#botonCobrar")).fire();
                    Parent otra = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    boton(otra, "Quitar del ticket").fire();
                    visto.set(((javafx.scene.control.Label) raiz.lookup("#aviso")).getText());
                });
            });
            assertTrue(visto.get().startsWith("Se quitó del ticket lo que ya no se vende: Refresco de cola 600 ml. "
                    + "Cambió el precio en el catálogo: Leche entera 1 L de $29.50 a $31.00."), visto.get());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16b-reanudar-sin-productos", raiz -> {
                reanudar.accept(raiz, "Prueba sin productos");
                Platform.runLater(() -> {
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    Parent arriba = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    visto.set(arriba.lookupAll(".button").stream().map(n -> ((Button) n).getText()).toList().toString());
                    sinRecortes(arriba);
                });
            });
            assertEquals("[Volver, Cancelar la venta, Dejar en pausa]", visto.get());
            // Volver deja un aviso; luego «Dejar en pausa» la regresa a la lista de pausadas
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "16c-reanudar-sin-productos-volver", raiz -> {
                Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
                reanudar.accept(raiz, "Prueba sin productos");
                Platform.runLater(() -> {
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    Parent arriba = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    boton(arriba, "Volver").fire();
                    String tras = ((javafx.scene.control.Label) raiz.lookup("#mensaje")).getText();
                    // Cobrar (F12) no abre la captura de pagos: vuelve a ofrecer pausar o cancelar
                    ((Button) raiz.lookup("#botonCobrar")).fire();
                    Parent otra = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    String titulo = otra.lookupAll(".label").stream().map(n -> ((javafx.scene.control.Label) n).getText())
                            .filter("Ningún producto se puede cobrar"::equals).findFirst().orElse("(otro diálogo)");
                    boton(otra, "Volver").fire();
                    visto.set(tras + "|" + titulo);
                });
            });
            assertEquals("Esta venta no se puede cobrar: déjala pendiente (F6) o elimínala.|Ningún producto se puede cobrar",
                    visto.get());
        } finally {
            bdConfigurada.usar(c -> {
                var st = c.createStatement();
                st.executeUpdate("UPDATE productos SET precio_centavos = 2950 WHERE codigo_barras = '7501'");
                st.executeUpdate("UPDATE productos SET activo = 1 WHERE codigo_barras = '7502'");
                return null;
            });
            // Las dos ventas quedaron reanudadas en pantallas descartadas: vuelven a la pausa y se cancelan
            Contenedor.ventas().recuperarReanudadas(new com.pos.core.service.Ticket());
            for (var v : Contenedor.ventas().pausadas()) {
                if (v.nota().startsWith("Prueba ")) {
                    Contenedor.ventas().cancelarPausada(v.id(), Contenedor.auth().autorizarJefe("tortillas2026",
                            com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_PAUSADA));
                }
            }
            Sesion.cerrar();
        }
    }

    /** Comportamientos de teclado de Caja: selección tras escanear, Enter único, peso inválido, ticket largo. */
    @Test
    void cajaFlujosDeTeclado() throws Exception {
        bdConfigurada.usar(c -> {
            var st = c.createStatement();
            st.executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre, unidad, precio_centavos) VALUES "
                    + "('7501', 'Leche entera 1 L', 'PIEZA', 2950), ('7502', 'Refresco de cola 600 ml', 'PIEZA', 2100), "
                    + "('7509', 'Queso fresco', 'KG', 18000)");
            for (int i = 10; i < 26; i++) {
                st.executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre, unidad, precio_centavos) "
                        + "VALUES ('80" + i + "', 'Producto de ejemplo " + i + "', 'PIEZA', " + (1000 + i * 37) + ")");
            }
            return null;
        });
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        // 1) El renglón recién escaneado queda seleccionado (+, − y Supr actúan sobre él)
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8-caja-seleccion", raiz -> {
            escanear(raiz, "7501");
            escanear(raiz, "7502");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<Object> tabla = (javafx.scene.control.TableView<Object>) raiz.lookup("#tabla");
            assertEquals(1, tabla.getSelectionModel().getSelectedIndex(), "Debe quedar elegido el refresco");
        });
        // 2) Efectivo exacto con un solo Enter
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8b-caja-enter-unico", raiz -> {
            escanear(raiz, "7501");
            ((Button) raiz.lookup("#botonCobrar")).fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            TextField monto = (TextField) capas.getChildren().get(1).lookupAll(".text-field").iterator().next();
            monto.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "Un Enter cobró y cerró el diálogo");
            assertTrue(((javafx.scene.control.Label) raiz.lookup("#aviso")).getText().startsWith("Folio"));
        });
        // 3) Peso 0: se sigue pidiendo, con el error a la vista y sin abrir ninguna ventana
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8c-caja-peso-invalido", raiz -> {
            escanear(raiz, "7509");
            refrescar(raiz);
            teclear(raiz, "0");
            tecla(raiz, javafx.scene.input.KeyCode.ENTER, false);
            refrescar(raiz);
            assertEquals(1, ((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().size());
            assertEquals("Teclea el peso en kilos, por ejemplo 0.350.", ((Label) raiz.lookup("#mensaje")).getText());
            assertEquals("▏ kg", ((Label) raiz.lookup(".cantidad-elegida")).getText(), "Sigue esperando el peso");
        });
        // 4) Devolución de un ticket largo en el peor espacio: 1000 × 640, letra 20, táctil
        com.pos.core.service.Ticket t = new com.pos.core.service.Ticket();
        for (int i = 10; i < 26; i++) {
            Contenedor.ventas().agregar(t, Contenedor.catalogo().porCodigo("80" + i), 1000);
        }
        long folio = Contenedor.ventas().cobrar(t, List.of(new com.pos.core.model.Caja.Pago(
                com.pos.core.model.Caja.MetodoPago.EFECTIVO, t.totalCentavos(), ""))).folio();
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        Sesion.iniciar(ana, grande);
        var desplazableDevolucion = new java.util.concurrent.atomic.AtomicReference<javafx.scene.control.ScrollPane>();
        capturar(Vista.PANEL_TRABAJADOR, grande, "8d-devolucion-larga-1000x640", raiz -> {
            abrirDevolucion(raiz);
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            TextField campoFolio = (TextField) capas.getChildren().get(2).lookupAll(".text-field").iterator().next();
            campoFolio.setText(Long.toString(folio));
            campoFolio.fireEvent(new javafx.event.ActionEvent());
            capas.applyCss();
            capas.layout();
            // El foco en el último campo desplaza la vista hasta él (nunca se captura a ciegas)
            var campos = new java.util.ArrayList<>(capas.getChildren().get(2).lookupAll(".text-field"));
            javafx.scene.control.ScrollPane desplazable =
                    (javafx.scene.control.ScrollPane) capas.getChildren().get(2).lookup(".scroll-pane");
            // En el siguiente turno: el foco inicial del diálogo (encolado al buscar) ya se aplicó
            Platform.runLater(() -> ((TextField) campos.get(campos.size() - 1)).requestFocus());
            desplazableDevolucion.set(desplazable);
        }, 1000, 640);
        // La captura corre después de lo encolado por el foco: la vista ya debe estar abajo
        CompletableFuture<Double> vvalue = new CompletableFuture<>();
        Platform.runLater(() -> vvalue.complete(desplazableDevolucion.get().getVvalue()));
        double v = vvalue.get(5, TimeUnit.SECONDS);
        assertTrue(v > 0.5, "La vista siguió al foco hasta el último campo: vvalue=" + v);
        var aperturaVista = new java.util.concurrent.atomic.AtomicReference<javafx.scene.control.ScrollPane>();
        // 5) Otra ventana hace el corte con esta Caja vacía: el siguiente escaneo ofrece abrir aquí mismo
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8e-caja-turno-cerrado-fuera", raiz -> {
            var resumen = Contenedor.turnos().resumen();
            Contenedor.turnos().cerrar(resumen, resumen.esperadoCentavos());
            Contenedor.respaldos().trasCorte(); // como hace Caja al cerrar el turno
            escanear(raiz, "7501");
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            assertEquals(2, capas.getChildren().size(), "Se ofreció la apertura");
            assertEquals("7501", ((TextField) raiz.lookup("#campoCodigo")).getText(), "El código se conserva");
            aperturaVista.set((javafx.scene.control.ScrollPane) capas.getChildren().get(1).lookup(".scroll-pane"));
        });
        // Un diálogo corto se ve completo, sin desplazamiento (el texto con salto de línea no lo recorta)
        CompletableFuture<Double> falta = new CompletableFuture<>();
        Platform.runLater(() -> {
            var sp = aperturaVista.get();
            falta.complete(sp.getContent().getLayoutBounds().getHeight() - sp.getViewportBounds().getHeight());
        });
        assertTrue(falta.get(5, TimeUnit.SECONDS) <= 1, "La apertura cabe sin desplazar");

        // 6) Otra ventana abre el turno mientras se muestra la apertura: se continúa en ese turno
        CompletableFuture<Integer> capasTrasAbrir = new CompletableFuture<>();
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8f-caja-turno-abierto-fuera", raiz -> {
            Contenedor.turnos().abrir(50_000); // "la otra ventana"
            // La apertura se muestra en el siguiente turno de JavaFX (Platform.runLater en initialize)
            Platform.runLater(() -> {
                try {
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    capas.applyCss();
                    TextField fondo = (TextField) capas.getChildren().get(1).lookupAll(".text-field").iterator().next();
                    fondo.setText("300");
                    fondo.fireEvent(new javafx.event.ActionEvent());
                    capasTrasAbrir.complete(capas.getChildren().size());
                } catch (Throwable falla) {
                    capasTrasAbrir.completeExceptionally(falla);
                }
            });
        });
        assertEquals(1, capasTrasAbrir.get(5, TimeUnit.SECONDS), "La apertura se cerró y se sigue en el turno existente");

        // 7) El turno se cierra mientras se captura un peso: se deja de pedir, se ofrece la apertura, el código queda
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8g-caja-turno-cerrado-en-peso", raiz -> {
            escanear(raiz, "7509");
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            var resumen = Contenedor.turnos().resumen();
            Contenedor.turnos().cerrar(resumen, resumen.esperadoCentavos());
            Contenedor.respaldos().trasCorte(); // como hace Caja al cerrar el turno
            for (String l : new String[] {"0", ".", "5"}) {
                teclear(raiz, l);
            }
            tecla(raiz, javafx.scene.input.KeyCode.ENTER, false);
            assertEquals(2, capas.getChildren().size());
            assertEquals("Abrir caja", ((javafx.scene.control.Label) capas.getChildren().get(1).lookup(".dialogo-titulo")).getText());
            assertEquals("7509", ((TextField) raiz.lookup("#campoCodigo")).getText(), "El código se conserva");
        });

        // 8) La contraseña del jefe se borra al cancelar, aunque la pantalla registre su propio alCerrar
        capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "8h-autorizacion-cancelada", raiz -> {
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            var autorizacion = new com.pos.modulos.trabajador.dialogos.AutorizacionDialogo(
                    com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_VENTA, "Prueba");
            autorizacion.alCerrar(() -> { }).mostrar(capas, a2 -> { });
            capas.applyCss();
            javafx.scene.control.PasswordField clave = (javafx.scene.control.PasswordField)
                    capas.getChildren().get(capas.getChildren().size() - 1).lookup(".password-field");
            clave.setText("secreta");
            autorizacion.cerrar();
            assertEquals("", clave.getText(), "No queda escrita");
        });

        // 9) Devolución larga: mientras el jefe autoriza, otra ventana devuelve parte del último producto.
        //    La recarga deja el foco en ese renglón (fuera de la vista inicial) y la vista baja hasta él.
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        com.pos.core.service.Ticket t2 = new com.pos.core.service.Ticket();
        for (int i = 10; i < 25; i++) {
            Contenedor.ventas().agregar(t2, Contenedor.catalogo().porCodigo("80" + i), 1000);
        }
        Contenedor.ventas().agregar(t2, Contenedor.catalogo().porCodigo("8025"), 2000);
        long folio2 = Contenedor.ventas().cobrar(t2, List.of(new com.pos.core.model.Caja.Pago(
                com.pos.core.model.Caja.MetodoPago.EFECTIVO, t2.totalCentavos(), ""))).folio();
        Sesion.iniciar(ana, grande);
        CompletableFuture<Double> recarga = new CompletableFuture<>();
        capturar(Vista.PANEL_TRABAJADOR, grande, "8i-devolucion-recarga", raiz -> {
            abrirDevolucion(raiz);
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent devolucion = (Parent) capas.getChildren().get(2);
            TextField campoFolio = (TextField) devolucion.lookupAll(".text-field").iterator().next();
            campoFolio.setText(Long.toString(folio2));
            campoFolio.fireEvent(new javafx.event.ActionEvent());
            // En otro turno de JavaFX, como el cajero real: el foco inicial del diálogo ya se aplicó
            Platform.runLater(() -> {
                try {
                    capas.applyCss();
                    capas.layout();
                    var campos = new java.util.ArrayList<>(devolucion.lookupAll(".text-field"));
                    ((TextField) campos.get(campos.size() - 1)).setText("2");
                    devolucion.lookupAll(".button").stream().map(n -> (Button) n)
                            .filter(b -> "Devolver".equals(b.getText())).findFirst().orElseThrow().fire();
                    assertEquals(4, capas.getChildren().size(), "Se pidió la autorización");
                    // "La otra ventana" devuelve 1 de las 2 piezas del último producto
                    long linea = Contenedor.devoluciones().buscar(folio2).lineas().stream()
                            .filter(l -> l.nombre().endsWith("25")).findFirst().orElseThrow().lineaId();
                    var importe = Contenedor.devoluciones().calcularReembolso(folio2, java.util.Map.of(linea, 1000L));
                    Contenedor.devoluciones().devolver(folio2, java.util.Map.of(linea, 1000L), importe,
                            Contenedor.auth().autorizarJefe("tortillas2026",
                                    com.pos.core.service.AuthService.Autorizacion.Operacion.DEVOLUCION));
                    capas.applyCss();
                    javafx.scene.control.PasswordField clave = (javafx.scene.control.PasswordField)
                            capas.getChildren().get(3).lookup(".password-field");
                    clave.setText("tortillas2026");
                    clave.fireEvent(new javafx.event.ActionEvent());
                    assertEquals(3, capas.getChildren().size(), "La devolución sigue abierta para corregir");
                    // Dos turnos después: ya corrió la restauración de foco encolada al cerrar la autorización
                    Platform.runLater(() -> Platform.runLater(() -> {
                        try {
                            var nuevos = new java.util.ArrayList<>(devolucion.lookupAll(".text-field"));
                            TextField ultimo = (TextField) nuevos.get(nuevos.size() - 1);
                            assertEquals(ultimo, raiz.getScene().getFocusOwner(), "El foco quedó en el renglón a corregir");
                            assertEquals("2", ultimo.getText(), "Se conservó lo capturado");
                            recarga.complete(((javafx.scene.control.ScrollPane) devolucion.lookup(".scroll-pane")).getVvalue());
                        } catch (Throwable falla) {
                            recarga.completeExceptionally(falla);
                        }
                    }));
                } catch (Throwable falla) {
                    recarga.completeExceptionally(falla);
                }
            });
        }, 1000, 640);
        double vRecarga = recarga.get(5, TimeUnit.SECONDS);
        assertTrue(vRecarga > 0.5, "La vista bajó hasta el renglón a corregir: vvalue=" + vRecarga);

        // 10) Otra ventana devuelve por completo el único renglón pedido: se pide confirmar la exclusión (visible,
        //     con el foco); "Corregir" regresa a la primera cantidad, y Devolver la vuelve a pedir (nunca en silencio)
        com.pos.core.service.Ticket t3 = new com.pos.core.service.Ticket();
        for (int i = 10; i < 26; i++) {
            Contenedor.ventas().agregar(t3, Contenedor.catalogo().porCodigo("80" + i), 1000);
        }
        long folio3 = Contenedor.ventas().cobrar(t3, List.of(new com.pos.core.model.Caja.Pago(
                com.pos.core.model.Caja.MetodoPago.EFECTIVO, t3.totalCentavos(), ""))).folio();
        CompletableFuture<Void> exclusion = new CompletableFuture<>();
        capturar(Vista.PANEL_TRABAJADOR, grande, "8j-devolucion-excluido", raiz -> {
            abrirDevolucion(raiz);
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent devolucion = (Parent) capas.getChildren().get(2);
            TextField campoFolio = (TextField) devolucion.lookupAll(".text-field").iterator().next();
            campoFolio.setText(Long.toString(folio3));
            campoFolio.fireEvent(new javafx.event.ActionEvent());
            Platform.runLater(() -> {
                try {
                    capas.applyCss();
                    capas.layout();
                    var campos = new java.util.ArrayList<>(devolucion.lookupAll(".text-field"));
                    ((TextField) campos.get(campos.size() - 1)).setText("1");
                    Button devolver = devolucion.lookupAll(".button").stream().map(n -> (Button) n)
                            .filter(b -> "Devolver".equals(b.getText())).findFirst().orElseThrow();
                    devolver.fire();
                    long linea = Contenedor.devoluciones().buscar(folio3).lineas().stream()
                            .filter(l -> l.nombre().endsWith("25")).findFirst().orElseThrow().lineaId();
                    var importe = Contenedor.devoluciones().calcularReembolso(folio3, java.util.Map.of(linea, 1000L));
                    Contenedor.devoluciones().devolver(folio3, java.util.Map.of(linea, 1000L), importe,
                            Contenedor.auth().autorizarJefe("tortillas2026",
                                    com.pos.core.service.AuthService.Autorizacion.Operacion.DEVOLUCION));
                    capas.applyCss();
                    javafx.scene.control.PasswordField clave = (javafx.scene.control.PasswordField)
                            capas.getChildren().get(3).lookup(".password-field");
                    clave.setText("tortillas2026");
                    clave.fireEvent(new javafx.event.ActionEvent());
                    assertEquals(4, capas.getChildren().size(), "Se pide confirmar la exclusión");
                    Parent confirmacion = (Parent) capas.getChildren().get(3);
                    // Era lo único pedido: no se ofrece "continuar", sino cerrar o corregir
                    assertEquals("Ya no queda nada que devolver",
                            ((javafx.scene.control.Label) confirmacion.lookup(".dialogo-titulo")).getText());
                    Platform.runLater(() -> {
                        try {
                            Node foco = raiz.getScene().getFocusOwner();
                            assertTrue(foco != null && esDescendiente(foco, confirmacion), "El foco está en la confirmación");
                            boton(confirmacion, "Corregir").fire();
                            Platform.runLater(() -> {
                                try {
                                    var nuevos = new java.util.ArrayList<>(devolucion.lookupAll(".text-field"));
                                    assertEquals(nuevos.get(1), raiz.getScene().getFocusOwner(),
                                            "El foco volvió a la primera cantidad (enfoqueInicial)");
                                    // Pide otro producto: ahora sí se ofrece continuar sin el agotado
                                    ((TextField) nuevos.get(1)).setText("1");
                                    devolver.fire();
                                    Parent otra = (Parent) capas.getChildren().get(3);
                                    assertEquals("Productos ya devueltos",
                                            ((javafx.scene.control.Label) otra.lookup(".dialogo-titulo")).getText());
                                    boton(otra, "Continuar sin ellos").fire();
                                    Parent autorizacion = (Parent) capas.getChildren().get(3);
                                    assertEquals("Autorización del jefe",
                                            ((javafx.scene.control.Label) autorizacion.lookup(".dialogo-titulo")).getText());
                                    // El jefe cancela; al volver a Devolver, la exclusión confirmada no se pregunta otra vez
                                    boton(autorizacion, "Cancelar").fire();
                                    devolver.fire();
                                    assertEquals("Autorización del jefe", ((javafx.scene.control.Label)
                                            capas.getChildren().get(3).lookup(".dialogo-titulo")).getText());
                                    exclusion.complete(null);
                                } catch (Throwable falla) {
                                    exclusion.completeExceptionally(falla);
                                }
                            });
                        } catch (Throwable falla) {
                            exclusion.completeExceptionally(falla);
                        }
                    });
                } catch (Throwable falla) {
                    exclusion.completeExceptionally(falla);
                }
            });
        }, 1000, 640);
        exclusion.get(5, TimeUnit.SECONDS);
    }

    /** Panel del jefe: las tres navegaciones, productos, categorías e inventario (sección C). */
    @Test
    void jefeCatalogoEInventario() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        long lacteos = categoria("Lácteos");
        long botanas = categoria("Botanas");
        categoria("Limpieza");
        bdConfigurada.usar(c -> c.createStatement().executeUpdate(
                "INSERT OR IGNORE INTO proveedores (nombre, telefono) VALUES ('Distribuidora del Golfo', '833 000 0000')"));
        productoJefe("9701", "Leche deslactosada 1 L", lacteos, com.pos.core.model.Unidad.PIEZA, 3150, 2400, 12_000, 6_000, false);
        productoJefe("9702", "Papas sal 45 g", botanas, com.pos.core.model.Unidad.PIEZA, 1900, 1200, 10_000, 40_000, false);
        productoJefe("9703", "Cerveza clara 355 ml", null, com.pos.core.model.Unidad.PIEZA, 2300, 1500, 24_000, 30_000, true);
        productoJefe(null, "Frijol negro a granel", null, com.pos.core.model.Unidad.KG, 3600, 2400, 5_000, 2_500, false);
        long refresco = productoJefe("9705", "Refresco retornable 2 L", null, com.pos.core.model.Unidad.PIEZA, 3500, 0, 0, 0, false);
        Contenedor.productos().cambiarActivo(refresco, false);

        // 1) Menú lateral: Inicio con el stock por acabarse
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9-jefe-inicio-menu", raiz -> {
            assertFalse(raiz.lookupAll(".nav-item").isEmpty(), "Hay menú lateral");
            assertTrue(raiz.lookupAll(".etiqueta-stock-bajo").size() >= 2, "Leche y frijol en su mínimo");
        });

        // 2) Productos: Ctrl+N, el Enter del lector en el código no guarda, alta por teclado
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9b-jefe-productos", raiz -> {
            navegar(raiz, "Productos");
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            raiz.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.N, false, true, false, false));
            assertEquals(2, capas.getChildren().size(), "Ctrl+N abre el alta");
            Parent dialogo = (Parent) capas.getChildren().get(1);
            capas.applyCss();
            TextField codigo = campoConAyuda(dialogo, "Escanéalo");
            TextField nombre = campoConAyuda(dialogo, "Por ejemplo: Leche");
            codigo.setText("9799");
            codigo.fireEvent(new javafx.event.ActionEvent());
            assertEquals(2, capas.getChildren().size(), "El Enter del lector no guarda");
            assertEquals(nombre, raiz.getScene().getFocusOwner(), "Pasa al nombre");
            nombre.setText("Galletas María 170 g");
            TextField precio = campoConAyuda(dialogo, "Por ejemplo 29.50");
            precio.setText("18.50");
            precio.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "Se guardó");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            assertTrue(tabla.getItems().stream().anyMatch(pr -> pr.nombre().equals("Galletas María 170 g")));
            assertFalse(tabla.getItems().stream().anyMatch(pr -> pr.id() == refresco), "Desactivado oculto");
        });

        // 2b) Alta: escribir la existencia inicial en piezas y luego elegir Kilo pide confirmarla por kilo
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9b2-alta-unidad", raiz -> {
            navegar(raiz, "Productos");
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            raiz.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.N, false, true, false, false));
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            campoConAyuda(dialogo, "Por ejemplo: Leche").setText("Cacahuate japonés");
            campoConAyuda(dialogo, "Por ejemplo 29.50").setText("12.00");
            // "Stock mínimo" y "Existencia inicial" tienen el mismo ejemplo: la existencia es el segundo
            TextField inicial = dialogo.lookupAll(".text-field").stream().map(n -> (TextField) n)
                    .filter(t -> t.getPromptText() != null && t.getPromptText().startsWith("Piezas"))
                    .reduce((primero, segundo) -> segundo).orElseThrow();
            inicial.setText("12");
            elegirUnidad(dialogo, "Kilo");
            assertTrue(inicial.getStyleClass().contains("campo-a-revisar"), "La existencia estaba pensada en piezas");
            inicial.fireEvent(new javafx.event.ActionEvent());
            String confirmacion = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(confirmacion.contains("existencia inicial 12"), confirmacion);
            assertEquals(2, capas.getChildren().size(), "No se da de alta sin confirmar");
            // Corrige la existencia en kilos: el aviso ya no la menciona, solo lo que sigue pendiente
            inicial.setText("8");
            String alCorregir = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertFalse(alCorregir.contains("existencia inicial"), alCorregir);
            assertTrue(alCorregir.contains("Confirma el precio de $12.00 por kilo"), alCorregir);
            assertTrue(Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos(
                    "Cacahuate japonés", null, true, false)).isEmpty());
        });

        // 3) Editar: la unidad ya no se puede cambiar (tiene movimientos)
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c-producto-editar", raiz -> {
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream()
                    .filter(pr -> pr.nombre().startsWith("Leche deslactosada")).findFirst().orElseThrow());
            boton((Parent) raiz, "Editar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            assertEquals(2, capas.getChildren().size());
            assertTrue(capas.getChildren().get(1).lookupAll(".chip").stream().allMatch(Node::isDisabled), "Unidad fija");
        });

        // 3b) Edición concurrente: otra ventana marca las papas como alcohol mientras el jefe cambia el nombre
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c2-producto-conflicto", raiz -> {
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            var papas = tabla.getItems().stream().filter(pr -> pr.nombre().startsWith("Papas")).findFirst().orElseThrow();
            tabla.getSelectionModel().select(papas);
            boton((Parent) raiz, "Editar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            // "La otra ventana"
            var abierto = com.pos.core.model.Inventario.DatosProducto.de(papas);
            Contenedor.productos().editar(papas.id(), abierto, new com.pos.core.model.Inventario.DatosProducto(
                    abierto.codigoBarras(), abierto.nombre(), abierto.categoriaId(), abierto.proveedorId(), abierto.unidad(),
                    abierto.precioCentavos(), abierto.costoCentavos(), abierto.stockMinimo(), true));
            TextField nombre = campoConAyuda(dialogo, "Por ejemplo: Leche");
            nombre.setText("Papas con sal 45 g");
            nombre.fireEvent(new javafx.event.ActionEvent());
            assertEquals(2, capas.getChildren().size(), "No se guardó: hay que revisar");
            javafx.scene.control.CheckBox alcohol = (javafx.scene.control.CheckBox) dialogo.lookup(".check-box");
            assertTrue(alcohol.isSelected(), "Lo que el jefe no tocó se puso al día");
            assertEquals("Papas con sal 45 g", nombre.getText(), "Su captura se conserva");
            nombre.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "El segundo Guardar sí guarda");
            var guardado = Contenedor.productos().buscar(papas.id());
            assertEquals("Papas con sal 45 g", guardado.nombre());
            assertTrue(guardado.esAlcohol(), "El cambio de la otra ventana se conservó");
            // Se deja como estaba para los pasos siguientes
            var ahora = com.pos.core.model.Inventario.DatosProducto.de(guardado);
            Contenedor.productos().editar(papas.id(), ahora, abierto);
        });

        // 3c) Otra ventana crea una categoría, se la asigna y cambia la unidad mientras el jefe cambia el precio
        long sinMovimientos = productoJefe("9706", "Semilla de girasol", null, com.pos.core.model.Unidad.PIEZA,
                1500, 0, 0, 0, false);
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c3-producto-conflicto-unidad", raiz -> {
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream()
                    .filter(pr -> pr.id() == sinMovimientos).findFirst().orElseThrow());
            boton((Parent) raiz, "Editar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            // "La otra ventana"
            long semillas = categoria("Semillas y granos");
            var abierto = com.pos.core.model.Inventario.DatosProducto.de(Contenedor.productos().buscar(sinMovimientos));
            Contenedor.productos().editar(sinMovimientos, abierto, new com.pos.core.model.Inventario.DatosProducto(
                    abierto.codigoBarras(), abierto.nombre(), semillas, null, com.pos.core.model.Unidad.KG,
                    9000, 0, 0, false));
            TextField precio = campoConAyuda(dialogo, "Por ejemplo 29.50");
            precio.setText("16.00");
            precio.fireEvent(new javafx.event.ActionEvent());
            assertEquals(2, capas.getChildren().size(), "No se guardó: hay que revisar");
            @SuppressWarnings("unchecked")
            javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible> cat =
                    (javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible>) dialogo.lookupAll(".combo-box").iterator().next();
            assertEquals(semillas, cat.getValue().id(), "La categoría nueva se muestra");
            assertTrue(((javafx.scene.control.ToggleButton) dialogo.lookupAll(".chip").stream()
                    .filter(n -> ((javafx.scene.control.ToggleButton) n).getText().startsWith("Kilo")).findFirst()
                    .orElseThrow()).isSelected(), "La unidad se puso al día");
            String aviso = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(aviso.contains("Revisa el precio de $16.00") && aviso.contains("se guardará por kilo"), aviso);
            assertEquals("16.00", precio.getText(), "Su captura se conserva para que la revise");
            assertTrue(precio.getStyleClass().contains("campo-a-revisar"), "Queda marcado");

            // Un SEGUNDO conflicto (otra ventana solo cambia el nombre) no borra el pendiente
            var otra = com.pos.core.model.Inventario.DatosProducto.de(Contenedor.productos().buscar(sinMovimientos));
            Contenedor.productos().editar(sinMovimientos, otra, new com.pos.core.model.Inventario.DatosProducto(
                    otra.codigoBarras(), "Semilla de girasol tostada", otra.categoriaId(), null, otra.unidad(),
                    otra.precioCentavos(), 0, 0, false));
            // Primer Guardar: el precio sigue en duda; se muestra en la unidad que se guardará y no se guarda
            precio.fireEvent(new javafx.event.ActionEvent());
            String confirmacion = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(confirmacion.contains("Confirma el precio de $16.00 por kilo"), confirmacion);
            assertEquals(2, capas.getChildren().size(), "Aún no guarda");
            // Segundo Guardar: el jefe confirmó; el servicio detecta el segundo conflicto (solo el nombre)
            precio.fireEvent(new javafx.event.ActionEvent());
            assertEquals(2, capas.getChildren().size(), "Segundo conflicto: hay que revisar");
            assertEquals("Semilla de girasol tostada", campoConAyuda(dialogo, "Por ejemplo: Leche").getText(),
                    "El nombre que el jefe no tocó se puso al día");
            assertFalse(precio.getStyleClass().contains("campo-a-revisar"), "El precio ya se confirmó");
            // Si ahora elige Pieza, el precio confirmado por kilo vuelve a quedar en duda
            elegirUnidad(dialogo, "Pieza");
            assertTrue(precio.getStyleClass().contains("campo-a-revisar"));
            precio.fireEvent(new javafx.event.ActionEvent());
            String porPieza = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(porPieza.contains("Confirma el precio de $16.00 por pieza"), porPieza);
            assertEquals(2, capas.getChildren().size(), "No se guarda sin confirmar");
            assertEquals(com.pos.core.model.Unidad.KG, Contenedor.productos().buscar(sinMovimientos).unidad(),
                    "El catálogo sigue intacto");
            // De vuelta a Kilo: ya no hay nada en duda y se guarda
            elegirUnidad(dialogo, "Kilo");
            assertFalse(precio.getStyleClass().contains("campo-a-revisar"));
            precio.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "Guardado");
            var guardado = Contenedor.productos().buscar(sinMovimientos);
            assertEquals(1600, guardado.precioCentavos());
            assertEquals(com.pos.core.model.Unidad.KG, guardado.unidad());
            assertEquals("Semilla de girasol tostada", guardado.nombre(), "El cambio de la otra ventana se conservó");
        });

        // 3d) El jefe cambia a kilo mientras otra ventana sube el precio por pieza: ese precio queda en duda
        long avena = productoJefe("9707", "Avena", null, com.pos.core.model.Unidad.PIEZA, 1500, 0, 0, 0, false);
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c4-producto-conflicto-jefe-unidad", raiz -> {
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream().filter(pr -> pr.id() == avena).findFirst().orElseThrow());
            boton((Parent) raiz, "Editar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            TextField precio = campoConAyuda(dialogo, "Por ejemplo 29.50");
            elegirUnidad(dialogo, "Kilo");
            // Cambió la unidad sin reescribir el precio: el aviso y la marca aparecen en el acto
            assertTrue(precio.getStyleClass().contains("campo-a-revisar"), "El precio estaba pensado por pieza");
            String alCambiar = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(alCambiar.contains("por kilo"), alCambiar);
            var abierto = com.pos.core.model.Inventario.DatosProducto.de(Contenedor.productos().buscar(avena));
            Contenedor.productos().editar(avena, abierto, new com.pos.core.model.Inventario.DatosProducto(
                    abierto.codigoBarras(), abierto.nombre(), null, null, com.pos.core.model.Unidad.PIEZA, 1700, 0, 0, false));
            precio.fireEvent(new javafx.event.ActionEvent());
            String confirmacion = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(confirmacion.contains("Confirma el precio de $15.00 por kilo"), confirmacion);
            assertEquals(2, capas.getChildren().size(), "No se guarda sin confirmar");
            // Confirma $15.00 por kilo… pero la otra ventana ya cambió el precio (a $17 por pieza): el precio
            // es del jefe (lo confirmó por kilo), así que se conserva y se le pide revisarlo
            precio.fireEvent(new javafx.event.ActionEvent());
            assertEquals("15.00", precio.getText(), "Se conserva el precio que confirmó");
            String otraVez = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(otraVez.contains("Revisa el precio"), otraVez);
            assertEquals(2, capas.getChildren().size(), "No se guarda: hay que revisar");
            // Si vuelve a Pieza, sus $15.00 (confirmados por kilo) quedan en duda otra vez
            elegirUnidad(dialogo, "Pieza");
            assertTrue(precio.getStyleClass().contains("campo-a-revisar"));
            assertEquals(1700, Contenedor.productos().buscar(avena).precioCentavos(), "El catálogo sigue intacto");
            assertEquals(com.pos.core.model.Unidad.PIEZA, Contenedor.productos().buscar(avena).unidad());
        });

        // 3e) Conflicto en el nombre (ambas ventanas) y precio en duda: alternar la unidad no borra lo del nombre
        long cacahuate = productoJefe("9708", "Cacahuate salado", null, com.pos.core.model.Unidad.PIEZA, 1500, 0, 0, 0, false);
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c5-conflicto-nombre-y-unidad", raiz -> {
            Parent dialogo = editarEnPantalla(raiz, cacahuate);
            campoConAyuda(dialogo, "Por ejemplo: Leche").setText("Cacahuate con sal");
            TextField precio = campoConAyuda(dialogo, "Por ejemplo 29.50");
            precio.setText("16.00");
            var abierto = com.pos.core.model.Inventario.DatosProducto.de(Contenedor.productos().buscar(cacahuate));
            Contenedor.productos().editar(cacahuate, abierto, new com.pos.core.model.Inventario.DatosProducto(
                    abierto.codigoBarras(), "Cacahuate japonés salado", null, null, com.pos.core.model.Unidad.KG,
                    9000, 0, 0, false));
            precio.fireEvent(new javafx.event.ActionEvent());
            javafx.scene.control.Label mensaje = (javafx.scene.control.Label) dialogo.lookup(".mensaje-error");
            assertTrue(mensaje.getText().contains("Revisa el nombre"), mensaje.getText());
            assertTrue(mensaje.getText().contains("el precio de $16.00"), mensaje.getText());
            assertTrue(mensaje.getText().endsWith("Pulsa Guardar para ver la confirmación por kilo."),
                    "Una sola instrucción, al final: " + mensaje.getText());
            elegirUnidad(dialogo, "Pieza");
            assertTrue(mensaje.getText().contains("Revisa el nombre y el precio"),
                    "Lo que cambió en ambas ventanas se conserva: " + mensaje.getText());
            assertFalse(mensaje.getText().contains("precio de $16.00"), "Ya no hay duda de unidad: está pensado por pieza");
            assertFalse(precio.getStyleClass().contains("campo-a-revisar"));
            elegirUnidad(dialogo, "Kilo");
            assertTrue(mensaje.getText().contains("Revisa el nombre") && mensaje.getText().contains("precio de $16.00"),
                    mensaje.getText());
        });

        // 3f) El jefe confirma $15 por kilo y otra ventana guarda $90 por kilo: se conservan sus $15 y se avisa
        long pepita = productoJefe("9709", "Pepita", null, com.pos.core.model.Unidad.PIEZA, 1500, 0, 0, 0, false);
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "9c6-conflicto-misma-cifra", raiz -> {
            Parent dialogo = editarEnPantalla(raiz, pepita);
            TextField precio = campoConAyuda(dialogo, "Por ejemplo 29.50");
            elegirUnidad(dialogo, "Kilo");
            precio.fireEvent(new javafx.event.ActionEvent()); // muestra la confirmación por kilo
            var abierto = com.pos.core.model.Inventario.DatosProducto.de(Contenedor.productos().buscar(pepita));
            Contenedor.productos().editar(pepita, abierto, new com.pos.core.model.Inventario.DatosProducto(
                    abierto.codigoBarras(), abierto.nombre(), null, null, com.pos.core.model.Unidad.KG, 9000, 0, 0, false));
            precio.fireEvent(new javafx.event.ActionEvent()); // confirma $15 por kilo → conflicto
            assertEquals("15.00", precio.getText(), "Se conservó el precio que confirmó");
            String aviso = ((javafx.scene.control.Label) dialogo.lookup(".mensaje-error")).getText();
            assertTrue(aviso.contains("Revisa el precio"), aviso);
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            assertEquals(2, capas.getChildren().size());
        });

        // 4) Pestañas (Verano): ajuste por merma con la cifra en que quedará
        Apariencia pestanas = Apariencia.PREDETERMINADA.conEstacion(Estacion.VERANO)
                .conNavegacion(com.pos.core.tema.Opciones.Navegacion.PESTANAS);
        Sesion.iniciar(jefe, pestanas);
        capturar(Vista.PANEL_ADMINISTRADOR, pestanas, "9d-jefe-pestanas-ajuste", raiz -> {
            assertNotNull(raiz.lookup(".nav-pestanas"));
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream()
                    .filter(pr -> pr.nombre().startsWith("Papas")).findFirst().orElseThrow());
            boton((Parent) raiz, "Ajustar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            TextField valor = campoConAyuda((Parent) capas.getChildren().get(1), "Piezas");
            valor.setText("2");
        });
        long antes = Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos("Papas", null, false, false))
                .get(0).existencia();
        capturar(Vista.PANEL_ADMINISTRADOR, pestanas, "9e-jefe-ajuste-guardado", raiz -> {
            navegar(raiz, "Productos");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream()
                    .filter(pr -> pr.nombre().startsWith("Papas")).findFirst().orElseThrow());
            boton((Parent) raiz, "Ajustar").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            TextField valor = campoConAyuda((Parent) capas.getChildren().get(1), "Piezas");
            valor.setText("2");
            valor.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "Ajuste guardado");
        });
        long despues = Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos("Papas", null, false, false))
                .get(0).existencia();
        assertEquals(antes - 2_000, despues, "Merma de 2 piezas");

        // 5) Tarjetas (Invierno oscuro) y las categorías, que se abren desde Productos
        Apariencia tarjetas = Apariencia.PREDETERMINADA.conModo(ModoColor.OSCURO)
                .conNavegacion(com.pos.core.tema.Opciones.Navegacion.TARJETAS);
        Sesion.iniciar(jefe, tarjetas);
        capturar(Vista.PANEL_ADMINISTRADOR, tarjetas, "9f-jefe-tarjetas", raiz -> {
            assertTrue(raiz.lookupAll(".nav-item").isEmpty(), "Sin menú: tarjetas");
            assertEquals(8, raiz.lookupAll(".tarjeta-seccion").size());
        });
        capturar(Vista.PANEL_ADMINISTRADOR, tarjetas, "9g-jefe-categorias", raiz -> {
            raiz.lookupAll(".tarjeta-seccion").stream().map(n -> (Button) n)
                    .filter(b -> "Productos".equals(b.getAccessibleText())).findFirst().orElseThrow().fire();
            refrescar(raiz); // la sección nueva va en un desplazable: sus nodos existen al aplicar las pieles
            assertNotNull(boton((Parent) raiz, "← Inicio"), "Botón para volver a Inicio");
            boton(raiz, "Editar categorías…").fire();
            refrescar(raiz);
            sinRecortes(deArriba(raiz));
        });

        // 6) Peor espacio: 1000 × 640, letra 20, táctil, menú lateral
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        Sesion.iniciar(jefe, grande);
        capturar(Vista.PANEL_ADMINISTRADOR, grande, "9h-jefe-productos-1000x640", raiz -> navegar(raiz, "Productos"),
                1000, 640);
    }

    /** G3a: en Usuarios, el jefe elige con casillas qué puede hacer cada cajero. */
    @Test
    void elJefeEligeLosPermisosDeUnCajero() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        java.util.Set<com.pos.core.model.Permiso> antes =
                Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of());
        Contenedor.usuarios().cambiarPermisos(ana.id(), antes, com.pos.core.model.Permiso.porOmision());
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.Function<Parent, Parent> abrirPermisosDeAna = raiz -> {
            navegar(raiz, "Usuarios");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<Usuario> tabla = (javafx.scene.control.TableView<Usuario>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream().filter(u -> u.id() == ana.id()).findFirst().orElseThrow());
            tecla(raiz, KeyCode.P, true); // la que dibuja su botón
            raiz.applyCss();
            raiz.layout();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            return (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
        };
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "17a-permisos-cajero", raiz -> {
                Parent dialogo = abrirPermisosDeAna.apply(raiz);
                java.util.List<javafx.scene.control.CheckBox> casillas = dialogo.lookupAll(".check-box").stream()
                        .map(n -> (javafx.scene.control.CheckBox) n).toList();
                String marcadas = casillas.stream().map(c -> c.isSelected() ? "1" : "0")
                        .collect(java.util.stream.Collectors.joining());
                // Sin «Ver productos e inventario», lo que depende de verlos queda en gris con su marca y un aviso dice
                // que no se guardará; volver a marcarla deshace el gesto
                casillas.get(0).setSelected(false);
                boolean avisa = dialogo.lookupAll(".label").stream().anyMatch(n -> n.isVisible()
                        && ((Label) n).getText().contains("los permisos en gris no se guardan"));
                String sinVer = casillas.get(1).isSelected() + " " + casillas.get(1).isDisabled() + " "
                        + casillas.get(2).isDisabled() + " " + avisa;
                casillas.get(0).setSelected(true);
                String deshecho = casillas.get(1).isSelected() + " " + casillas.get(1).isDisabled();
                casillas.get(7).setSelected(true); // ajustar existencias
                sinRecortes(dialogo);
                visto.set(marcadas + "|" + sinVer + "|" + deshecho);
            });
            assertEquals("111111000|true true false true|true false", visto.get(),
                    "Por omisión: ver, entradas, proveedores, dinero, fiado y artículo común");
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "17b-usuarios-permisos-guardados", raiz -> {
                Parent dialogo = abrirPermisosDeAna.apply(raiz);
                ((javafx.scene.control.CheckBox) dialogo.lookupAll(".check-box").stream().toList().get(7)).setSelected(true);
                dialogo.lookup(".check-box").fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ENTER,
                        false, false, false, false)); // Enter guarda
                @SuppressWarnings("unchecked")
                javafx.scene.control.TableView<Usuario> tabla = (javafx.scene.control.TableView<Usuario>) raiz.lookup(".table-view");
                Usuario fila = tabla.getItems().stream().filter(u -> u.id() == ana.id()).findFirst().orElseThrow();
                String columna = String.valueOf(tabla.getColumns().get(2).getCellData(fila));
                String jefeColumna = String.valueOf(tabla.getColumns().get(2).getCellData(
                        tabla.getItems().stream().filter(u -> u.id() == jefe.id()).findFirst().orElseThrow()));
                String aviso = raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("Permisos de «")).findFirst().orElse("sin aviso");
                visto.set(columna + "|" + jefeColumna + "|" + aviso);
            });
            assertEquals("7 de 9|Todos|Permisos de «Ana López»: Ver productos e inventario, Registrar entradas, "
                    + "Proveedores, Entradas y salidas de dinero, Fiar y recibir abonos, Artículo común y "
                    + "mayoreo, Ajustar existencias.", visto.get());
        } finally {
            Contenedor.usuarios().cambiarPermisos(ana.id(),
                    Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()),
                    com.pos.core.model.Permiso.porOmision());
            Sesion.cerrar();
        }
    }

    /** G3b: el cajero entra a «Productos» (F3) con solo lo que el jefe le permite, sin costos. */
    @Test
    void elCajeroCuidaLosProductosConSusPermisos() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras,"
                + " nombre, unidad, precio_centavos, costo_centavos) VALUES ('7610', 'Galletas María 170 g', 'PIEZA',"
                + " 1850, 1200)"));
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        Contenedor.usuarios().cambiarPermisos(ana.id(),
                Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()),
                com.pos.core.model.Permiso.porOmision());
        Sesion.cerrar();
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.Function<Parent, String> columnas = zona -> zona.lookupAll(".table-view").stream()
                .map(t -> ((javafx.scene.control.TableView<?>) t).getColumns().stream()
                        .map(javafx.scene.control.TableColumn::getText).toList().toString())
                .collect(java.util.stream.Collectors.joining(" "));
        try {
            // En Caja, los módulos ofrecen «F3 Productos»
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "18a-cajero-caja-con-productos", raiz ->
                    visto.set(boton(raiz, "F3 Productos").isVisible() + "|" + boton(raiz, "Configuración").isVisible()));
            assertEquals("true|false", visto.get());
            // Su panel: solo Productos y Proveedores; sin costos ni acciones del jefe
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18b-cajero-productos", raiz -> {
                String menu = raiz.lookupAll(".nav-item").stream()
                        .map(n -> ((javafx.scene.control.ToggleButton) n).getText()).toList().toString();
                boolean nuevoVisible = raiz.lookupAll(".button").stream().map(n -> (Button) n)
                        .anyMatch(b -> b.getText().startsWith("Nuevo producto") && b.isVisible());
                visto.set(menu + "|" + columnas.apply(raiz) + "|" + nuevoVisible + "|"
                        + ((Label) raiz.lookup("#seccion")).getText() + "|" + boton(raiz, "F1 Ventas").getText());
            });
            assertEquals("[Productos, Proveedores]|[Código, Producto, Categoría, Precio, Existencia, Mínimo]"
                    + "|false|Productos|Ventas", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18c-cajero-entrada", raiz -> {
                navegar(raiz, "Productos");
                String botones = raiz.lookupAll(".button").stream().map(n -> (Button) n)
                        .filter(b -> b.isVisible() && b.getParent().isVisible()).map(Button::getText)
                        .filter(t -> t.startsWith("Registrar") || t.startsWith("Ajustar") || t.contains("Excel"))
                        .toList().toString();
                String cols = columnas.apply(raiz);
                @SuppressWarnings("unchecked")
                javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                        (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
                tabla.getSelectionModel().select(0);
                boton(raiz, "Registrar entrada").fire();
                raiz.applyCss();
                raiz.layout();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                String ayuda = dialogo.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && (t.contains("costo") || t.contains("Costo"))).toList().toString();
                sinRecortes(dialogo);
                visto.set(botones + "|" + cols + "|" + ayuda);
            });
            String[] partes = visto.get().split("\\|");
            assertEquals("[Registrar entrada]", partes[0], "Sin ajustar, importar ni exportar");
            assertTrue(!partes[1].contains("Costo"), partes[1]);
            assertTrue(partes[2].contains("El de la factura. Queda en la entrada; el costo del producto lo actualiza "
                    + "el jefe.") && !partes[2].contains("último costo"), partes[2]);
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18d-cajero-proveedores", raiz -> {
                navegar(raiz, "Proveedores");
                visto.set(raiz.lookupAll(".button").stream().map(n -> (Button) n)
                        .filter(b -> b.isVisible() && b.getParent().isVisible()).map(Button::getText)
                        .filter(t -> t.startsWith("Nuevo") || t.startsWith("Editar") || t.startsWith("Desactivar"))
                        .toList() + "|" + raiz.lookupAll(".check-box").stream().anyMatch(javafx.scene.Node::isVisible));
            });
            assertEquals("[Nuevo proveedor]|false", visto.get(), "Agrega; editar y desactivar son del jefe");
            // Solo con «Proveedores»: el botón de Caja y el panel se llaman «Proveedores»
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            Contenedor.usuarios().cambiarPermisos(ana.id(), com.pos.core.model.Permiso.porOmision(),
                    java.util.Set.of(com.pos.core.model.Permiso.PROVEEDORES));
            Sesion.cerrar();
            Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "18d2-cajero-solo-proveedores", raiz ->
                    visto.set(raiz.lookup("#botonProveedores").isVisible() + "|" + boton(raiz, "F3 Productos").isVisible()));
            assertEquals("true|false", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18d3-panel-solo-proveedores", raiz ->
                    visto.set(((Label) raiz.lookup("#seccion")).getText() + "|" + boton(raiz, "F1 Ventas").getText()));
            assertEquals("Proveedores|Ventas", visto.get());
            // Sin ningún permiso de productos: ni botón ni F3
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            Contenedor.usuarios().cambiarPermisos(ana.id(), java.util.Set.of(com.pos.core.model.Permiso.PROVEEDORES), java.util.Set.of());
            Sesion.cerrar();
            Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "18e-cajero-sin-permisos", raiz -> {
                boolean hayBoton = raiz.lookupAll(".button").stream().map(n -> (Button) n)
                        .anyMatch(b -> b.getText().startsWith("F3 Productos") && b.isVisible());
                raiz.lookup("#campoCodigo").fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.F3,
                        false, false, false, false));
                visto.set(hayBoton + "|" + ((Label) raiz.lookup("#mensaje")).getText());
            });
            assertEquals("false|El jefe no te ha dado permiso para ver Productos.", visto.get());
            // El jefe, al actualizar con cajeros registrados: aviso en Inicio para revisar los permisos
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            bdConfigurada.usar(c -> c.createStatement().executeUpdate("UPDATE tienda SET revisar_permisos = 1"));
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18f-inicio-revisar-permisos", raiz -> {
                Label titulo = raiz.lookupAll(".label").stream().map(n -> (Label) n)
                        .filter(l -> "Tus cajeros pueden cuidar los productos cuando no estás".equals(l.getText()))
                        .findFirst().orElseThrow();
                sinRecortes(titulo.getParent());
                visto.set(String.valueOf(titulo.isVisible() && titulo.getParent().isVisible()));
            });
            assertEquals("true", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "18g-inicio-permisos-revisados", raiz -> {
                boton(raiz, "Revisar permisos").fire();
                raiz.applyCss();
                raiz.layout();
                visto.set(raiz.lookupAll(".titulo").stream().map(n -> ((Label) n).getText()).toList().toString());
            });
            assertEquals("[Usuarios]", visto.get(), "Lleva a Usuarios");
            assertEquals(false, Contenedor.tienda().hayQueRevisarPermisos(), "Y no vuelve a salir");
        } finally {
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            Contenedor.usuarios().cambiarPermisos(ana.id(),
                    Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()),
                    com.pos.core.model.Permiso.porOmision());
            Sesion.cerrar();
        }
    }

    /** G3c: el cajero da de alta un producto (queda por aprobar) y edita lo suyo; el jefe lo revisa y lo aprueba. */
    @Test
    void elCajeroDaDeAltaYElJefeAprueba() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        long cerveza = productoJefe("9790", "Cerveza oscura 355 ml", null, com.pos.core.model.Unidad.PIEZA, 2600, 1700,
                0, 0, true);
        var permisosAna = java.util.EnumSet.of(com.pos.core.model.Permiso.VER_INVENTARIO,
                com.pos.core.model.Permiso.REGISTRAR_ENTRADAS, com.pos.core.model.Permiso.PROVEEDORES,
                com.pos.core.model.Permiso.ALTA_PRODUCTOS);
        Contenedor.usuarios().cambiarPermisos(ana.id(),
                Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()), permisosAna);
        Sesion.cerrar();
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.BiPredicate<Parent, String> seVe = (zona, texto) -> zona.lookupAll(".label").stream()
                .map(n -> (Label) n).anyMatch(l -> l.getText() != null && l.getText().contains(texto) && l.isVisible());
        // Llena el alta de Ana: código, nombre, precio y lo que llegó (sin costo: no lo ve)
        java.util.function.Function<Parent, Parent> altaDeAna = raiz -> {
            boton(raiz, "Nuevo producto").fire();
            raiz.applyCss();
            raiz.layout();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
            campoConAyuda(dialogo, "Escanéalo").setText("7620");
            campoConAyuda(dialogo, "Por ejemplo: Leche").setText("Papas fritas 45 g");
            campoConAyuda(dialogo, "Por ejemplo 29.50").setText("17");
            Label llego = dialogo.lookupAll(".label").stream().map(n -> (Label) n)
                    .filter(l -> "Lo que llegó".equals(l.getText())).findFirst().orElseThrow();
            ((TextField) llego.getLabelFor()).setText("24");
            return dialogo;
        };
        // Una lista larga, como la de una tienda: el producto nuevo queda lejos de donde empieza
        bdConfigurada.usar(c -> {
            for (int i = 10; i < 50; i++) {
                c.createStatement().executeUpdate("INSERT INTO productos (codigo_barras, nombre, unidad, precio_centavos) "
                        + "VALUES ('66" + i + "', 'Abarrote de relleno " + i + "', 'PIEZA', 1000)");
            }
            return null;
        });
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19a-cajero-nuevo-producto", raiz -> {
                Parent dialogo = altaDeAna.apply(raiz);
                boolean sinCosto = dialogo.lookupAll(".text-field").stream().map(n -> (TextField) n)
                        .noneMatch(t -> t.getPromptText() != null && t.getPromptText().startsWith("A cuánto"));
                sinRecortes(dialogo);
                visto.set(sinCosto + "|" + seVe.test(dialogo, "El jefe revisará el precio, la unidad y si es bebida "
                        + "alcohólica antes de que Caja lo venda.") + "|"
                        + seVe.test(dialogo, "Queda pendiente: entra al inventario cuando el jefe apruebe el producto."));
            });
            assertEquals("true|true|true", visto.get(), "Sin costo, con el aviso y lo que llegó queda pendiente");
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19b-cajero-alta-por-aprobar", raiz -> {
                Parent dialogo = altaDeAna.apply(raiz);
                boton(dialogo, "Guardar").fire();
                // La lista baja hasta el producto nuevo en el siguiente turno: hasta entonces puede no verse
                Platform.runLater(() -> {
                    refrescar(raiz);
                    visto.set(seVe.test(raiz, "Se dio de alta «Papas fritas 45 g». Queda por aprobar: Caja lo venderá "
                            + "cuando el jefe lo revise.") + "|" + seVe.test(raiz, "Por aprobar"));
                });
            });
            assertEquals("true|true", visto.get());
            // Editar un producto aprobado: sin «Cambiar precios y costos», el precio y la unidad en gris; el alcohol
            // se puede marcar, no quitar
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19c-cajero-edita", raiz -> {
                Parent dialogo = editarEnPantalla(raiz, cerveza);
                javafx.scene.control.CheckBox alcohol = (javafx.scene.control.CheckBox) dialogo.lookup(".check-box");
                sinRecortes(dialogo);
                visto.set(campoConAyuda(dialogo, "Por ejemplo 29.50").isDisabled() + "|"
                        + campoConAyuda(dialogo, "Por ejemplo: Leche").isDisabled() + "|" + alcohol.isDisabled() + "|"
                        + seVe.test(dialogo, "Solo el jefe puede quitar esta marca.") + "|"
                        + seVe.test(dialogo, "Lo que está en gris lo cambia el jefe."));
            });
            assertEquals("true|false|true|true|true", visto.get());
            // El jefe: aviso en Inicio, la lista de lo que está por aprobar y la revisión
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19d-inicio-por-aprobar", raiz -> {
                Label titulo = raiz.lookupAll(".label").stream().map(n -> (Label) n)
                        .filter(l -> "1 producto por aprobar".equals(l.getText())).findFirst().orElseThrow();
                sinRecortes(titulo.getParent());
                visto.set(String.valueOf(titulo.isVisible() && titulo.getParent().isVisible()));
            });
            assertEquals("true", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19e-jefe-revisa-y-aprueba", raiz -> {
                boton(raiz, "Revisar productos").fire();
                raiz.applyCss();
                raiz.layout();
                @SuppressWarnings("unchecked")
                javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                        (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
                String lista = tabla.getItems().stream().map(com.pos.core.model.Producto::nombre).toList().toString();
                tabla.getSelectionModel().select(0);
                Button revisar = boton(raiz, "Revisar y aprobar");
                revisar.fire();
                raiz.applyCss();
                raiz.layout();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                Label llego = dialogo.lookupAll(".label").stream().map(n -> (Label) n)
                        .filter(l -> "Lo que llegó con el alta".equals(l.getText())).findFirst().orElseThrow();
                sinRecortes(dialogo);
                visto.set(lista + "|" + ((TextField) llego.getLabelFor()).getText() + "|"
                        + seVe.test(dialogo, "Lo dio de alta Ana López el ") + "|" + boton(dialogo, "Aprobar").getText());
            });
            assertEquals("[Papas fritas 45 g]|24|true|Aprobar", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "19f-jefe-aprobo", raiz -> {
                boton(raiz, "Revisar productos").fire();
                raiz.applyCss();
                raiz.layout();
                ((javafx.scene.control.TableView<?>) raiz.lookup(".table-view")).getSelectionModel().select(0);
                boton(raiz, "Revisar y aprobar").fire();
                raiz.applyCss();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                boton(dialogo, "Aprobar").fire();
                raiz.applyCss();
                raiz.layout();
                visto.set(String.valueOf(seVe.test(raiz, "Se aprobó «Papas fritas 45 g»: Caja ya lo puede vender.")));
            });
            assertEquals("true", visto.get());
            assertEquals(0, Contenedor.productos().porAprobar());
            assertEquals("Papas fritas 45 g", Contenedor.catalogo().porCodigo("7620").nombre(), "Caja ya lo vende");
        } finally {
            ocultarProductos("66__");
            Sesion.cerrar();
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            Contenedor.usuarios().cambiarPermisos(ana.id(),
                    Contenedor.usuarios().permisosDeCajeros().getOrDefault(ana.id(), java.util.Set.of()),
                    com.pos.core.model.Permiso.porOmision());
            Sesion.cerrar();
        }
    }

    /** Panel del jefe, sección D: usuarios, proveedores, clientes y configuración. */
    @Test
    void jefeUsuariosDirectorioYConfiguracion() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        // 1) Usuarios: Ctrl+N da de alta un cajero por teclado; desactivarse a uno mismo no se permite
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "10-jefe-usuarios", raiz -> {
            navegar(raiz, "Usuarios");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Usuario> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Usuario>) raiz.lookup(".table-view");
            tabla.getSelectionModel().select(tabla.getItems().stream().filter(u -> u.id() == jefe.id()).findFirst().orElseThrow());
            assertTrue(boton((Parent) raiz, "Desactivar").isDisabled(), "No se ofrece desactivarse a sí mismo");
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            raiz.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.N, false, true, false, false));
            assertEquals(2, capas.getChildren().size(), "Ctrl+N abre el alta de cajero");
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            campoConAyuda(dialogo, "Nombre como").setText("Pedro Sánchez");
            TextField pin = campoConAyuda(dialogo, "4 números");
            pin.setText("2580");
            pin.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size(), "Se guardó");
            assertTrue(Contenedor.usuarios().listarTodos().stream().anyMatch(u -> u.nombre().equals("Pedro Sánchez")));
            assertEquals("Pedro Sánchez", tabla.getSelectionModel().getSelectedItem().nombre(), "Queda elegido el recién creado");
        });
        // 2) Proveedores y clientes: alta desde el diálogo
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "10b-jefe-proveedores", raiz -> {
            navegar(raiz, "Proveedores");
            boton((Parent) raiz, "Nuevo proveedor").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            Parent dialogo = (Parent) capas.getChildren().get(1);
            campoConAyuda(dialogo, "Por ejemplo: Distribuidora").setText("Abarrotera del Puerto");
            TextField telefono = campoConAyuda(dialogo, "Opcional, por ejemplo 833");
            telefono.setText("833 210 4455");
            telefono.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size());
        });
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA.conModo(ModoColor.OSCURO), "10c-jefe-clientes", raiz -> {
            navegar(raiz, "Clientes");
            boton((Parent) raiz, "Nuevo cliente").fire();
            javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
            capas.applyCss();
            TextField nombre = campoConAyuda((Parent) capas.getChildren().get(1), "Por ejemplo: Doña Lupe");
            nombre.setText("Doña Lupe");
            nombre.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, capas.getChildren().size());
            assertEquals(1, Contenedor.clientes().listar(false).size());
        });
        // 3) Configuración: horario de alcohol y un día de ley seca
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "10d-jefe-configuracion", raiz -> {
            navegar(raiz, "Configuración");
            // Renombrar la tienda actualiza la barra superior en el acto
            String nombreAntes = Contenedor.tienda().nombre();
            TextField nombreTienda = campoConAyuda((Parent) raiz, "Nombre de la tienda");
            nombreTienda.setText("Abarrotes OKZO Centro");
            nombreTienda.fireEvent(new javafx.event.ActionEvent());
            assertEquals("Abarrotes OKZO Centro", ((javafx.scene.control.Label) raiz.lookup("#nombreTienda")).getText());
            Contenedor.tienda().cambiarNombre(nombreAntes);
            TextField desde = campoConAyuda((Parent) raiz, "Inicio");
            TextField hasta = campoConAyuda((Parent) raiz, "Fin");
            desde.setText("11");
            desde.fireEvent(new javafx.event.ActionEvent()); // Enter en el inicio solo avanza: no guarda a medias
            assertEquals(java.time.LocalTime.of(10, 0), Contenedor.tienda().horarioAlcohol().inicio(), "Enter no guardó");
            hasta.setText("21:30");
            Button guardarHorario = boton(raiz, "Guardar horario");
            guardarHorario.fire();
            assertEquals(java.time.LocalTime.of(21, 30), Contenedor.tienda().horarioAlcohol().fin());
            // Otro jefe adelanta el cierre; aquí solo se cambia la apertura: el cierre no tocado toma el nuevo valor
            Contenedor.tienda().guardarHorarioAlcohol(Contenedor.tienda().horarioAlcohol(),
                    java.time.LocalTime.of(11, 0), java.time.LocalTime.of(20, 0));
            desde.setText("12");
            guardarHorario.fire();
            assertEquals("20:00", hasta.getText(), "El cierre que no se tocó toma el del otro jefe");
            assertEquals("12", desde.getText(), "La apertura capturada se conserva");
            assertEquals(java.time.LocalTime.of(11, 0), Contenedor.tienda().horarioAlcohol().inicio(), "No se guardó aún");
            guardarHorario.fire();
            assertEquals(new com.pos.core.dao.ReglaAlcoholDAO.Horario(java.time.LocalTime.of(12, 0), java.time.LocalTime.of(20, 0)),
                    Contenedor.tienda().horarioAlcohol());
            javafx.scene.control.DatePicker fecha = (javafx.scene.control.DatePicker) raiz.lookup(".date-picker");
            // Una fecha imposible no se "corrige" a otra: se rechaza junto a la tarjeta
            fecha.getEditor().setText("30/02/2027");
            campoConAyuda((Parent) raiz, "Motivo").fireEvent(new javafx.event.ActionEvent());
            assertTrue(Contenedor.tienda().diasLeySeca().isEmpty(), "No se guardó el 28/02");
            assertTrue(raiz.lookupAll(".mensaje-error").stream().map(n -> ((javafx.scene.control.Label) n).getText())
                    .anyMatch(t -> t.contains("no existe")), "Aviso en la tarjeta");
            // Si el DatePicker ya la convirtió y vació el campo (pierde el foco), la captura vuelve y se avisa
            fecha.getEditor().setText("31/04/2027");
            fecha.getConverter().fromString("31/04/2027");
            fecha.getEditor().setText("");
            campoConAyuda((Parent) raiz, "Motivo").fireEvent(new javafx.event.ActionEvent());
            assertEquals("31/04/2027", fecha.getEditor().getText(), "La fecha imposible no se pierde");
            assertTrue(Contenedor.tienda().diasLeySeca().isEmpty());
            fecha.getEditor().setText(java.time.LocalDate.now(Contenedor.reloj()).plusDays(3)
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            TextField motivo = campoConAyuda((Parent) raiz, "Motivo");
            motivo.setText("Elecciones");
            motivo.fireEvent(new javafx.event.ActionEvent());
            assertEquals(1, Contenedor.tienda().diasLeySeca().size());
        });
        // 4) Peor espacio: 1000 × 640, letra 20, táctil
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        Sesion.iniciar(jefe, grande);
        capturar(Vista.PANEL_ADMINISTRADOR, grande, "10e-jefe-configuracion-1000x640",
                raiz -> navegar(raiz, "Configuración"), 1000, 640);
        // Se deja el horario como estaba para otras pruebas
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        Contenedor.tienda().guardarHorarioAlcohol(Contenedor.tienda().horarioAlcohol(), java.time.LocalTime.of(10, 0), java.time.LocalTime.of(22, 0));
    }

    @Test
    void jefeInicioReportesYCortes() throws Exception {
        // Ventas de Ana para que haya cifras (la base es compartida: se comprueba lo propio, no totales exactos)
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        productoJefe("9801", "Café molido 250 g", null, com.pos.core.model.Unidad.PIEZA, 6500, 4200, 0, 50_000, false);
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        com.pos.core.service.Ticket t = new com.pos.core.service.Ticket();
        Contenedor.ventas().agregar(t, Contenedor.catalogo().porCodigo("9801"), 3000);
        Contenedor.ventas().cobrar(t, List.of(new com.pos.core.model.Caja.Pago(com.pos.core.model.Caja.MetodoPago.EFECTIVO, 20_000, "")));
        com.pos.core.service.Ticket t2 = new com.pos.core.service.Ticket();
        Contenedor.ventas().agregar(t2, Contenedor.catalogo().porCodigo("9801"), 1000);
        Contenedor.ventas().cobrar(t2, List.of(new com.pos.core.model.Caja.Pago(com.pos.core.model.Caja.MetodoPago.TARJETA, 6500, "4321")));
        // Un corte con faltante de $5.00 para el historial (si otra prueba dejó ventas en pausa, no se puede cerrar)
        boolean conFaltante;
        try {
            var resumen = Contenedor.turnos().resumen();
            Contenedor.turnos().cerrar(resumen, resumen.esperadoCentavos() - 500);
            Contenedor.respaldos().trasCorte(); // como hace Caja al cerrar el turno
            conFaltante = true;
        } catch (com.pos.core.service.ValidacionException e) {
            conFaltante = false;
        }
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);

        // 1) Inicio: ventas de hoy y de la semana, además del stock
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "11-jefe-inicio", raiz -> {
            assertTrue(raiz.lookupAll(".indicador-valor").stream().map(n -> ((Label) n).getText())
                    .anyMatch(v -> !v.equals("$0.00") && !v.equals("—")), "Hay ventas de hoy");
            assertEquals(java.time.LocalDate.now(Contenedor.reloj()).getDayOfWeek().getValue(),
                    raiz.lookupAll(".barra-dia").size(), "Un renglón por día, de lunes a hoy");
        });
        // 2) Reportes de hoy: el café aparece en Más vendidos con lo que se vendió
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "11b-jefe-reportes-mas-vendidos", raiz -> {
            navegar(raiz, "Reportes");
            raiz.lookupAll(".toggle-button").stream().map(n -> (javafx.scene.control.ToggleButton) n)
                    .filter(x -> "Más vendidos".equals(x.getText())).findFirst().orElseThrow().fire();
            raiz.applyCss();
            raiz.layout();
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Reportes.ProductoVendido> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Reportes.ProductoVendido>)
                            raiz.lookupAll(".table-view").stream().filter(Node::isVisible)
                                    .filter(n -> "Más vendidos".equals(((javafx.scene.control.TableView<?>) n).getAccessibleText()))
                                    .findFirst().orElseThrow();
            var cafe = tabla.getItems().stream().filter(p -> p.nombre().equals("Café molido 250 g")).findFirst().orElseThrow();
            assertTrue(cafe.cantidad() >= 4000);
            assertEquals(cafe.cantidad() / 1000 * 2300, cafe.gananciaCentavos(), "Precio $65 − costo $42 por pieza");
        });
        // 3) Rango: una fecha imposible se avisa junto a las fechas; un rango válido dice qué días se ven
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "11c-jefe-reportes-rango", raiz -> {
            navegar(raiz, "Reportes");
            raiz.lookupAll(".toggle-button").stream().map(n -> (javafx.scene.control.ToggleButton) n)
                    .filter(b -> "Rango".equals(b.getText())).findFirst().orElseThrow().fire();
            var fechas = raiz.lookupAll(".date-picker").stream().map(n -> (javafx.scene.control.DatePicker) n).toList();
            fechas.get(0).getEditor().setText("31/02/2026");
            boton((Parent) raiz, "Ver").fire();
            assertTrue(raiz.lookupAll(".mensaje-error").stream().map(n -> ((Label) n).getText())
                    .anyMatch(x -> x.contains("no existe")), "Aviso junto a las fechas");
            java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
            fechas.get(0).getEditor().setText(java.time.LocalDate.now(Contenedor.reloj()).minusDays(6).format(f));
            fechas.get(1).getEditor().setText(java.time.LocalDate.now(Contenedor.reloj()).format(f));
            // Enter en el último día aplica el rango (sin pulsar «Ver»)
            fechas.get(1).getEditor().fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.ENTER, false, false, false, false));
            assertTrue(raiz.lookupAll(".texto-suave").stream().map(n -> ((Label) n).getText())
                    .anyMatch(x -> x.contains("(7 días)")), "Dice qué días se ven");
        });
        // 4) Cortes: historial con la diferencia en palabras y el desglose del elegido
        boolean faltante = conFaltante;
        capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "11d-jefe-cortes", raiz -> {
            navegar(raiz, "Cortes de caja");
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<com.pos.core.model.Reportes.CorteHistorial> tabla =
                    (javafx.scene.control.TableView<com.pos.core.model.Reportes.CorteHistorial>) raiz.lookup(".table-view");
            assertFalse(tabla.getItems().isEmpty());
            if (faltante) {
                assertTrue(tabla.getItems().stream().anyMatch(c -> Long.valueOf(-500).equals(c.turno().diferenciaCentavos())));
            }
            assertTrue(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                    .anyMatch(x -> x.startsWith("= Efectivo esperado")), "Desglose del corte elegido");
        });
        // 5) Peor espacio: 1000 × 640, letra 20, táctil
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        Sesion.iniciar(jefe, grande);
        capturar(Vista.PANEL_ADMINISTRADOR, grande, "11e-jefe-reportes-1000x640", raiz -> navegar(raiz, "Reportes"), 1000, 640);
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
    }

    /** Elector de archivos de prueba: guarda y abre en una carpeta temporal, sin el diálogo del sistema. */
    private static final class ElectorDePrueba implements com.pos.modulos.comun.Archivos.Elector {
        java.nio.file.Path guardarEn;
        java.nio.file.Path abrir;

        @Override
        public java.nio.file.Path guardar(javafx.stage.Window v, String titulo, String sugerido) {
            return guardarEn.resolve(sugerido);
        }

        @Override
        public java.nio.file.Path abrir(javafx.stage.Window v, String titulo) {
            return abrir;
        }
    }

    private static java.nio.file.Path inventarioExcel(java.nio.file.Path carpeta, String nombre, Object[]... renglones)
            throws java.io.IOException {
        java.nio.file.Path p = carpeta.resolve(nombre);
        try (com.pos.core.util.LibroExcel libro = new com.pos.core.util.LibroExcel()) {
            libro.hoja("Inventario", com.pos.core.service.ImportacionService.COLUMNAS.toArray(String[]::new));
            for (Object[] r : renglones) {
                libro.fila(r);
            }
            libro.guardar(p);
        }
        return p;
    }

    /** Respaldo tras el corte que falla: el aviso se queda a la vista con «Reintentar respaldo» hasta que sale bien. */
    @Test
    void respaldoTrasCorteFallidoYReintento() throws Exception {
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        java.nio.file.Path respaldos = Contenedor.respaldos().carpeta();
        java.nio.file.Path aparte = respaldos.resolveSibling("respaldos-aparte");
        if (java.nio.file.Files.exists(respaldos)) {
            java.nio.file.Files.move(respaldos, aparte);
        }
        java.nio.file.Files.writeString(respaldos, "un archivo donde va la carpeta: el respaldo falla");
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        try {
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "7d-caja-respaldo-fallido", raiz -> {
                corteYApertura(raiz);
                Label fallo = (Label) raiz.lookup("#respaldoFallido");
                assertTrue(raiz.lookup("#avisoRespaldo").isVisible());
                assertTrue(fallo.getText().startsWith("El respaldo del último corte quedó pendiente."), fallo.getText());
                assertTrue(fallo.getStyleClass().contains("mensaje-error"));
                assertTrue(raiz.lookup("#reintentarRespaldo").isVisible());
                // Con teclado: desde el escaneo, Tab llega a «Reintentar respaldo»
                TextField escaneo = (TextField) raiz.lookup("#campoCodigo");
                escaneo.requestFocus();
                escaneo.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                        javafx.scene.input.KeyCode.TAB, false, false, false, false));
                assertEquals(raiz.lookup("#reintentarRespaldo"), raiz.getScene().getFocusOwner(), "Tab llega al botón");
            });
            // Otra Caja (el siguiente cajero, o tras reiniciar) ve el mismo aviso: sale del servicio, no de la pantalla.
            // Peor espacio: 1000 × 640, letra muy grande y táctil
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
            Sesion.iniciar(ana, grande);
            capturar(Vista.PANEL_TRABAJADOR, grande, "7f-caja-respaldo-fallido-1000x640", raiz -> {
                assertTrue(raiz.lookup("#avisoRespaldo").isVisible(), "La Caja nueva también avisa");
                assertTrue(raiz.lookup("#reintentarRespaldo").isVisible());
            }, 1000, 640);
            Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "7e-caja-respaldo-reintentado", raiz -> {
                corteYApertura(raiz);
                assertTrue(raiz.lookup("#avisoRespaldo").isVisible());
                // Se arregla la carpeta y el reintento guarda el respaldo: el aviso se va
                try {
                    java.nio.file.Files.delete(respaldos);
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                // Espacio sobre el botón con foco lo activa
                Button reintentar = (Button) raiz.lookup("#reintentarRespaldo");
                reintentar.requestFocus();
                for (var tipo : new javafx.event.EventType[] {javafx.scene.input.KeyEvent.KEY_PRESSED,
                        javafx.scene.input.KeyEvent.KEY_RELEASED}) {
                    @SuppressWarnings("unchecked")
                    var t = (javafx.event.EventType<javafx.scene.input.KeyEvent>) tipo;
                    reintentar.fireEvent(new javafx.scene.input.KeyEvent(t, " ", " ", javafx.scene.input.KeyCode.SPACE,
                            false, false, false, false));
                }
                raiz.applyCss();
                assertFalse(raiz.lookup("#avisoRespaldo").isVisible());
                assertEquals("Respaldo guardado.", ((Label) raiz.lookup("#aviso")).getText());
                try {
                    // Para que la siguiente vuelta (si la hay) vuelva a fallar como la primera
                    java.nio.file.Files.move(respaldos, respaldos.resolveSibling("respaldos-reintento"));
                    java.nio.file.Files.writeString(respaldos, "otra vez un archivo");
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        } finally {
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
            if (java.nio.file.Files.isRegularFile(respaldos)) {
                java.nio.file.Files.delete(respaldos);
            }
            if (java.nio.file.Files.exists(aparte) && !java.nio.file.Files.exists(respaldos)) {
                java.nio.file.Files.move(aparte, respaldos);
            }
            Contenedor.respaldos().trasCorte(); // el último corte queda respaldado: otras capturas no ven la franja
        }
    }

    /** Corte de caja completo desde la pantalla (contar, revisar, confirmar) y apertura del siguiente turno. */
    private static void corteYApertura(Parent raiz) {
        boton(raiz, "Corte").fire();
        javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
        capas.applyCss();
        Parent corte = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
        campoConAyuda(corte, "Efectivo contado").setText("500");
        boton(corte, "Revisar y cerrar turno").fire();
        capas.applyCss();
        boton((Parent) capas.getChildren().get(capas.getChildren().size() - 1), "Cerrar turno").fire();
        capas.applyCss();
        Parent apertura = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
        campoConAyuda(apertura, "Fondo inicial").setText("500");
        boton(apertura, "Abrir caja").fire();
        raiz.applyCss();
    }

    /** El jefe respalda desde Configuración: muestra el último respaldo y dónde quedó. */
    @Test
    void jefeRespaldaDesdeConfiguracion() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "10f-jefe-respaldos", raiz -> {
                navegar(raiz, "Configuración");
                Button respaldar = boton(raiz, "Respaldar ahora");
                respaldar.fire();
                raiz.applyCss();
                assertTrue(raiz.lookupAll(".mensaje-aviso").stream().map(n -> ((Label) n).getText())
                        .anyMatch(t -> t.startsWith("Respaldo guardado en la carpeta de respaldos de OKZO")), "Dice dónde quedó");
                assertTrue(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .anyMatch(t -> t != null && t.startsWith("Último respaldo correcto:")));
                // La tarjeta de respaldos queda a la vista para la captura
                respaldar.requestFocus();
                Node tarjeta = respaldar;
                while (tarjeta != null && !tarjeta.getStyleClass().contains("tarjeta")) {
                    tarjeta = tarjeta.getParent();
                }
                for (Node n = tarjeta; n != null; n = n.getParent()) {
                    if (n instanceof javafx.scene.control.ScrollPane sp) {
                        sp.setVvalue(sp.getVmax());
                    }
                }
            });
        } finally {
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
        }
    }

    /** Turno que {@link #jefeRestauraUnRespaldo} cerró para poder restaurar (se reabre al terminar). */
    private static Long turnoQueSeCerro;

    @Test
    void jefeRestauraUnRespaldo() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        com.pos.modulos.login.RestaurarRespaldoController.usarEntrada(
                com.pos.modulos.login.RestaurarRespaldoController.Entrada.CONFIGURACION);
        try {
            Contenedor.respaldos().respaldarAhora(null, false);
            // 1) Elegir: la lista muestra los respaldos de OKZO
            capturar(Vista.RESTAURAR_RESPALDO, Apariencia.PREDETERMINADA, "10g-restaurar-eleccion", raiz -> {
                @SuppressWarnings("unchecked")
                var lista = (javafx.scene.control.ListView<Object>) raiz.lookup("#lista");
                assertFalse(lista.getItems().isEmpty(), "Lista los respaldos de la carpeta de OKZO");
            });
            // 2) Revisar: resumen, advertencia y contraseña del jefe; una contraseña incorrecta no restaura
            capturar(Vista.RESTAURAR_RESPALDO, Apariencia.PREDETERMINADA, "10h-restaurar-confirmacion-1000x640", raiz -> {
                ((Button) raiz.lookup("#usarElegido")).fire();
                assertTrue(raiz.lookup("#pasoConfirmacion").isVisible());
                assertEquals("Tienda: «OKZO»", ((Label) raiz.lookup("#resumenTienda")).getText());
                assertFalse(raiz.lookup("#nombreJefe").isVisible(), "Desde Configuración confirma el jefe en sesión");
                ((TextField) raiz.lookup("#contrasena")).setText("equivocada");
                ((Button) raiz.lookup("#restaurar")).fire();
                Label mensaje = (Label) raiz.lookup("#mensajeConfirmacion");
                assertTrue(mensaje.isVisible());
                assertEquals("Contraseña incorrecta.", mensaje.getText());
            }, 1000, 640);
            // 3) Listo: la copia queda pendiente y se pide cerrar OKZO (restaurar exige que no haya turno abierto: si
            // otra captura dejó uno, se cierra aquí y se vuelve a abrir al final)
            turnoQueSeCerro = bdConfigurada.usar(c -> {
                try (var rs = c.createStatement().executeQuery("SELECT id FROM turnos WHERE cerrado_en IS NULL")) {
                    return rs.next() ? rs.getLong(1) : null;
                }
            });
            if (turnoQueSeCerro != null) {
                bdConfigurada.usar(c -> c.createStatement().executeUpdate("UPDATE turnos SET cerrado_en = "
                        + "datetime('now'), cerrado_por = " + jefe.id() + " WHERE id = " + turnoQueSeCerro));
            }
            capturar(Vista.RESTAURAR_RESPALDO, Apariencia.PREDETERMINADA, "10i-restaurar-listo", raiz -> {
                ((Button) raiz.lookup("#usarElegido")).fire();
                ((TextField) raiz.lookup("#contrasena")).setText("tortillas2026");
                ((Button) raiz.lookup("#restaurar")).fire();
                assertTrue(raiz.lookup("#pasoListo").isVisible());
                assertFalse(raiz.lookup("#volver").isVisible());
            });
            assertTrue(Files.exists(com.pos.core.datos.Restauracion.archivoPendiente(carpeta.resolve("vistas.db"))));
        } finally {
            if (turnoQueSeCerro != null) {
                long id = turnoQueSeCerro;
                bdConfigurada.usar(c -> c.createStatement().executeUpdate(
                        "UPDATE turnos SET cerrado_en = NULL, cerrado_por = NULL WHERE id = " + id));
                turnoQueSeCerro = null;
            }
            // Las demás capturas no deben ver una restauración pendiente
            Files.deleteIfExists(com.pos.core.datos.Restauracion.archivoMarca(carpeta.resolve("vistas.db")));
            Files.deleteIfExists(com.pos.core.datos.Restauracion.archivoPendiente(carpeta.resolve("vistas.db")));
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
        }
    }

    @Test
    void jefeExcelImportarYExportar() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        productoJefe("9901", "Galletas surtidas 600 g", null, com.pos.core.model.Unidad.PIEZA, 5800, 4100, 0, 4_000, false);
        java.nio.file.Path carpeta = java.nio.file.Files.createTempDirectory("okzo-excel");
        ElectorDePrueba elector = new ElectorDePrueba();
        elector.guardarEn = carpeta;
        com.pos.modulos.comun.Archivos.usar(elector);
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true); // el resultado se comprueba en el acto
        try {
            elector.abrir = inventarioExcel(carpeta, "con-error.xlsx",
                    new Object[] {"9901", "Galletas surtidas 600 g", null, "Pieza", null, "41.00", null, "6", null},
                    new Object[] {null, "Arroz a granel", "Granos", "Kg", "28.00", "19.50", "2", "10.5", null},
                    new Object[] {null, "Atún en agua 140 g", null, null, null, null, null, "12", null});
            // 1) Vista previa con un renglón con error: no se puede importar y se explica qué corregir
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "12-jefe-importar-vista-previa", raiz -> {
                navegar(raiz, "Productos");
                boton((Parent) raiz, "Importar productos…").fire();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                capas.applyCss();
                Parent dialogo = (Parent) capas.getChildren().get(1);
                boton(dialogo, "Elegir archivo…").fire();
                dialogo.applyCss();
                dialogo.layout();
                assertTrue(boton(dialogo, "Importar").isDisabled(), "Con un error no se importa");
                assertTrue(dialogo.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .anyMatch(t -> t.contains("1 producto nuevo · 1 entrada · 0 sin cambios · 1 con error")));
            });
            // 2) Sin errores: se importa y la sección avisa
            elector.abrir = inventarioExcel(carpeta, "bueno.xlsx",
                    new Object[] {"9901", "Galletas surtidas 600 g", null, "Pieza", null, "41.00", null, "6", null},
                    new Object[] {null, "Arroz a granel", "Granos", "Kg", "28.00", "19.50", "2", "10.5", null});
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "12b-jefe-importar-listo", raiz -> {
                navegar(raiz, "Productos");
                boton((Parent) raiz, "Importar productos…").fire();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                capas.applyCss();
                Parent dialogo = (Parent) capas.getChildren().get(1);
                boton(dialogo, "Elegir archivo…").fire();
                assertFalse(boton(dialogo, "Importar").isDisabled());
                boton(dialogo, "Importar").fire();
                assertEquals(1, capas.getChildren().size(), "Se cerró al importar");
                assertTrue(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .anyMatch(t -> t.startsWith("Importación lista: 1 producto nuevo y 1 entrada")));
            });
            assertEquals(10_000, Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos(
                    "Galletas surtidas", null, true, false)).get(0).existencia());
            // 2b) El catálogo de Abarrotes Punto de Venta, con una base inventada
            elector.abrir = baseDeAbarrotes(carpeta.resolve("pdvdata.fdb"));
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "12e-jefe-importar-abarrotes", raiz -> {
                navegar(raiz, "Productos");
                boton((Parent) raiz, "Importar productos…").fire();
                refrescar(raiz);
                boton(deArriba(raiz), "Elegir archivo…").fire();
                refrescar(raiz);
                assertTrue(textos(deArriba(raiz)).contains("5 productos nuevos · 0 sin cambios · 0 no se importan"),
                        textos(deArriba(raiz)));
                assertTrue(deArriba(raiz).lookup(".check-box").isVisible(), "Se puede dejar fuera la existencia");
                sinRecortes(deArriba(raiz));
            });
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "12f-jefe-mayoreo", raiz -> {
                long galletas = Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos(
                        "Galletas surtidas", null, false, false)).get(0).id();
                Parent dialogo = editarEnPantalla(raiz, galletas);
                tecla(raiz, KeyCode.F9, false); // «Más datos»
                campoConAyuda(dialogo, "Vacío si no tiene").setText("60"); // más que el precio normal, $58
                boton(dialogo, "Guardar").fire();
                assertTrue(((Label) dialogo.lookup(".mensaje-error")).getText().startsWith(
                        "El mayoreo ($60.00) debe ser menor que el precio normal ($58.00)."));
                campoConAyuda(dialogo, "Vacío si no tiene").setText("52");
                boton(dialogo, "Guardar").fire();
                assertEquals(5_200L, Contenedor.productos().buscar(galletas).mayoreoCentavos());
                dialogo = editarEnPantalla(raiz, galletas);
                tecla(raiz, KeyCode.F9, false);
                refrescar(raiz);
                assertEquals("52.00", campoConAyuda(dialogo, "Vacío si no tiene").getText());
                sinRecortes(dialogo);
            });
            // 3) Exportar productos: el archivo queda donde se eligió y la sección lo dice
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "12c-jefe-exportar-productos", raiz -> {
                navegar(raiz, "Productos");
                boton((Parent) raiz, "Exportar a Excel").fire();
                assertTrue(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .anyMatch(t -> t.startsWith("Se exportaron ") && t.contains("Guardado en ")));
            });
            assertTrue(java.nio.file.Files.list(carpeta).anyMatch(f -> f.getFileName().toString().startsWith("OKZO productos ")));
            // 4) Peor espacio: el diálogo con la vista previa a 1000 × 640, letra 20, táctil
            elector.abrir = carpeta.resolve("con-error.xlsx");
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
            Sesion.iniciar(jefe, grande);
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "12d-jefe-importar-1000x640", raiz -> {
                navegar(raiz, "Productos");
                boton((Parent) raiz, "Importar productos…").fire();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                capas.applyCss();
                boton((Parent) capas.getChildren().get(1), "Elegir archivo…").fire();
            }, 1000, 640);
        } finally {
            com.pos.modulos.comun.Archivos.usar(null);
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        }
    }

    private static java.nio.file.Path baseDeAbarrotes(java.nio.file.Path archivo) throws java.io.IOException {
        var texto = com.pos.BaseFirebirdPrueba.Tipo.VARCHAR;
        var numero = com.pos.BaseFirebirdPrueba.Tipo.DOBLE;
        return new com.pos.BaseFirebirdPrueba()
                .tabla("DEPARTAMENTOS", new com.pos.BaseFirebirdPrueba.Columna("ID", com.pos.BaseFirebirdPrueba.Tipo.ENTERO),
                        new com.pos.BaseFirebirdPrueba.Columna("NOMBRE", texto))
                .fila(2, "Botanas inventadas").fila(3, "Verdura inventada")
                .tabla("PRODUCTOS", new com.pos.BaseFirebirdPrueba.Columna("CODIGO", texto),
                        new com.pos.BaseFirebirdPrueba.Columna("DESCRIPCION", texto),
                        new com.pos.BaseFirebirdPrueba.Columna("TVENTA", com.pos.BaseFirebirdPrueba.Tipo.CHAR),
                        new com.pos.BaseFirebirdPrueba.Columna("PCOSTO", numero),
                        new com.pos.BaseFirebirdPrueba.Columna("PVENTA", numero),
                        new com.pos.BaseFirebirdPrueba.Columna("DEPT", com.pos.BaseFirebirdPrueba.Tipo.ENTERO),
                        new com.pos.BaseFirebirdPrueba.Columna("DINVENTARIO", numero))
                .fila("88001", "Papas de prueba 45 g", "U", 13.0, 19.0, 2, 12.0)
                .fila("88002", "Cacahuates de prueba 60 g", "U", 9.5, 15.0, 2, 8.0)
                .fila("88003", "Cerveza de prueba 355 ml", "U", 15.0, 22.0, 0, 24.0)
                .fila("CHILE SECO", "Chile de prueba", "D", 90.0, 120.0, 3, 0.75)
                .fila("88005", "Jabón de prueba", "U", 30.0, 25.0, 0, 4.0)
                .escribir(archivo);
    }

    private static long categoria(String nombre) {
        return Contenedor.categorias().listar(true).stream().filter(c -> c.nombre().equals(nombre)).findFirst()
                .map(com.pos.core.model.Inventario.Categoria::id)
                .orElseGet(() -> Contenedor.categorias().crear(nombre).id());
    }

    private static long productoJefe(String codigo, String nombre, Long categoria, com.pos.core.model.Unidad unidad,
                                     long precio, long costo, long minimo, long existencia, boolean alcohol) {
        return Contenedor.productos().listar(new com.pos.core.model.Inventario.FiltroProductos(nombre, null, true, false))
                .stream().findFirst().map(com.pos.core.model.Producto::id)
                .orElseGet(() -> Contenedor.productos().crear(new com.pos.core.model.Inventario.DatosProducto(codigo, nombre,
                        categoria, null, unidad, precio, costo, minimo, alcohol), existencia).id());
    }

    private static void navegar(Parent raiz, String seccion) {
        raiz.lookupAll(".nav-item").stream().map(n -> (javafx.scene.control.ToggleButton) n)
                .filter(b -> seccion.equals(b.getText())).findFirst().orElseThrow().fire();
        raiz.applyCss();
        raiz.layout();
    }

    /** En Productos, elige el producto y abre su edición; devuelve el diálogo. */
    private static Parent editarEnPantalla(Parent raiz, long productoId) {
        navegar(raiz, "Productos");
        @SuppressWarnings("unchecked")
        javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
        tabla.getSelectionModel().select(tabla.getItems().stream().filter(pr -> pr.id() == productoId).findFirst().orElseThrow());
        boton(raiz, "Editar").fire();
        javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
        capas.applyCss();
        return (Parent) capas.getChildren().get(1);
    }

    private static void elegirUnidad(Parent dialogo, String empiezaCon) {
        ((javafx.scene.control.ToggleButton) dialogo.lookupAll(".chip").stream()
                .filter(n -> ((javafx.scene.control.ToggleButton) n).getText().startsWith(empiezaCon)).findFirst()
                .orElseThrow()).fire();
    }

    /** Como si pasaran los 150 ms de la búsqueda F2 abierta (la prueba corre en el hilo de JavaFX y no puede esperar). */
    private static void pasarPausaDeBusqueda(javafx.scene.layout.StackPane capas) {
        try {
            Object dialogo = com.pos.modulos.comun.Dialogo.activo(capas).orElseThrow();
            java.lang.reflect.Method m = dialogo.getClass().getDeclaredMethod("asegurarVigente");
            m.setAccessible(true);
            m.invoke(dialogo);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static TextField campoConAyuda(Parent dentro, String empiezaCon) {
        return dentro.lookupAll(".text-field").stream().map(n -> (TextField) n)
                .filter(t -> t.getPromptText() != null && t.getPromptText().startsWith(empiezaCon)).findFirst().orElseThrow();
    }

    /** Una devolución desde Ventas del día; el folio se escribe en el diálogo. */
    private static void abrirDevolucion(Parent raiz) {
        boton(raiz, "Ventas del día y Devoluciones").fire();
        refrescar(raiz);
        boton(deArriba(raiz), "Devolver…").fire();
        refrescar(raiz);
    }

    private static String seccionAbierta(Parent panel) {
        return panel.lookupAll(".nav-item").stream().map(n -> (javafx.scene.control.ToggleButton) n)
                .filter(javafx.scene.control.ToggleButton::isSelected).findFirst().orElseThrow().getText();
    }

    private static void tecla(Parent raiz, javafx.scene.input.KeyCode tecla, boolean control) {
        Node destino = raiz.getScene().getFocusOwner() != null ? raiz.getScene().getFocusOwner()
                : raiz.lookup("#campoCodigo") != null ? raiz.lookup("#campoCodigo") : raiz.lookup("#capas");
        destino.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", tecla, false,
                control, false, false));
    }

    /** Deja correr la pantalla (temporizadores incluidos) ese tiempo. */
    private static void esperar(int milisegundos) {
        Object fin = new Object();
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.millis(milisegundos));
        p.setOnFinished(e -> Platform.exitNestedEventLoop(fin, null));
        p.play();
        Platform.enterNestedEventLoop(fin);
    }

    private static void teclear(Parent raiz, String caracter) {
        raiz.lookup("#campoCodigo").fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_TYPED,
                caracter, "", javafx.scene.input.KeyCode.UNDEFINED, false, false, false, false));
    }

    /** El botón que empieza con ese texto; si enseña una tecla, también con ella: «F10 Buscar». */
    private static Button boton(Parent dentro, String empiezaCon) {
        List<Button> todos = dentro.lookupAll(".button").stream().map(n -> (Button) n).toList();
        return todos.stream().filter(b -> b.getText().equals(empiezaCon)).findFirst().or(() -> todos.stream()
                .filter(b -> b.getText().startsWith(empiezaCon) || conSuTecla(b).startsWith(empiezaCon)).findFirst()).orElseThrow();
    }

    /** Los botones de esa zona que se ven, con su tecla. */
    private static List<String> botonesALaVista(Parent zona) {
        return zona.lookupAll(".button").stream().map(n -> (Button) n).filter(VistasTest::aLaVista)
                .map(VistasTest::conSuTecla).toList();
    }

    private static String conSuTecla(Button b) {
        return b instanceof com.pos.modulos.comun.BotonTecla t && !t.getTecla().isEmpty() ? t.getTecla() + " " + t.getText()
                : b.getText();
    }

    /** Como lo manda el lector: todas las teclas de corrido y su propio Enter, a donde esté el foco. */
    private static void lector(Parent raiz, String codigo) {
        for (char letra : codigo.toCharArray()) {
            teclear(raiz, String.valueOf(letra));
        }
        tecla(raiz, KeyCode.ENTER, false);
    }

    /** Lo que se lleva en el ticket: «[Leche 2, Limón 0.350 kg]». */
    private static String ticket(Parent raiz) {
        return ((javafx.scene.control.TableView<?>) raiz.lookup("#tabla")).getItems().stream()
                .map(x -> (com.pos.core.model.Caja.Renglon) x)
                .map(x -> x.nombre() + " " + x.unidad().formato(x.cantidad())).toList().toString();
    }

    private static String textoDe(Parent raiz, String selector) {
        return ((Label) raiz.lookup(selector)).getText();
    }

    private static boolean esDescendiente(Node nodo, Node ancestro) {
        for (Node n = nodo; n != null; n = n.getParent()) {
            if (n == ancestro) {
                return true;
            }
        }
        return false;
    }

    private static void escanear(Parent raiz, String codigo) {
        TextField campo = (TextField) raiz.lookup("#campoCodigo");
        campo.setText(codigo);
        campo.fireEvent(new javafx.event.ActionEvent());
    }

    /** Diálogo mínimo para probar la base: un campo y nada más. */
    private static final class DialogoDePrueba extends com.pos.modulos.comun.Dialogo<String> {
        final TextField campo = new TextField();
        private final boolean cerrable;

        DialogoDePrueba(String titulo, boolean cerrable) {
            super(titulo);
            this.cerrable = cerrable;
            cuerpo.getChildren().add(campo);
        }

        @Override
        protected javafx.scene.Node enfoqueInicial() {
            return campo;
        }

        @Override
        protected boolean cerrablePorEsc() {
            return cerrable;
        }
    }

    @Test
    void alCerrarUnDialogoAnidadoElFocoVuelveAlDeAbajoYLaAperturaNoSeCierraConEsc() throws Exception {
        CompletableFuture<Void> listo = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                javafx.scene.layout.StackPane capas = new javafx.scene.layout.StackPane(new Button("Apariencia"));
                Stage ventana = new Stage();
                ventana.setScene(new Scene(capas, 800, 600));
                ventana.show();
                DialogoDePrueba abajo = new DialogoDePrueba("Abajo", true);
                abajo.mostrar(capas, r -> { });
                DialogoDePrueba arriba = new DialogoDePrueba("Arriba", true);
                arriba.mostrar(capas, r -> { });
                capas.applyCss(); // crea las pieles (el cuerpo va en un ScrollPane) para que el evento suba por la capa
                capas.layout();
                // Esc en el de arriba (como la autorización del jefe)
                arriba.campo.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                        false, false, false, false));
                Platform.runLater(() -> {
                    try {
                        assertEquals(2, capas.getChildren().size(), "Solo se cerró el de arriba");
                        assertTrue(abajo.campo.isFocused(), "El foco volvió al diálogo de abajo");
                        // Un diálogo obligatorio (abrir caja) no se cierra con Esc
                        DialogoDePrueba obligatorio = new DialogoDePrueba("Abrir caja", false);
                        obligatorio.mostrar(capas, r -> { });
                        capas.applyCss();
                        obligatorio.campo.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                                false, false, false, false));
                        assertEquals(3, capas.getChildren().size(), "La apertura sigue abierta");
                        ventana.close();
                        listo.complete(null);
                    } catch (Throwable t) {
                        ventana.close();
                        listo.completeExceptionally(t);
                    }
                });
            } catch (Throwable t) {
                listo.completeExceptionally(t);
            }
        });
        listo.get(15, TimeUnit.SECONDS);
    }

    @Test
    void unaBusquedaDeFolioFallidaNoDejaLaVentaAnterior() throws Exception {
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        CompletableFuture<Void> listo = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                var dialogo = new com.pos.modulos.trabajador.dialogos.DevolucionDialogo(null);
                javafx.scene.layout.StackPane capas = new javafx.scene.layout.StackPane();
                new Scene(capas, 800, 600);
                dialogo.mostrar(capas, r -> { });
                capas.applyCss();
                TextField folio = (TextField) capas.lookupAll(".text-field").iterator().next();
                folio.setText("999999");
                folio.fireEvent(new javafx.event.ActionEvent());
                // No hay venta con ese folio: no debe quedar ninguna fila de productos para devolver
                long camposCantidad = capas.lookupAll(".text-field").stream().count();
                assertEquals(1, camposCantidad, "Solo el campo de folio");
                listo.complete(null);
            } catch (Throwable t) {
                listo.completeExceptionally(t);
            }
        });
        listo.get(15, TimeUnit.SECONDS);
    }

    @Test
    void asistenteEnPantallaChicaConLetraMuyGrandeYTactil() throws Exception {
        // Peor caso de espacio: 1000 × 640 (mínimo de la ventana), letra de 20 px, densidad táctil
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        Sesion.iniciar(ana, grande);
        capturar(Vista.ASISTENTE_APARIENCIA, grande, "6-asistente-1000x640-letra-20-tactil", raiz -> { }, 1000, 640);
    }

    @Test
    void cancelarAparienciaRegresaAlMismoPanelSinRecargarlo() throws Exception {
        Apariencia deAna = Apariencia.PREDETERMINADA.conEstacion(Estacion.PRIMAVERA);
        Sesion.iniciar(ana, deAna);
        CompletableFuture<Boolean> mismoPanel = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Stage ventana = new Stage();
                Navegador.iniciar(ventana);
                Navegador.entrarAlPanel();
                Parent panel = ventana.getScene().getRoot();
                Navegador.abrirApariencia();
                Navegador.volverDeApariencia();
                mismoPanel.complete(ventana.getScene().getRoot() == panel);
            } catch (Throwable t) {
                mismoPanel.completeExceptionally(t);
            }
        });
        assertTrue(mismoPanel.get(15, TimeUnit.SECONDS), "El panel debe conservarse (p. ej. con una venta en curso)");
    }

    @Test
    void cerrarLaVentanaPausaComoCerrarSesionYSiNoSePuedeNoSeCierra() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre,"
                + " unidad, precio_centavos) VALUES ('7501', 'Leche entera 1 L', 'PIEZA', 2950)"));
        Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        long turno = Contenedor.turnos().abierto().orElseThrow().id();
        int pausadasAntes = Contenedor.ventas().pausadas().size();
        CompletableFuture<WritableImage> captura = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Stage ventana = new Stage();
                Navegador.iniciar(ventana);
                Navegador.entrarAlPanel();
                Parent raiz = ventana.getScene().getRoot();
                raiz.applyCss();
                raiz.layout();
                escanear(raiz, "7501");
                ((Button) raiz.lookup("#botonCobrar")).fire(); // el cobro queda abierto encima de la caja
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent cobro = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);

                // 1) No se puede pausar (otra ventana hizo el corte): la ventana no se cierra y el aviso sale en el
                // cobro, que sigue abierto
                bdConfigurada.usar(c -> c.createStatement().executeUpdate("UPDATE turnos SET cerrado_en = datetime('now'),"
                        + " cerrado_por = " + jefe.id() + " WHERE id = " + turno));
                javafx.stage.WindowEvent cierre = new javafx.stage.WindowEvent(ventana,
                        javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST);
                ventana.getOnCloseRequest().handle(cierre);
                assertTrue(cierre.isConsumed(), "La ventana no se cierra");
                cobro.applyCss();
                javafx.scene.control.Label enCobro = (javafx.scene.control.Label) cobro.lookup(".mensaje-error");
                assertTrue(enCobro.isVisible() && enCobro.getText().contains("vuelve a intentar salir"),
                        "El aviso se lee en el cobro: " + enCobro.getText());
                assertTrue(capas.getChildren().contains(cobro), "El cobro sigue abierto");
                raiz.applyCss();
                raiz.layout();
                WritableImage imagen = ventana.getScene().snapshot(null);

                // 2) Con la caja abierta otra vez, la X guarda la venta en pausa y la ventana se cierra
                bdConfigurada.usar(c -> c.createStatement().executeUpdate(
                        "UPDATE turnos SET cerrado_en = NULL, cerrado_por = NULL WHERE id = " + turno));
                cierre = new javafx.stage.WindowEvent(ventana, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST);
                ventana.getOnCloseRequest().handle(cierre);
                assertFalse(cierre.isConsumed(), "Con la venta guardada, se cierra");
                captura.complete(imagen); // después del segundo intento: lo de abajo ya ve la venta en pausa
            } catch (Throwable t) {
                captura.completeExceptionally(t);
            } finally {
                Navegador.alSalir(null);
            }
        });
        try {
            guardarPng(captura.get(15, TimeUnit.SECONDS), Path.of("target", "capturas", "13c-cerrar-ventana-cobro.png"));
            var pausadas = Contenedor.ventas().pausadas();
            assertEquals(pausadasAntes + 1, pausadas.size(), "La venta quedó en pausa (F5)");
            var guardada = pausadas.stream().filter(v -> "Pausada al salir".equals(v.nota())).findFirst().orElseThrow();
            assertEquals(2950, guardada.totalCentavos());
        } finally {
            // Limpieza aunque algo falle: la caja abierta y sin esta venta en pausa (las demás capturas no cuentan
            // con ella), y sin la sesión de Ana
            bdConfigurada.usar(c -> c.createStatement().executeUpdate(
                    "UPDATE turnos SET cerrado_en = NULL, cerrado_por = NULL WHERE id = " + turno));
            Sesion.iniciar(ana, Apariencia.PREDETERMINADA);
            for (var v : Contenedor.ventas().pausadas()) {
                if ("Pausada al salir".equals(v.nota())) {
                    Contenedor.ventas().cancelarPausada(v.id(), Contenedor.auth().autorizarJefe("tortillas2026",
                            com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_PAUSADA));
                }
            }
            Sesion.cerrar();
        }
    }

    @Test
    void elJefeCambiaSuContrasenaYVuelveAlLoginConUnAviso() throws Exception {
        com.pos.core.service.AuthService.Acceso acceso = Contenedor.auth().entrar(jefe.id(), "tortillas2026");
        Sesion.iniciar(acceso.usuario(), Apariencia.PREDETERMINADA, acceso.versionSesion());
        // Otra operación retiene el candado de revocaciones (como una exportación que tarda): el cambio se queda
        // «Guardando…» en segundo plano, con la ventana respondiendo, hasta que se suelte
        java.util.concurrent.CountDownLatch tomado = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch soltar = new java.util.concurrent.CountDownLatch(1);
        Thread retiene = new Thread(() -> com.pos.core.service.Permisos.revocando(bdConfigurada, () -> {
            tomado.countDown();
            try {
                soltar.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return null;
        }));
        retiene.start();
        assertTrue(tomado.await(5, TimeUnit.SECONDS));
        java.util.concurrent.atomic.AtomicBoolean cambiada = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicReference<Stage> ventanaRef = new java.util.concurrent.atomic.AtomicReference<>();
        CompletableFuture<WritableImage> dialogo = new CompletableFuture<>();
        CompletableFuture<WritableImage> guardando = new CompletableFuture<>();
        try {
            Platform.runLater(() -> {
                try {
                    Stage ventana = new Stage();
                    ventanaRef.set(ventana);
                    Navegador.iniciar(ventana);
                    Navegador.entrarAlPanel();
                    Parent raiz = ventana.getScene().getRoot();
                    raiz.applyCss();
                    raiz.layout();
                    navegar(raiz, "Usuarios");
                    @SuppressWarnings("unchecked")
                    javafx.scene.control.TableView<Usuario> tabla =
                            (javafx.scene.control.TableView<Usuario>) raiz.lookup(".table-view");
                    tabla.getSelectionModel().select(tabla.getItems().stream().filter(u -> u.id() == jefe.id())
                            .findFirst().orElseThrow());
                    boton(raiz, "Cambiar contraseña").fire();
                    javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                    capas.applyCss();
                    capas.layout();
                    Parent caja = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                    // El diálogo avisa que se cerrará la sesión
                    assertTrue(caja.lookupAll(".label").stream().anyMatch(n -> ((javafx.scene.control.Label) n)
                            .getText().startsWith("Al guardar se cierra tu sesión")));
                    dialogo.complete(ventana.getScene().snapshot(null));
                    for (Node n : caja.lookupAll(".password-field")) {
                        ((javafx.scene.control.PasswordField) n).setText("jamaica2027");
                    }
                    Button guardar = boton(caja, "Guardar");
                    guardar.fire();
                    // En segundo plano: se ve que se está guardando y no se puede reenviar ni cancelar
                    assertTrue(caja.lookupAll(".mensaje-aviso").stream().anyMatch(n -> n.isVisible()
                            && ((javafx.scene.control.Label) n).getText().startsWith("Guardando…")));
                    assertTrue(guardar.isDisabled() && boton(caja, "Cancelar").isDisabled());
                    assertTrue(Sesion.activa(), "Aún no se confirma");
                    // Ni la X ni «Cerrar sesión» cortan el cambio a la mitad
                    java.util.List<String> avisos = new java.util.ArrayList<>();
                    var avisoNormal = Navegador.avisarQueNoSePuedeSalir;
                    Navegador.avisarQueNoSePuedeSalir = avisos::add;
                    try {
                        javafx.stage.WindowEvent cierre = new javafx.stage.WindowEvent(ventana,
                                javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST);
                        ventana.getOnCloseRequest().handle(cierre);
                        assertTrue(cierre.isConsumed(), "La ventana no se cierra mientras se guarda");
                        assertFalse(Navegador.cerrarSesion(), "No se sale mientras se guarda");
                    } finally {
                        Navegador.avisarQueNoSePuedeSalir = avisoNormal;
                    }
                    assertEquals(java.util.List.of(Navegador.AVISO_SIN_CORTAR, Navegador.AVISO_SIN_CORTAR), avisos,
                            "Cada intento rechazado avisa en la pantalla actual");
                    assertTrue(Sesion.activa());
                    raiz.applyCss();
                    raiz.layout();
                    guardando.complete(ventana.getScene().snapshot(null));
                } catch (Throwable t) {
                    dialogo.completeExceptionally(t);
                    guardando.completeExceptionally(t);
                }
            });
            WritableImage imagenDialogo = dialogo.get(15, TimeUnit.SECONDS);
            WritableImage imagenGuardando = guardando.get(15, TimeUnit.SECONDS);
            // Se suelta antes de escribir las imágenes: el cambio no se acerca a su plazo
            soltar.countDown();
            guardarPng(imagenDialogo, Path.of("target", "capturas", "13a-contrasena-propia.png"));
            guardarPng(imagenGuardando, Path.of("target", "capturas", "13d-contrasena-guardando.png"));
        } finally {
            soltar.countDown();
            retiene.join(10_000);
        }
        // Confirmado el cambio, sale al login, que lo dice una sola vez
        WritableImage login = null;
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        try {
            while (login == null) {
                CompletableFuture<WritableImage> intento = new CompletableFuture<>();
                Platform.runLater(() -> {
                    try {
                        Parent alSalir = ventanaRef.get().getScene().getRoot();
                        alSalir.applyCss();
                        alSalir.layout();
                        javafx.scene.control.Label aviso = (javafx.scene.control.Label) alSalir.lookup("#avisoRestauracion");
                        if (aviso == null || !aviso.isVisible()) {
                            intento.complete(null);
                            return;
                        }
                        cambiada.set(true);
                        assertEquals("Tu contraseña cambió. Entra con la nueva.", aviso.getText());
                        assertFalse(Sesion.activa(), "La sesión se cerró");
                        intento.complete(ventanaRef.get().getScene().snapshot(null));
                    } catch (Throwable t) {
                        intento.completeExceptionally(t);
                    }
                });
                login = intento.get(15, TimeUnit.SECONDS);
                if (login == null && System.nanoTime() > limite) {
                    throw new AssertionError("No se abrió el login con el aviso");
                }
            }
            guardarPng(login, Path.of("target", "capturas", "13b-login-contrasena-cambio.png"));
        } finally {
            // Se deja la contraseña de siempre (las demás pruebas la usan), solo si de verdad se cambió
            if (cambiada.get() || !Sesion.activa()) {
                com.pos.core.service.AuthService.Acceso nuevo = Contenedor.auth().entrar(jefe.id(), "jamaica2027");
                Sesion.iniciar(nuevo.usuario(), Apariencia.PREDETERMINADA, nuevo.versionSesion());
                Contenedor.usuarios().cambiarContrasena(jefe.id(), "tortillas2026", "tortillas2026");
            }
            Sesion.cerrar();
        }
    }

    @Test
    void elJefeVendeEnSuCajaYVuelveAlPanelSinPerderElTicket() throws Exception {
        bdConfigurada.usar(c -> c.createStatement().executeUpdate("INSERT OR IGNORE INTO productos (codigo_barras, nombre,"
                + " unidad, precio_centavos) VALUES ('7501', 'Leche entera 1 L', 'PIEZA', 2950)"));
        com.pos.core.service.AuthService.Acceso acceso = Contenedor.auth().entrar(jefe.id(), "tortillas2026");
        Sesion.iniciar(acceso.usuario(), Apariencia.PREDETERMINADA, acceso.versionSesion());
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(50_000);
        }
        int pausadasAntes = Contenedor.ventas().pausadas().size();
        CompletableFuture<WritableImage> enCaja = new CompletableFuture<>();
        CompletableFuture<WritableImage> confirmar = new CompletableFuture<>();
        CompletableFuture<Boolean> cerro = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Stage ventana = new Stage();
                Navegador.iniciar(ventana);
                Navegador.entrarAlPanel();
                Parent panel = ventana.getScene().getRoot();
                panel.applyCss();
                panel.layout();
                // A medio escribir en Configuración: al volver de la caja lo escrito sigue ahí
                navegar(panel, "Configuración");
                javafx.scene.control.TextField nombreTienda = panel.lookupAll(".text-field").stream()
                        .map(n -> (javafx.scene.control.TextField) n)
                        .filter(t -> "Nombre de la tienda".equals(t.getPromptText())).findFirst().orElseThrow();
                String nombreGuardado = nombreTienda.getText();
                nombreTienda.setText("Abarrotes a medio escribir");
                boton(panel, "F1 Ventas").fire();
                boton(ventana.getScene().getRoot(), "Panel del jefe").fire();
                assertEquals("Abarrotes a medio escribir", nombreTienda.getText(), "No se pisa lo escrito");
                // F3 y F4 cambian de sección igual que en Caja; «Configuración» de Caja abre esa sección
                tecla(panel, javafx.scene.input.KeyCode.F3, false);
                assertEquals("Productos", seccionAbierta(panel));
                tecla(panel, javafx.scene.input.KeyCode.F1, false);
                assertTrue(ventana.getScene().getRoot() != panel, "F1 regresa a Ventas");
                boton(ventana.getScene().getRoot(), "Configuración").fire();
                assertTrue(ventana.getScene().getRoot() == panel);
                assertEquals("Configuración", seccionAbierta(panel));
                nombreTienda.setText(nombreGuardado);
                // Renombrar la tienda en el panel: la barra de la caja en espera muestra el nombre nuevo al volver
                Contenedor.tienda().cambiarNombre("Abarrotes Renombrada");
                try {
                    boton(panel, "F1 Ventas").fire();
                    assertEquals("Abarrotes Renombrada",
                            ((javafx.scene.control.Label) ventana.getScene().getRoot().lookup("#nombreTienda")).getText());
                    boton(ventana.getScene().getRoot(), "Panel del jefe").fire();
                } finally {
                    Contenedor.tienda().cambiarNombre(nombreGuardado);
                }
                navegar(panel, "Inicio");
                // Del panel a la caja
                boton(panel, "F1 Ventas").fire();
                Parent cajaRaiz = ventana.getScene().getRoot();
                assertTrue(cajaRaiz != panel, "Se abrió la caja");
                cajaRaiz.applyCss();
                cajaRaiz.layout();
                escanear(cajaRaiz, "7501");
                @SuppressWarnings("unchecked")
                javafx.scene.control.TableView<Object> tabla =
                        (javafx.scene.control.TableView<Object>) cajaRaiz.lookup(".table-view");
                assertEquals(1, tabla.getItems().size());
                enCaja.complete(ventana.getScene().snapshot(null));
                // A su panel y de regreso: la misma caja con el mismo ticket
                boton(cajaRaiz, "Panel del jefe").fire();
                assertTrue(ventana.getScene().getRoot() == panel, "Vuelve al mismo panel");
                boton(panel, "F1 Ventas").fire();
                assertTrue(ventana.getScene().getRoot() == cajaRaiz, "La misma caja, en espera");
                assertEquals(1, tabla.getItems().size(), "Con su ticket");
                // Cancelar: siendo jefe, es una confirmación sin contraseña
                boton(cajaRaiz, "Eliminar").fire();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) cajaRaiz.lookup("#capas");
                capas.applyCss();
                capas.layout();
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                assertTrue(dialogo.lookupAll(".password-field").isEmpty(), "No pide contraseña");
                assertTrue(dialogo.lookupAll(".label").stream().anyMatch(n -> ((javafx.scene.control.Label) n)
                        .getText().startsWith("Eres jefe")));
                cajaRaiz.applyCss();
                cajaRaiz.layout();
                confirmar.complete(ventana.getScene().snapshot(null));
                boton(dialogo, "Confirmar").fire();
                assertEquals(0, tabla.getItems().size(), "Venta cancelada");
                // Con otra venta en la caja, cerrar la ventana desde el panel la deja en pausa
                escanear(cajaRaiz, "7501");
                boton(cajaRaiz, "Panel del jefe").fire();
                javafx.stage.WindowEvent cierre = new javafx.stage.WindowEvent(ventana,
                        javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST);
                ventana.getOnCloseRequest().handle(cierre);
                boolean seCerraba = !cierre.isConsumed();
                // Cerrar sesión desde el panel con un fallo técnico al pausar: no sale y lleva a la caja
                boton(cajaRaiz, "Panel del jefe").fire();
                Navegador.alSalir(() -> {
                    throw new IllegalStateException("fallo de prueba al pausar");
                });
                assertFalse(Navegador.cerrarSesion(null), "No sale");
                assertTrue(ventana.getScene().getRoot() == cajaRaiz, "Lleva a la caja, donde está la venta");
                assertTrue(Sesion.vigente().isPresent(), "La sesión sigue abierta");
                cerro.complete(seCerraba);
            } catch (Throwable t) {
                enCaja.completeExceptionally(t);
                confirmar.completeExceptionally(t);
                cerro.completeExceptionally(t);
            } finally {
                Navegador.alSalir(null);
            }
        });
        try {
            guardarPng(enCaja.get(15, TimeUnit.SECONDS), Path.of("target", "capturas", "14a-jefe-caja.png"));
            guardarPng(confirmar.get(15, TimeUnit.SECONDS), Path.of("target", "capturas", "14b-jefe-confirma-cancelar.png"));
            assertTrue(cerro.get(15, TimeUnit.SECONDS), "La ventana se cierra con la venta guardada");
            assertEquals(pausadasAntes + 1, Contenedor.ventas().pausadas().size(), "La venta de la caja quedó en pausa");
            assertTrue(Contenedor.ventas().pausadas().stream().anyMatch(v -> "Pausada al salir".equals(v.nota())));
        } finally {
            for (var v : Contenedor.ventas().pausadas()) {
                if ("Pausada al salir".equals(v.nota())) {
                    Contenedor.ventas().cancelarPausada(v.id(), Contenedor.auth().confirmarComoJefe(
                            com.pos.core.service.AuthService.Autorizacion.Operacion.CANCELAR_PAUSADA));
                }
            }
            Sesion.cerrar();
        }
    }

    @Test
    void laBarraDelJefeYSuAperturaCabenCompletasConLetraGrandeA1000x640() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE).conDensidad(Densidad.TACTIL);
        try {
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "14c-jefe-barra-panel-1000x640",
                    raiz -> sinRecortes(raiz.lookup(".barra-superior")), 1000, 640);
            // El nombre más largo que se admite (40 letras): las acciones bajan a su propia fila
            String nombreAntes = Contenedor.tienda().nombre();
            Contenedor.tienda().cambiarNombre("SUPERMERCADO Y ABARROTES DE LA HUASTECAS");
            try {
                capturar(Vista.PANEL_ADMINISTRADOR, grande, "14e-jefe-barra-nombre-largo-1000x640",
                        raiz -> sinRecortes(raiz.lookup(".barra-superior")), 1000, 640);
                // En Verano oscuro el extremo derecho del cielo es claro: la identidad sola lleva fondo propio
                capturar(Vista.PANEL_ADMINISTRADOR, grande.conEstacion(com.pos.core.tema.Estacion.VERANO)
                        .conModo(com.pos.core.tema.Opciones.ModoColor.OSCURO), "14f-jefe-barra-nombre-largo-verano-oscuro",
                        raiz -> {
                            sinRecortes(raiz.lookup(".barra-superior"));
                            Node identidad = raiz.lookup(".identidad-barra");
                            assertTrue(identidad.getPseudoClassStates().stream()
                                    .anyMatch(c -> c.getPseudoClassName().equals("sola")), "Con fondo propio");
                        }, 1000, 640);
            } finally {
                Contenedor.tienda().cambiarNombre(nombreAntes);
            }
            capturar(Vista.PANEL_TRABAJADOR, grande, "14d-jefe-apertura-1000x640", raiz -> {
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                // La apertura que ve el jefe al llegar a una caja cerrada (con «Panel del jefe»)
                if (com.pos.modulos.comun.Dialogo.activo(capas).isEmpty()) {
                    new com.pos.modulos.trabajador.dialogos.AperturaDialogo().mostrar(capas, t -> { });
                }
                raiz.applyCss();
                raiz.layout();
                sinRecortes(raiz.lookup(".barra-superior"));
                Parent dialogo = (Parent) capas.getChildren().get(capas.getChildren().size() - 1);
                boton(dialogo, "Panel del jefe");
                sinRecortes(dialogo);
            }, 1000, 640);
        } finally {
            Sesion.cerrar();
        }
    }

    /** A 1280 de ancho (un monitor chico de tienda) ninguna columna queda escondida a la derecha, haya renglones o no. */
    private static void cabenLasColumnas(Parent raiz) {
        for (Node n : raiz.lookupAll(".table-view")) {
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) n;
            if (aLaVista(tabla)) {
                double piden = 24 + tabla.getVisibleLeafColumns().stream()
                        .mapToDouble(javafx.scene.control.TableColumn::getMinWidth).sum();
                assertTrue(piden <= tabla.getWidth(), "No caben las columnas " + tabla.getVisibleLeafColumns().stream()
                        .map(javafx.scene.control.TableColumn::getText).toList() + ": piden " + piden + " y hay " + tabla.getWidth());
            }
        }
    }

    /** Cada botón y etiqueta de una línea dentro de {@code zona} se ve con su texto completo y dentro de la ventana. */
    private static void sinRecortes(Node zona) {
        assertNotNull(zona);
        for (int i = 0; i < 2; i++) { // la barra se reacomoda durante el primer layout
            zona.getScene().getRoot().applyCss();
            zona.getScene().getRoot().layout();
        }
        javafx.geometry.Bounds ventana = new javafx.geometry.BoundingBox(0, 0,
                zona.getScene().getWidth(), zona.getScene().getHeight());
        for (Node n : Nodos.todos(zona, ".button", ".label")) {
            // Lo que se desplaza puede quedar más abajo: se llega a él
            if (aLaVista(n) && n.getScene() != null && Nodos.desplazableDe(n) == null) {
                javafx.geometry.Bounds b = n.localToScene(n.getLayoutBounds());
                assertTrue(b.getMinX() >= -0.5 && b.getMinY() >= -0.5 && b.getMaxX() <= ventana.getMaxX() + 0.5
                        && b.getMaxY() <= ventana.getMaxY() + 0.5, "Fuera de la ventana: " + n + " " + b);
            }
        }
        for (Node n : Nodos.todos(zona, ".button", ".toggle-button")) {
            var b = (javafx.scene.control.ButtonBase) n;
            if (aLaVista(b) && !b.isWrapText()) { // el que se parte en dos renglones no se recorta
                assertTrue(b.getWidth() + 0.5 >= b.prefWidth(-1), "Recortado: «" + b.getText() + "» " + b.getWidth()
                        + " < " + b.prefWidth(-1));
            }
        }
        for (Node n : ((Parent) zona).lookupAll(".label")) {
            javafx.scene.control.Label l = (javafx.scene.control.Label) n;
            if (aLaVista(l) && !l.isWrapText() && l.getScene() != null && !(l.getParent() instanceof Button)) {
                assertTrue(l.getWidth() + 0.5 >= l.prefWidth(-1), "Recortado: «" + l.getText() + "»");
            }
        }
    }

    /** Visible de verdad: ni el control ni ninguno de sus contenedores está oculto. */
    private static boolean aLaVista(Node n) {
        for (Node x = n; x != null; x = x.getParent()) {
            if (!x.isVisible()) {
                return false;
            }
        }
        return true;
    }

    /** Hay una versión nueva: el login lo dice, Inicio la ofrece con lo que trae y, si la descarga falla, OKZO sigue igual. */
    @Test
    void versionNuevaDeOkzo(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        java.nio.file.Path programa = java.nio.file.Files.createDirectories(dir.resolve("app/OKZO/bin")).resolve("OKZO");
        java.nio.file.Files.writeString(programa, "");
        var instalada = new com.pos.core.actualizacion.Instalacion(com.pos.core.actualizacion.Paquete.LINUX_PORTABLE,
                new com.pos.core.actualizacion.Version(1, 1, 0), programa);
        // Puerto 1 de esta computadora: nadie contesta, como si no hubiera internet
        var actualizador = new com.pos.core.actualizacion.Actualizador(instalada, java.net.URI.create("http://127.0.0.1:1/"),
                dir.resolve("actualizaciones"));
        var nueva = new com.pos.core.actualizacion.VersionDisponible(new com.pos.core.actualizacion.Version(1, 2, 0),
                "OKZO-1.2.0-linux.tar.gz", "0".repeat(64), 83_820_711, List.of(
                "Caja: ahora imprime el ticket de cada venta en la impresora térmica, y puedes repetir el último cuando se atore.",
                "Reportes: compara este mes con el anterior."));
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            Actualizaciones.simular(actualizador, nueva);
            capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "22a-login-version-nueva", raiz ->
                    visto.set(((Label) raiz.lookup("#avisoVersion")).getText()));
            assertEquals("Hay una versión nueva de OKZO (1.2.0). El jefe la instala desde Inicio.", visto.get());
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22b-inicio-version-nueva", raiz -> { });
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22c-actualizar", raiz -> {
                boton(raiz, "Ver qué trae y actualizar").fire();
                raiz.applyCss();
                raiz.layout();
                sinRecortes(raiz.lookup(".dialogo"));
            });
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22d-actualizar-sin-internet", raiz -> {
                boton(raiz, "Ver qué trae y actualizar").fire();
                Parent dialogo = (Parent) raiz.lookup(".dialogo");
                boton(dialogo, "Actualizar ahora").fire();
                visto.set(dialogo.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("No se pudo descargar")).findFirst().orElse("nada")
                        + boton(dialogo, "Actualizar ahora").isDisabled() + boton(dialogo, "Más tarde").isDisabled());
            });
            assertTrue(visto.get().endsWith("OKZO sigue funcionando igual.falsefalse"), visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22e-configuracion-version", raiz -> {
                navegar(raiz, "Configuración");
                raiz.applyCss();
                raiz.layout();
                Button buscar = boton(raiz, "Buscar versión nueva");
                buscar.fire();
                for (Node n = buscar; n != null; n = n.getParent()) {
                    if (n instanceof javafx.scene.control.ScrollPane sp) {
                        sp.setVvalue(sp.getVmax());
                    }
                }
            });
            // Con algo del usuario en la carpeta no la toca: manda a la página de descarga
            java.nio.file.Files.writeString(dir.resolve("app/OKZO/lista de precios.txt"), "");
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22f-actualizar-a-mano", raiz -> {
                boton(raiz, "Ver qué trae y actualizar").fire();
                visto.set(boton((Parent) raiz.lookup(".dialogo"), "Abrir la página").getText());
            });
            assertEquals("Abrir la página de descarga", visto.get());
        } finally {
            Actualizaciones.simular(null, null);
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
        }
    }

    /** 1.1.0: compras a proveedores, entradas y salidas de dinero y la sección Dinero, de punta a punta. */
    @Test
    void comprasAProveedoresYDinero() throws Exception {
        Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        int martes = com.pos.core.model.DiasVisita.de(List.of(java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.FRIDAY));
        long lala = Contenedor.proveedores().crear("Lácteos Lala", "833 111 2222", "Pasa temprano", martes).id();
        Contenedor.proveedores().crear("Bimbo", "", "", martes);
        long leche = productoJefe("9981", "Leche Lala 1 L", null, com.pos.core.model.Unidad.PIEZA, 2950, 2100, 6_000, 10_000, false);
        long queso = productoJefe("9982", "Queso panela", null, com.pos.core.model.Unidad.KG, 18_000, 10_000, 2_500, 0, false);
        Contenedor.compras().registrar(lala, List.of(
                new com.pos.core.model.Finanzas.RenglonCompra(leche, com.pos.core.model.Unidad.PIEZA, 12_000, 2_100L, null),
                new com.pos.core.model.Finanzas.RenglonCompra(queso, com.pos.core.model.Unidad.KG, 1_500, null, 15_000L)), null,
                com.pos.core.model.Finanzas.Pago.PENDIENTE, "nota 12");
        if (Contenedor.turnos().abierto().isEmpty()) {
            Contenedor.turnos().abrir(100_000);
        }
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            // En Caja, F8: se paga un gasto con la sugerencia de un toque
            long antes = Contenedor.dinero().efectivoEnCaja();
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "20a-caja-salida-gasto", raiz -> {
                Parent dialogo = abrirDinero(raiz);
                chip(dialogo, "Gasto").fire();
                boton(dialogo, "Luz").fire();
                campoConAyuda(dialogo, "En pesos").setText("150");
                raiz.applyCss();
                raiz.layout();
                sinRecortes(dialogo);
            });
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "20b-caja-pago-proveedor", raiz -> {
                Parent dialogo = abrirDinero(raiz);
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible> combo =
                        (javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible>) dialogo.lookup(".combo-box");
                combo.getSelectionModel().select(combo.getItems().stream().filter(e -> e.id() == lala).findFirst().orElseThrow());
                campoConAyuda(dialogo, "En pesos").setText("320");
                campoConAyuda(dialogo, "En pesos").fireEvent(new javafx.event.ActionEvent());
                visto.set(((Label) raiz.lookup("#aviso")).getText());
            });
            assertEquals("Se pagaron $320.00 a Lácteos Lala. Lo que trajo se agrega en Proveedores.", visto.get());
            assertEquals(antes - 32_000, Contenedor.dinero().efectivoEnCaja());
            Contenedor.dinero().registrar(com.pos.core.model.Finanzas.Concepto.GASTO, 15_000, "Luz", true);
            Contenedor.dinero().registrar(com.pos.core.model.Finanzas.Concepto.CAMBIO, 20_000, "Monedas", true);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "20c-caja-movimientos-del-turno", raiz ->
                    boton(abrirDinero(raiz), "Ver los de este turno").fire());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "20d-corte-con-entradas-y-salidas", raiz ->
                    boton(raiz, "Corte").fire());

            // Proveedores: sus productos salen solos y la compra se captura con cantidades
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21a-proveedores", raiz -> {
                elegirProveedor(raiz, lala);
                visto.set(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                        .filter(t -> t != null && t.startsWith("Hoy vienen")).findFirst().orElse("nada"));
            });
            assertEquals("Hoy vienen Bimbo y Lácteos Lala.", visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21b-proveedores-compras", raiz -> {
                elegirProveedor(raiz, lala);
                chipOPestana(raiz, "Compras").fire();
            });
            long existencia = Contenedor.productos().buscar(leche).existencia();
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21c-compra", raiz -> {
                Parent dialogo = abrirCompra(raiz, lala);
                List<TextField> campos = camposDeCompra(dialogo);
                campos.get(0).setText("24"); // leche, con su último costo ya puesto
                campos.get(3).setText("2"); // queso: se escribe el importe y sale el costo por kilo
                campos.get(5).setText("230");
                visto.set(campos.get(2).getText() + "|" + campos.get(4).getText() + "|"
                        + campoConAyuda(dialogo, "Se suma solo").getText());
                raiz.applyCss();
                raiz.layout();
                sinRecortes(dialogo);
            });
            assertEquals("504|115|734", visto.get().replace(".00", ""));
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21d-compra-registrada", raiz -> {
                Parent dialogo = abrirCompra(raiz, lala);
                camposDeCompra(dialogo).get(0).setText("24");
                boton(dialogo, "Registrar compra").fire(); // sin decir cómo se pagó
                visto.set(String.valueOf(((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().size()));
                chip(dialogo, "Con otro dinero").fire();
                boton(dialogo, "Registrar compra").fire();
                visto.set(visto.get() + "|" + ((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().size());
            });
            assertEquals("2|1", visto.get(), "Hasta elegir cómo se pagó no se registra");
            assertEquals(existencia + 24_000, Contenedor.productos().buscar(leche).existencia());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21e-proveedor-dias", raiz -> {
                elegirProveedor(raiz, lala);
                boton(raiz, "Editar").fire();
            });
            // Lo que se pagó en Caja sin productos se ofrece al registrar la entrada
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "21f-entrada-de-la-compra", raiz -> {
                navegar(raiz, "Productos");
                @SuppressWarnings("unchecked")
                javafx.scene.control.TableView<com.pos.core.model.Producto> tabla =
                        (javafx.scene.control.TableView<com.pos.core.model.Producto>) raiz.lookup(".table-view");
                tabla.getSelectionModel().select(tabla.getItems().stream().filter(p -> p.id() == leche).findFirst().orElseThrow());
                boton(raiz, "Registrar entrada").fire();
                raiz.applyCss();
                raiz.layout();
                javafx.scene.layout.StackPane capas = (javafx.scene.layout.StackPane) raiz.lookup("#capas");
                Parent dialogo = (Parent) capas.getChildren().get(1);
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible> combo =
                        (javafx.scene.control.ComboBox<com.pos.modulos.comun.Elegible>) dialogo.lookup(".combo-box");
                combo.getSelectionModel().select(combo.getItems().stream()
                        .filter(e -> e.id() != null && e.id() == lala).findFirst().orElseThrow());
                javafx.scene.control.CheckBox casilla = (javafx.scene.control.CheckBox) dialogo.lookup(".check-box");
                visto.set(casilla.isVisible() + " " + casilla.isSelected() + " " + casilla.getText().contains("$320.00"));
            });
            assertEquals("true true true", visto.get());

            // Dinero: lo que se gana y lo que se invierte
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22a-dinero", raiz -> navegar(raiz, "Dinero"));
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22b-dinero-registrar", raiz -> {
                navegar(raiz, "Dinero");
                boton(raiz, "Registrar entrada o salida").fire();
            });
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "22c-inicio-visitas", raiz ->
                    visto.set(raiz.lookupAll(".label").stream().map(n -> ((Label) n).getText())
                            .filter(t -> t != null && t.startsWith("Hoy te")).findFirst().orElse("nada")));
            assertEquals("Hoy te visitan Bimbo y Lácteos Lala", visto.get());
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE);
            Sesion.iniciar(jefe, grande); // las columnas se miden con la letra de quien entró
            capturar(Vista.PANEL_TRABAJADOR, grande, "23a-caja-salida-1000x640", raiz -> abrirDinero(raiz), 1000, 640);
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "23b-compra-1000x640", raiz -> abrirCompra(raiz, lala), 1000, 640);
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "23c-proveedores-1000x640", raiz -> elegirProveedor(raiz, lala), 1000, 640);
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "23d-dinero-1000x640", raiz -> navegar(raiz, "Dinero"), 1000, 640);
            Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
        } finally {
            if (!Sesion.activa()) {
                Sesion.iniciar(jefe, Apariencia.PREDETERMINADA);
            }
            for (com.pos.core.model.Contacto c : Contenedor.proveedores().listar(false)) {
                if (c.diasVisita() != 0) { // Inicio vuelve a quedar como lo esperan las demás pruebas
                    Contenedor.proveedores().editar(c.id(), c, c.nombre(), c.telefono(), c.notas(), 0);
                }
            }
            Sesion.cerrar();
        }
    }

    /** 1.2.0: el six y la lata, vender fiado y abonar, y el ticket impreso. En su propia tienda. */
    @Test
    void paquetesFiadoYTicket() throws Exception {
        com.pos.modulos.comun.SegundoPlano.usarSincrono(true);
        Contenedor.inicializar(new ConexionBD(carpeta.resolve("tienda-1-2-0.db")));
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            Sesion.cerrar();
            Contenedor.configuracion().completar(com.pos.ConfiguracionPrueba.datos("Abarrotes Mary", "Don Beto",
                    "tortillas2026", "tortillas2026", List.of(new CajeroNuevo("Ana López", "4821"))));
            Usuario cajera = Contenedor.usuarios().listarActivos().get(0);
            Usuario patron = Contenedor.usuarios().listarActivos().get(1);
            Sesion.iniciar(patron, Apariencia.PREDETERMINADA);
            long lata = Contenedor.productos().crear(new com.pos.core.model.Inventario.DatosProducto("7501", "Refresco lata 355 ml",
                    null, null, com.pos.core.model.Unidad.PIEZA, 1_900, 1_300, 0, false), 48_000).id();
            Contenedor.productos().crear(new com.pos.core.model.Inventario.DatosProducto("7502", "Jabón de barra 200 g",
                    null, null, com.pos.core.model.Unidad.PIEZA, 2_450, 1_700, 0, false), 20_000);

            // Paquetes al editar el producto: alta del six con su código, y la cuenta de cuánto sale cada pieza
            Consumer<Parent> abrirPaquetes = raiz -> {
                boton(editarEnPantalla(raiz, lata), "Paquetes").fire();
                refrescar(raiz);
            };
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24a-paquete-nuevo", raiz -> {
                abrirPaquetes.accept(raiz);
                boton(deArriba(raiz), "Agregar paquete").fire();
                refrescar(raiz);
                Parent alta = deArriba(raiz);
                boton(alta, "Six").fire();
                campoConAyuda(alta, "En pesos").setText("70");
                visto.set(textos(alta));
                campoConAyuda(alta, "En pesos").setText("100");
                campoConAyuda(alta, "Escanéalo").setText("7506");
                sinRecortes(alta);
            });
            assertTrue(visto.get().contains("te cuestan $78.00"), visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24b-paquetes", raiz -> {
                abrirPaquetes.accept(raiz);
                boton(deArriba(raiz), "Agregar paquete").fire();
                refrescar(raiz);
                Parent alta = deArriba(raiz);
                boton(alta, "Six").fire();
                campoConAyuda(alta, "En pesos").setText("100");
                campoConAyuda(alta, "Escanéalo").setText("7506");
                boton(alta, "Guardar").fire();
                refrescar(raiz);
                sinRecortes(deArriba(raiz));
            });
            assertEquals("Six", Contenedor.paquetes().de(lata).get(0).nombre());

            // Clientes: se le fía a Doña Mary hasta $300
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24c-cliente-con-fiado", raiz -> {
                navegar(raiz, "Clientes");
                boton(raiz, "Nuevo cliente").fire();
                refrescar(raiz);
                Parent alta = deArriba(raiz);
                campoConAyuda(alta, "Por ejemplo: Doña").setText("Doña Mary");
                ((javafx.scene.control.CheckBox) alta.lookup(".check-box")).setSelected(true);
                campoConAyuda(alta, "En pesos; vacío").setText("300");
                refrescar(raiz);
                sinRecortes(alta);
            });
            long mary = Contenedor.fiado().guardarCliente(() -> Contenedor.clientes().crear("Doña Mary", "833 111 2233",
                    "Calle 5"), true, 30_000L).id();
            Contenedor.fiado().guardarCliente(() -> Contenedor.clientes().crear("Luis de la tortillería", "", ""), true, null);

            com.pos.modulos.comun.Archivos.Elector logoElegido = new com.pos.modulos.comun.Archivos.Elector() {
                final java.nio.file.Path imagen = com.pos.LogoPrueba.escribir(carpeta.resolve("logo.png"));

                @Override
                public java.nio.file.Path guardar(javafx.stage.Window ventana, String titulo, String nombreSugerido) {
                    return null;
                }

                @Override
                public java.nio.file.Path abrir(javafx.stage.Window ventana, String titulo) {
                    return null;
                }

                @Override
                public java.nio.file.Path imagen(javafx.stage.Window ventana, String titulo) {
                    return imagen;
                }
            };
            // Configuración › Ticket: se elige la impresora y se ve cómo sale
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24d-config-ticket", raiz -> {
                navegar(raiz, "Configuración");
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<String> impresoras =
                        (javafx.scene.control.ComboBox<String>) raiz.lookup(".combo-box");
                assertFalse(aLaVista(boton(raiz, "Imprimir prueba")), "Sin impresora no hay prueba");
                impresoras.setValue(com.pos.ImpresoraPrueba.NOMBRE);
                ((javafx.scene.control.TextArea) raiz.lookup(".text-area")).setText("Av. Hidalgo 123, Tampico\nTel. 833 123 4567");
                com.pos.modulos.comun.Archivos.usar(logoElegido);
                boton(raiz, "Elegir imagen").fire();
                boton(raiz, "Imprimir prueba").fire();
                boton(raiz, "Guardar ticket").fire();
                refrescar(raiz);
                bajarHasta(raiz, boton(raiz, "Guardar ticket"));
            });
            assertEquals(1, impresora.tickets.size(), "La prueba");
            assertTrue(Contenedor.tickets().ajustes().hayImpresora());
            assertEquals(Contenedor.tickets().ajustes().logo(), impresora.ultimo.logo(), "Se guardó el logo de la prueba");

            // Al elegir el logo, la pantalla baja sola hasta el aviso y la muestra
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24r-logo-recien-elegido", raiz -> {
                navegar(raiz, "Configuración");
                boton(raiz, "Quitar logo").fire();
                visto.set(textos(raiz));
                boton(raiz, "Elegir imagen").fire();
            }, 1000, 640);
            assertTrue(visto.get().contains("Se quitó el logo."), visto.get());
            // Caja: el six por su código o por nombre, y cobrar fiado
            Sesion.iniciar(cajera, Apariencia.PREDETERMINADA);
            Contenedor.turnos().abrir(50_000);
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24e-caja-buscar-paquete", raiz -> {
                escanear(raiz, "7506");
                escanear(raiz, "7501");
                boton(raiz, "F10 Buscar").fire();
                refrescar(raiz);
                Parent busqueda = deArriba(raiz);
                campoConAyuda(busqueda, "Escribe").setText("refresco");
                campoConAyuda(busqueda, "Escribe").fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.DOWN, false, false, false, false));
                boton(raiz, "F2 Clientes");
                boton(raiz, "Reimprimir Último Ticket");
            });
            for (var pausada : Contenedor.ventas().pausadas()) {
                visto.set(pausada.nota());
            }
            Consumer<Parent> hastaElCliente = raiz -> {
                escanear(raiz, "7506");
                escanear(raiz, "7502");
                ((Button) raiz.lookup("#botonCobrar")).fire();
                refrescar(raiz);
                chip(deArriba(raiz), "Fiado").setSelected(true);
                refrescar(raiz);
            };
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24f-cobro-a-quien-se-fia", raiz -> {
                hastaElCliente.accept(raiz);
                sinRecortes(deArriba(raiz));
            });
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24g-cobro-fiado", raiz -> {
                hastaElCliente.accept(raiz);
                boton(deArriba(raiz), "Elegir").fire();
                refrescar(raiz);
                Parent cobro = deArriba(raiz);
                campoConAyuda(cobro, "Monto").setText("100");
                boton(cobro, "Agregar pago").fire();
                refrescar(raiz);
                sinRecortes(cobro);
                visto.set(textos(cobro));
            });
            assertTrue(visto.get().contains("Se le fía a Doña Mary. No debe nada y se le puede fiar $300.00."), visto.get());
            impresora.tickets.clear();
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24h-caja-tras-fiar", raiz -> {
                hastaElCliente.accept(raiz);
                boton(deArriba(raiz), "Elegir").fire();
                refrescar(raiz);
                Parent cobro = deArriba(raiz);
                TextField monto = campoConAyuda(cobro, "Monto");
                monto.fireEvent(new javafx.event.ActionEvent()); // Enter: todo fiado
                visto.set(((Label) raiz.lookup("#aviso")).getText());
            });
            assertEquals("Folio 1 · Cambio $0.00", visto.get());
            assertTrue(impresora.tickets.get(0).contains("Fiado a: Doña Mary"), impresora.tickets.toString());
            assertEquals(12_450, Contenedor.fiado().cuenta(mary).debeCentavos());

            // Una venta que pasa del límite: pide al jefe, en el mismo cobro
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24i-fiado-sobre-limite", raiz -> {
                escanear(raiz, "7506");
                escanear(raiz, "7506");
                ((Button) raiz.lookup("#botonCobrar")).fire();
                refrescar(raiz);
                chip(deArriba(raiz), "Fiado").setSelected(true);
                refrescar(raiz);
                boton(deArriba(raiz), "Elegir").fire();
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "Monto").fireEvent(new javafx.event.ActionEvent());
                refrescar(raiz);
                visto.set(textos(deArriba(raiz)));
            });
            assertTrue(visto.get().contains("se le fía hasta $300.00"), visto.get());

            // Si la impresora falla, la venta queda y se dice cómo volver a imprimir
            impresora.apagada = true;
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24j-caja-no-imprimio", raiz -> {
                escanear(raiz, "7501");
                ((Button) raiz.lookup("#botonCobrar")).fire();
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "Monto").fireEvent(new javafx.event.ActionEvent());
                visto.set(((Label) raiz.lookup("#mensaje")).getText());
            });
            impresora.apagada = false;
            assertTrue(visto.get().startsWith("La venta sí quedó, pero no se imprimió su ticket."), visto.get());
            assertEquals(2, Contenedor.ventas().ventasDelTurno().size());

            // F1: su cuenta y un abono en efectivo
            Consumer<Parent> abrirCuenta = raiz -> {
                boton(raiz, "F2 Clientes").fire();
                refrescar(raiz);
                boton(deArriba(raiz), "Ver su cuenta").fire();
                refrescar(raiz);
            };
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24k-fiado-lista", raiz -> {
                boton(raiz, "F2 Clientes").fire();
                refrescar(raiz);
                sinRecortes(deArriba(raiz));
            });
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24l-abono", raiz -> {
                abrirCuenta.accept(raiz);
                boton(deArriba(raiz), "Recibir abono").fire();
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "En pesos").setText("50");
                sinRecortes(deArriba(raiz));
            });
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24m-cuenta-tras-abonar", raiz -> {
                abrirCuenta.accept(raiz);
                boton(deArriba(raiz), "Recibir abono").fire();
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "En pesos").setText("50");
                boton(deArriba(raiz), "Recibir").fire();
                refrescar(raiz);
                sinRecortes(deArriba(raiz));
                visto.set(textos(deArriba(raiz)));
            });
            assertTrue(visto.get().contains("Abonó $50.00. Queda debiendo $74.50."), visto.get());
            assertTrue(impresora.tickets.get(impresora.tickets.size() - 1).contains("Recibo de abono"));

            // Devolución de lo fiado: el jefe ve que baja la deuda y que no sale efectivo
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24n-devolucion-de-fiado", raiz -> {
                abrirDevolucion(raiz);
                refrescar(raiz);
                campoConAyuda(deArriba(raiz), "Folio").setText("1");
                boton(deArriba(raiz), "Buscar").fire();
                refrescar(raiz);
                deArriba(raiz).lookupAll(".text-field").stream().map(n -> (TextField) n)
                        .filter(c -> "0".equals(c.getPromptText())).skip(1).findFirst().orElseThrow().setText("1");
                boton(deArriba(raiz), "Devolver").fire();
                refrescar(raiz);
                visto.set(textos(deArriba(raiz)));
            });
            assertTrue(visto.get().contains("Se le fió a Doña Mary: debe $24.50 menos. No se entrega efectivo."), visto.get());
            capturar(Vista.PANEL_TRABAJADOR, Apariencia.PREDETERMINADA, "24o-corte-con-fiado", raiz -> {
                boton(raiz, "Corte").fire();
                refrescar(raiz);
                sinRecortes(deArriba(raiz));
                visto.set(textos(deArriba(raiz)));
            });
            assertTrue(visto.get().contains("Abonos de fiado en efectivo") && visto.get().contains("$569.00"), visto.get());

            // Pantalla chica con letra muy grande
            Apariencia grande = Apariencia.PREDETERMINADA.conLetra(TamanoLetra.MUY_GRANDE);
            capturar(Vista.PANEL_TRABAJADOR, grande, "25a-caja-1000x640", raiz -> escanear(raiz, "7506"), 1000, 640);
            capturar(Vista.PANEL_TRABAJADOR, grande, "25b-cobro-fiado-1000x640", raiz -> {
                hastaElCliente.accept(raiz);
                boton(deArriba(raiz), "Elegir").fire();
            }, 1000, 640);
            capturar(Vista.PANEL_TRABAJADOR, grande, "25c-cuenta-1000x640", abrirCuenta, 1000, 640);

            // Panel del jefe
            Sesion.iniciar(patron, Apariencia.PREDETERMINADA);
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24p-clientes", raiz -> {
                navegar(raiz, "Clientes");
                visto.set(textos(raiz));
            });
            assertTrue(visto.get().contains("Te deben $74.50 en total."), visto.get());
            capturar(Vista.PANEL_ADMINISTRADOR, Apariencia.PREDETERMINADA, "24q-dinero-con-fiado", raiz -> navegar(raiz, "Dinero"));
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "25d-paquetes-1000x640", abrirPaquetes, 1000, 640);
            capturar(Vista.PANEL_ADMINISTRADOR, grande, "25e-config-ticket-1000x640", raiz -> {
                navegar(raiz, "Configuración");
                refrescar(raiz);
                bajarHasta(raiz, boton(raiz, "Quitar logo"));
                assertEquals("Cambiar imagen…", boton(raiz, "Cambiar imagen").getText());
            }, 1000, 640);
        } finally {
            com.pos.modulos.comun.Archivos.usar(null);
            com.pos.modulos.comun.SegundoPlano.usarSincrono(false);
            Sesion.cerrar();
            Contenedor.inicializar(bdConfigurada);
        }
    }

    private static void refrescar(Parent raiz) {
        raiz.applyCss();
        raiz.layout();
    }

    /** El diálogo que está encima. */
    private static Parent deArriba(Parent raiz) {
        var capas = ((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren();
        return (Parent) capas.get(capas.size() - 1);
    }

    /** Todo lo que se lee en esa zona. */
    private static String textos(Parent zona) {
        return zona.lookupAll(".label").stream().filter(Label.class::isInstance).map(n -> ((Label) n).getText())
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining("\n"));
    }

    /** Desplaza la sección hasta que el control quede a la vista. */
    private static void bajarHasta(Parent raiz, Node control) {
        for (Node n = control; n != null; n = n.getParent()) {
            if (n instanceof javafx.scene.control.ScrollPane s) {
                com.pos.core.util.Controles.desplazarHasta(s, control);
                return;
            }
        }
    }

    private static Parent abrirDinero(Parent raiz) {
        boton(raiz, "F8 Salidas").fire();
        raiz.applyCss();
        raiz.layout();
        return (Parent) ((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().get(1);
    }

    private static void elegirProveedor(Parent raiz, long id) {
        navegar(raiz, "Proveedores");
        @SuppressWarnings("unchecked")
        javafx.scene.control.TableView<com.pos.core.model.Contacto> tabla =
                (javafx.scene.control.TableView<com.pos.core.model.Contacto>) raiz.lookup(".table-view");
        tabla.getSelectionModel().select(tabla.getItems().stream().filter(c -> c.id() == id).findFirst().orElseThrow());
    }

    private static Parent abrirCompra(Parent raiz, long proveedor) {
        elegirProveedor(raiz, proveedor);
        boton(raiz, "Registrar compra").fire();
        raiz.applyCss();
        raiz.layout();
        return (Parent) ((javafx.scene.layout.StackPane) raiz.lookup("#capas")).getChildren().get(1);
    }

    /** Cantidad, costo e importe de cada renglón de la compra, en orden. */
    private static List<TextField> camposDeCompra(Parent dialogo) {
        return ((Parent) dialogo.lookup(".rejilla-compra")).getChildrenUnmodifiable().stream()
                .filter(TextField.class::isInstance).map(TextField.class::cast).toList();
    }

    private static javafx.scene.control.ToggleButton chip(Parent zona, String texto) {
        return zona.lookupAll(".chip").stream().filter(javafx.scene.control.ToggleButton.class::isInstance)
                .map(n -> (javafx.scene.control.ToggleButton) n).filter(b -> texto.equals(b.getText())).findFirst().orElseThrow();
    }

    private static javafx.scene.control.ToggleButton chipOPestana(Parent zona, String texto) {
        return zona.lookupAll(".toggle-button").stream().map(n -> (javafx.scene.control.ToggleButton) n)
                .filter(b -> texto.equals(b.getText())).findFirst().orElseThrow();
    }

    /** Carga la vista en el hilo de JavaFX, aplica el tema, valida el CSS y guarda un PNG. */
    /** El menú del jefe se lee completo, con su tecla, en cualquier pantalla y tamaño de letra. */
    private static void menuCompleto(Parent raiz) {
        for (Node n : raiz.lookupAll(".nav-item")) {
            var b = (javafx.scene.control.ToggleButton) n;
            if (aLaVista(b)) {
                assertTrue(b.getWidth() + 0.5 >= b.prefWidth(-1), "Menú recortado: «" + b.getText() + "» " + b.getWidth()
                        + " < " + b.prefWidth(-1));
            }
        }
    }

    private static void capturar(Vista vista, Apariencia apariencia, String nombre) throws Exception {
        capturar(vista, apariencia, nombre, raiz -> { });
    }

    private static void capturar(Vista vista, Apariencia apariencia, String nombre, Consumer<Parent> accion)
            throws Exception {
        capturar(vista, apariencia, nombre, accion, 1280, 800);
    }

    private static void capturar(Vista vista, Apariencia apariencia, String nombre, Consumer<Parent> accion,
                                 int ancho, int alto) throws Exception {
        CompletableFuture<WritableImage> imagen = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                CssParser.errorsProperty().clear();
                Parent raiz = Navegador.cargar(vista);
                Scene escena = new Scene(raiz, ancho, alto);
                GestorTema.aplicar(escena, apariencia);
                raiz.applyCss();
                raiz.layout();
                accion.accept(raiz);
                // La captura va en el siguiente turno de JavaFX: así ya corrió lo que la acción
                // dejó encolado (p. ej. desplazar la vista hasta un aviso)
                Platform.runLater(() -> {
                    try {
                        raiz.applyCss();
                        raiz.layout();
                        assertEquals(List.of(), List.copyOf(CssParser.errorsProperty()), "Errores de CSS en " + vista);
                        menuCompleto(raiz);
                        Cifras.completas(raiz);
                        Anillos.completos(raiz);
                        imagen.complete(escena.snapshot(null));
                    } catch (Throwable t) {
                        imagen.completeExceptionally(t);
                    }
                });
            } catch (Throwable t) {
                imagen.completeExceptionally(t);
            }
        });
        guardarPng(imagen.get(15, TimeUnit.SECONDS), Path.of("target", "capturas", nombre + ".png"));
    }

    private static void guardarPng(WritableImage fx, Path destino) throws Exception {
        int w = (int) fx.getWidth();
        int h = (int) fx.getHeight();
        BufferedImage png = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader lector = fx.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                png.setRGB(x, y, lector.getArgb(x, y));
            }
        }
        assertTrue(ImageIO.write(png, "png", destino.toFile()));
    }
}
