package com.pos.modulos.administrador.secciones;

import com.pos.modulos.administrador.dialogos.ImportarDialogo;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.SegundoPlano;
import java.io.UncheckedIOException;
import com.pos.core.service.ExcelService;
import com.pos.core.service.Permisos;
import com.pos.core.util.LibroExcel.Destino;
import java.util.function.Function;
import java.util.function.IntFunction;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Base de las secciones del panel del jefe: título, botón para volver a Inicio (si navega con
 * tarjetas) y una línea de mensajes (error o confirmación) bajo el título.
 */
public abstract class VistaSeccion extends VBox {

    protected final PanelJefe panel;
    private final Label mensaje = new Label();

    protected VistaSeccion(PanelJefe panel, Seccion seccion) {
        this.panel = panel;
        getStyleClass().add("contenido-jefe");
        HBox cabecera = new HBox();
        cabecera.getStyleClass().add("fila");
        cabecera.setAlignment(Pos.CENTER_LEFT);
        if (panel.conTarjetas() && seccion != Seccion.INICIO) {
            Button volver = new Button("← Inicio");
            volver.setOnAction(e -> panel.irA(Seccion.INICIO));
            cabecera.getChildren().add(volver);
        }
        Label titulo = new Label(seccion.titulo());
        titulo.getStyleClass().add("titulo");
        cabecera.getChildren().add(titulo);
        mensaje.setWrapText(true);
        Controles.mostrarMensaje(mensaje, null);
        getChildren().addAll(cabecera, mensaje);
    }

    /** Se llama cada vez que la sección se muestra: vuelve a leer los datos. */
    public abstract void alMostrar();

    /** Control que recibe el foco al mostrar la sección. */
    public abstract Node enfoqueInicial();

    /** Dónde vuelve el foco al cerrarse un diálogo (por omisión, el inicial). */
    public Node enfoqueTrasDialogo() {
        return enfoqueInicial();
    }

    /** Atajos de teclado de la sección (solo sin diálogos abiertos). @return true si lo atendió */
    public boolean atajo(KeyEvent evento) {
        return false;
    }

    protected void error(String texto) {
        mensaje.getStyleClass().setAll("label", "mensaje-error");
        Controles.mostrarMensaje(mensaje, texto);
    }

    /** Confirmación de lo que se acaba de hacer ("Entrada registrada…"). */
    protected void aviso(String texto) {
        mensaje.getStyleClass().setAll("label", "mensaje-aviso");
        Controles.mostrarMensaje(mensaje, texto);
    }

    /**
     * Confirma lo que se guardó DESPUÉS de recargar la lista (si no, la recarga borraría el aviso). Si la
     * lista no se pudo actualizar, se dice que el cambio sí quedó guardado.
     */
    protected void confirmar(boolean listaAlDia, String texto) {
        if (listaAlDia) {
            aviso(texto);
        } else {
            error(texto + " Se guardó, pero no se pudo actualizar la lista: vuelve a abrir la sección.");
        }
    }

    protected void limpiarMensaje() {
        Controles.mostrarMensaje(mensaje, null);
    }

    /**
     * Exportar a Excel: pide dónde guardar y avisa dónde quedó. Si el jefe cancela, no pasa nada.
     *
     * @param que     qué se exporta, para el nombre sugerido ("productos" → "OKZO productos 2026-12-01.xlsx")
     * @param accion  escribe el archivo (con lo que el jefe veía al pulsar, ya capturado por quien llama)
     * @param texto   el aviso de éxito según cuántos renglones llevó
     */
    protected void exportar(String que, Function<Destino, ExcelService.Exportacion> accion, IntFunction<String> texto) {
        Destino destino = Archivos.guardarExcel(this, "Guardar como Excel", ImportarDialogo.nombreSugerido(que));
        if (destino == null) {
            return;
        }
        aviso("Exportando " + que + "…");
        // Fuera del hilo de la pantalla (la ventana sigue respondiendo), ligado a ESTA sesión
        String sesion = com.pos.core.session.Sesion.id();
        SegundoPlano.ejecutar(() -> Permisos.enSesion(sesion, () -> accion.apply(destino)), hecha -> resultado(
                texto.apply(hecha.registros()) + " Guardado en " + hecha.archivo() + "." + (hecha.constanciaCompleta() ? ""
                        : " Ojo: no se pudo anotar el final en la bitácora (sí quedó anotado el inicio)."), false), e -> {
            if (e instanceof ValidacionException) {
                resultado(e.getMessage(), true);
            } else if (e instanceof UncheckedIOException) {
                e.printStackTrace();
                resultado("No se pudo guardar el archivo. Revisa que no esté abierto en Excel y que la carpeta exista.", true);
            } else {
                e.printStackTrace();
                resultado("No se pudo exportar. Intenta de nuevo; si sigue, reinicia la aplicación.", true);
            }
        });
    }

    /** Resultado de un trabajo en segundo plano que terminó cuando el jefe estaba en otra sección. */
    private String pendiente;
    private boolean pendienteEsError;

    private void resultado(String texto, boolean esError) {
        if (getScene() == null) {
            // La sección no se ve: se guarda para mostrarlo al volver (alMostrar borraría el aviso)
            pendiente = texto;
            pendienteEsError = esError;
        } else if (esError) {
            error(texto);
        } else {
            aviso(texto);
        }
    }

    /** El panel lo llama después de {@link #alMostrar()}: muestra el resultado que llegó mientras no se veía. */
    public void mostrarPendiente() {
        if (pendiente != null) {
            if (pendienteEsError) {
                error(pendiente);
            } else {
                aviso(pendiente);
            }
            pendiente = null;
        }
    }

    /** Ejecuta y muestra el error de negocio, si lo hay. @return true si salió bien */
    protected boolean intentar(Runnable accion) {
        try {
            limpiarMensaje();
            accion.run();
            return true;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return false;
        } catch (RuntimeException e) {
            // Falla técnica (p. ej. la base de datos): detalle a la consola, mensaje claro en pantalla.
            // Si venía de recargar tras guardar, confirmar() aclara que el cambio sí se guardó.
            e.printStackTrace();
            error("No se pudo completar. Intenta de nuevo; si sigue, reinicia la aplicación.");
            return false;
        }
    }
}
