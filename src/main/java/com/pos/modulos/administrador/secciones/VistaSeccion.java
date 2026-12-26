package com.pos.modulos.administrador.secciones;

import com.pos.core.service.ExcelService;
import com.pos.core.service.Permisos;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.LibroExcel.Destino;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.ImportarDialogo;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Desglose;
import com.pos.modulos.comun.SegundoPlano;
import java.io.UncheckedIOException;
import java.util.function.Function;
import java.util.function.IntFunction;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Base de las secciones del panel del jefe: título, botón para volver a Inicio (si navega con
 * tarjetas) y una línea de mensajes (error o confirmación) bajo el título.
 */
public abstract class VistaSeccion extends VBox {

    protected final PanelJefe panel;
    private final Label mensaje = new Label();
    /** Despliega lo secundario de la sección; siempre arriba a la derecha. */
    protected final Desglose verMas;
    /** ¿Es el jefe? Un cajero ve la sección con lo que el jefe le permite (el panel se arma de nuevo cada vez). */
    protected final boolean jefe = com.pos.core.session.Sesion.usuario().esJefe();
    private final java.util.Set<com.pos.core.model.Permiso> permisos = com.pos.app.Contenedor.permisos().deLaSesion();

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
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        verMas = new Desglose(seccion.name()).conTecla();
        mostrarSi(verMas, false); // aparece si la sección tiene algo secundario
        cabecera.getChildren().addAll(titulo, espacio, verMas);
        mensaje.setWrapText(true);
        Controles.mostrarMensaje(mensaje, null);
        getChildren().addAll(cabecera, mensaje);
        // Al volver a la pantalla, lo que terminó mientras tanto (después de la recarga de alMostrar)
        sceneProperty().addListener((o, antes, ahora) -> {
            if (ahora != null && !pendientes.isEmpty()) {
                javafx.application.Platform.runLater(this::mostrarPendientes);
            }
        });
    }

    /** ¿Puede hacer eso quien mira? (La pantalla solo lo ofrece; el servicio lo vuelve a exigir.) */
    protected boolean puede(com.pos.core.model.Permiso permiso) {
        return jefe || permisos.contains(permiso);
    }

    /** El jefe y quien puede cambiar precios y costos ven los costos. */
    protected boolean veCostos() {
        return puede(com.pos.core.model.Permiso.PRECIOS_Y_COSTOS);
    }

    /** Esto solo se ve con «Ver más». Llamar después de ocultar lo que no permite el jefe. */
    protected void secundario(Node... nodos) {
        mostrarSi(verMas, true);
        verMas.nodos(nodos);
    }

    /** Columnas que solo se ven con «Ver más». */
    protected void secundarias(javafx.scene.control.TableColumn<?, ?>... columnas) {
        mostrarSi(verMas, true);
        verMas.columnas(columnas);
    }

    /** Muestra u oculta un control sin dejar su hueco. */
    protected static void mostrarSi(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    /** Se llama cada vez que la sección se muestra: vuelve a leer los datos. */
    public abstract void alMostrar();

    /**
     * El jefe vuelve de la caja a esta sección, que siguió en pantalla tal como la dejó. Por omisión se vuelve a
     * leer todo; una sección con campos que el jefe edita a mano lo cambia para no pisar lo que escribió.
     */
    public void alVolver() {
        alMostrar();
    }

    /** Control que recibe el foco al mostrar la sección. */
    public abstract Node enfoqueInicial();

    /** Dónde vuelve el foco al cerrarse un diálogo (por omisión, el inicial). */
    public Node enfoqueTrasDialogo() {
        return enfoqueInicial();
    }

    /** Su tecla (F9) despliega o recoge lo secundario. @return false si la sección no tiene nada más que enseñar */
    public final boolean alternarVerMas() {
        if (verMas.isVisible()) {
            verMas.fire();
        }
        return verMas.isVisible();
    }

    /**
     * La tecla dibujada en un botón de la sección siempre funciona (sin diálogos abiertos), también con «Ver más» recogido.
     * Aquí, las que llevan Ctrl: Enter y Supr son de la lista. @return true si lo atendió
     */
    public final boolean atajo(KeyEvent e) {
        return e.isShortcutDown() && BotonTecla.presionar(this, e, verMas::guarda);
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

    /** Resultados de trabajos en segundo plano que terminaron cuando la sección no se veía (todos, en orden). */
    private final java.util.List<String> pendientes = new java.util.ArrayList<>();
    private boolean pendienteConError;

    /**
     * Todo resultado pasa por la misma cola: si la sección se ve y no hay nada pendiente, se muestra en el acto; si
     * no, se encola y se muestra el lote completo (nunca uno nuevo tapa a uno pendiente ni al revés).
     */
    protected void resultado(String texto, boolean esError) {
        if (getScene() != null && pendientes.isEmpty()) {
            if (esError) {
                error(texto);
            } else {
                aviso(texto);
            }
            return;
        }
        pendientes.add(texto);
        pendienteConError |= esError;
        if (getScene() != null) {
            javafx.application.Platform.runLater(this::mostrarPendientes);
        }
    }

    /**
     * Muestra los resultados que llegaron mientras no se veía. Corre solo cada vez que la sección vuelve a la
     * pantalla (otra sección o al regresar de Apariencia), después de que {@code alMostrar} recargue.
     */
    private void mostrarPendientes() {
        if (!pendientes.isEmpty() && getScene() != null) {
            String texto = String.join(" · ", pendientes);
            if (pendienteConError) {
                error(texto);
            } else {
                aviso(texto);
            }
            pendientes.clear();
            pendienteConError = false;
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
