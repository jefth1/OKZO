package com.pos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Usuario;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.service.ConfiguracionService.DatosConfiguracionInicial;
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
import javafx.scene.control.ToggleButton;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.css.CssParser;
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

    private static Usuario ana;
    private static Usuario jefe;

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

        Contenedor.inicializar(new ConexionBD(carpeta.resolve("vistas.db")));
        Contenedor.configuracion().completar(new DatosConfiguracionInicial("OKZO", "Don Beto",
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
    void login() throws Exception {
        Sesion.cerrar();
        capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "2-login");
        // Al tocar la tarjeta de Ana aparece su teclado de PIN; la del jefe pide contraseña
        capturar(Vista.LOGIN, Apariencia.PREDETERMINADA, "2b-login-pin-cajero",
                raiz -> ((ToggleButton) raiz.lookupAll(".tarjeta-usuario").iterator().next()).fire());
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

    /** Carga la vista en el hilo de JavaFX, aplica el tema, valida el CSS y guarda un PNG. */
    private static void capturar(Vista vista, Apariencia apariencia, String nombre) throws Exception {
        capturar(vista, apariencia, nombre, raiz -> { });
    }

    private static void capturar(Vista vista, Apariencia apariencia, String nombre, Consumer<Parent> accion)
            throws Exception {
        CompletableFuture<WritableImage> imagen = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                CssParser.errorsProperty().clear();
                Parent raiz = Navegador.cargar(vista);
                Scene escena = new Scene(raiz, 1280, 800);
                GestorTema.aplicar(escena, apariencia);
                raiz.applyCss();
                accion.accept(raiz);
                raiz.applyCss();
                raiz.layout();
                assertEquals(List.of(), List.copyOf(CssParser.errorsProperty()), "Errores de CSS en " + vista);
                imagen.complete(escena.snapshot(null));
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
