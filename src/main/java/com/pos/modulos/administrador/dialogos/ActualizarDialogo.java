package com.pos.modulos.administrador.dialogos;

import com.pos.app.Actualizaciones;
import com.pos.core.actualizacion.Actualizador;
import com.pos.core.actualizacion.Actualizador.Preparada;
import com.pos.core.actualizacion.VersionDisponible;
import com.pos.core.service.ValidacionException;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.SegundoPlano;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Hay una versión nueva de OKZO: qué trae y el botón para instalarla. Descarga con OKZO abierto (se puede cancelar) y, ya
 * lista, OKZO se cierra, se instala y se vuelve a abrir solo.
 */
public class ActualizarDialogo extends Dialogo<Void> {

    private final VersionDisponible nueva;
    private final boolean sola = Actualizaciones.actualizador().instalacion().sePuedeActualizar();
    private final Label estado = texto("", false);
    private final ProgressBar barra = new ProgressBar(0);
    private final VBox avance = new VBox(estado, barra);
    private final BotonTecla salir;
    private final Button principal;
    private final AtomicBoolean cancelado = new AtomicBoolean();
    private boolean cerrando;

    public ActualizarDialogo(VersionDisponible nueva) {
        super("Actualizar OKZO a la versión " + nueva.version());
        this.nueva = nueva;
        tarjeta.getStyleClass().add("dialogo-ancho");
        cuerpo.getChildren().add(texto("Tienes la " + Actualizaciones.version() + ".", true));
        if (!nueva.novedades().isEmpty()) {
            VBox novedades = new VBox();
            novedades.getStyleClass().add("campo-formulario");
            Label t = new Label("Qué trae");
            t.getStyleClass().add("subtitulo");
            novedades.getChildren().add(t);
            nueva.novedades().forEach(n -> novedades.getChildren().add(texto("•  " + n, false)));
            cuerpo.getChildren().add(novedades);
        }
        cuerpo.getChildren().add(texto(sola
                ? "Se descargan " + Math.max(1, Math.round(nueva.tamano() / 1_000_000.0)) + " MB. Después OKZO se cierra, se "
                        + "actualiza y se vuelve a abrir solo; tarda un par de minutos. Una venta en pantalla queda en pausa y "
                        + "los datos de la tienda no se tocan." + pideClave()
                : "Esta copia de OKZO no se puede actualizar sola. Abre la página, descarga «" + nueva.archivo()
                        + "» e instálalo con OKZO cerrado. Los datos de la tienda se conservan.", true));
        barra.setMaxWidth(Double.MAX_VALUE);
        avance.getStyleClass().add("campo-formulario");
        ver(avance, false);
        cuerpo.getChildren().add(avance);
        salir = boton("Más tarde  Esc", false, this::cerrar);
        principal = sola ? boton("Actualizar ahora", true, this::actualizar)
                : boton("Abrir la página de descarga", true, Actualizaciones::abrirPaginaDeDescarga);
    }

    private static String pideClave() {
        return Actualizaciones.actualizador().instalacion().paquete() == com.pos.core.actualizacion.Paquete.LINUX_DEB
                ? " La computadora pedirá tu clave para instalar." : "";
    }

    private static Label texto(String contenido, boolean suave) {
        Label l = new Label(contenido);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        if (suave) {
            l.getStyleClass().add("texto-suave");
        }
        return l;
    }

    private static void ver(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private void actualizar() {
        limpiarError();
        principal.setDisable(true);
        salir.poner("Cancelar  Esc");
        estado.setText("Descargando…");
        barra.setProgress(0);
        ver(avance, true);
        Actualizador actualizador = Actualizaciones.actualizador();
        AtomicInteger ultimo = new AtomicInteger(-1);
        SegundoPlano.ejecutar(() -> actualizador.descargar(nueva, a -> {
            int porciento = (int) (a * 100);
            if (ultimo.getAndSet(porciento) != porciento) { // la pantalla solo se entera de cada punto
                Platform.runLater(() -> avanzar(porciento));
            }
        }, cancelado::get), this::instalar, this::fallar);
    }

    private void avanzar(int porciento) {
        barra.setProgress(porciento / 100.0);
        estado.setText(porciento < 100 ? "Descargando… " + porciento + " %" : "Preparando…");
    }

    private void instalar(Optional<Preparada> lista) {
        if (lista.isEmpty() || cancelado.get()) {
            return; // se canceló: el diálogo ya se cerró
        }
        cerrando = true;
        salir.setDisable(true);
        estado.setText("OKZO se va a cerrar para instalarse…");
        try {
            if (!Actualizaciones.instalarYCerrar(lista.get())) {
                fallar(new ValidacionException("OKZO no se puede cerrar todavía. Termina lo que está pendiente y vuelve a "
                        + "intentarlo; la descarga ya quedó lista."));
            }
        } catch (IOException | RuntimeException e) {
            fallar(e);
        }
    }

    private void fallar(Exception e) {
        cerrando = false;
        ver(avance, false);
        salir.setDisable(false);
        salir.poner("Más tarde  Esc");
        principal.setDisable(false);
        if (e instanceof ValidacionException) {
            error(e.getMessage());
        } else {
            e.printStackTrace(); // detalle técnico a la consola
            error("No se pudo instalar la versión nueva; OKZO sigue igual. Vuelve a intentarlo o descárgala de "
                    + "github.com/jefth1/OKZO.");
        }
    }

    @Override
    protected boolean cerrablePorEsc() {
        return !cerrando;
    }

    @Override
    protected void alCerrarPropio() {
        cancelado.set(true); // detiene la descarga en curso, si la hay
    }

    @Override
    protected Node enfoqueInicial() {
        return principal;
    }
}
