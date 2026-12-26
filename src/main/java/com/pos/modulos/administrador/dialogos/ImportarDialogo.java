package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.service.ImportacionService.Accion;
import com.pos.core.service.ImportacionService.Analisis;
import com.pos.core.service.ImportacionService.Renglon;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.SegundoPlano;
import com.pos.modulos.comun.Tablas;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Importar productos desde Excel o desde Abarrotes Punto de Venta (pdvdata.fdb): elegir el archivo y revisar la vista previa
 * renglón por renglón (qué pasará con cada uno) antes de importar. Se importa todo o nada: con un solo
 * renglón con error, «Importar» no se habilita y se explica qué corregir. La lectura y la importación corren
 * fuera del hilo de la pantalla; mientras tanto los botones se desactivan y se dice qué está pasando.
 */
public class ImportarDialogo extends Dialogo<Analisis> {

    private final Label avisoPlantilla = etiqueta(null);
    private final Label archivo = etiqueta("Aún no eliges un archivo.");
    private final Label resumen = etiqueta(null);
    private final Label detalleElegido = etiqueta(null);
    /** Cómo funciona: se oculta al ver la vista previa, para que la tabla tenga más alto en una pantalla chica. */
    private final Label ayuda = etiqueta("Elige un Excel o el archivo pdvdata.fdb de Abarrotes Punto de Venta. Antes "
            + "de guardar verás qué pasará con cada producto.\n"
            + "Excel: llena la plantilla. Lo que ya existe suma su cantidad como entrada y lo nuevo se da de alta.\n"
            + "Abarrotes Punto de Venta: cierra ese programa y copia el archivo. Pasan los productos que falten, con su "
            + "departamento, precio, costo y existencia. Los que ya tengas no cambian.");
    private final CheckBox existencias = new CheckBox("Traer también la existencia de cada producto");
    private final Label avisoArchivo = etiqueta(null);
    private final TableView<Renglon> tabla = Tablas.nueva("Elige un archivo para ver qué se importará.");
    private final VBox resultado;
    private final Button plantilla = new Button("Descargar plantilla");
    private final Button elegir = new Button("Elegir archivo…");
    private final Button cancelar;
    private final Button importar;
    private Path elegido;
    private Analisis vista;
    /** El renglón con error que ya explica el aviso rojo: no se repite abajo de la tabla. */
    private Renglon enElAviso;
    private boolean ocupado;

    public ImportarDialogo() {
        super("Importar productos");
        tarjeta.getStyleClass().add("dialogo-ancho"); // la columna «Qué pasará» necesita espacio
        ayuda.getStyleClass().add("texto-suave");
        plantilla.setOnAction(e -> descargarPlantilla());
        elegir.setOnAction(e -> elegir());
        archivo.setWrapText(false); // junto a los botones: el nombre del archivo no ocupa un renglón propio
        FlowPane acciones = new FlowPane(plantilla, elegir, archivo);
        acciones.setRowValignment(javafx.geometry.VPos.CENTER);
        acciones.getStyleClass().add("opciones");
        Controles.mostrarMensaje(avisoPlantilla, null);
        resumen.getStyleClass().add("cifra");

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fila", (Renglon r) -> Integer.toString(r.fila()), true), 3));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Producto", Renglon::nombre, false), 12));
        tabla.getColumns().add(Tablas.anchoMinimo(accion(), 6.6));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Qué pasará", Renglon::detalle, false), 20));
        tabla.getStyleClass().add("tabla-importacion");
        // El detalle completo del renglón elegido (en la tabla un texto largo se corta con «…»), si no está ya en el aviso
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, r) -> detalleElegido.setText(
                r == null || r == enElAviso ? ""
                : "Fila " + r.fila() + (r.nombre().isEmpty() ? "" : " · " + r.nombre()) + " · " + r.accion().etiqueta()
                + ": " + r.detalle()));

        // Resumen, filas y el detalle de la elegida juntos: lo que se va a importar siempre se ve junto a su estado
        existencias.setSelected(true);
        existencias.setOnAction(e -> analizar(null));
        Controles.mostrarMensaje(avisoArchivo, null);
        avisoArchivo.getStyleClass().add("texto-suave");
        verExistencias(false);
        resultado = new VBox(resumen, avisoArchivo, existencias, tabla, detalleElegido);
        resultado.getStyleClass().add("grupo");
        cuerpo.getChildren().addAll(ayuda, acciones, avisoPlantilla, resultado);
        cancelar = botonCancelar();
        importar = boton("Importar  F12", true, this::importar);
        importar.setDisable(true);
    }

    private void verExistencias(boolean ver) {
        existencias.setVisible(ver);
        existencias.setManaged(ver);
    }

    private static Label etiqueta(String texto) {
        Label l = new Label(texto);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    /** La acción en palabras; un error, además, en negritas y color de error (el texto basta para entenderlo). */
    private static TableColumn<Renglon, String> accion() {
        TableColumn<Renglon, String> col = Tablas.columna("Acción", (Renglon r) -> r.accion().etiqueta(), false);
        col.setCellFactory(x -> new TableCell<>() {
            @Override
            protected void updateItem(String texto, boolean vacio) {
                super.updateItem(texto, vacio);
                setText(vacio ? null : texto);
                getStyleClass().remove("diferencia-faltante");
                Renglon r = vacio || getTableRow() == null ? null : getTableRow().getItem();
                if (r != null && r.accion() == Accion.ERROR) {
                    getStyleClass().add("diferencia-faltante");
                }
            }
        });
        return col;
    }

    /** Mientras se lee o se importa: sin botones (ni Esc) para no lanzar dos cosas a la vez. */
    private void ocupar(boolean valor, String estado) {
        ocupado = valor;
        plantilla.setDisable(valor);
        elegir.setDisable(valor);
        existencias.setDisable(valor);
        cancelar.setDisable(valor);
        importar.setDisable(valor || vista == null || !vista.sePuedeImportar());
        if (estado != null) {
            resumen.setText(estado);
        }
    }

    @Override
    protected boolean cerrablePorEsc() {
        return !ocupado;
    }

    private void descargarPlantilla() {
        com.pos.core.util.LibroExcel.Destino destino = Archivos.guardarExcel(tabla, "Guardar plantilla de inventario",
                "OKZO plantilla de inventario.xlsx");
        if (destino == null) {
            return;
        }
        // Su aviso va junto al botón: no toca el archivo elegido ni los errores de su vista previa
        try {
            Path guardada = Contenedor.importacion().plantilla(destino);
            avisoPlantilla.getStyleClass().setAll("label", "texto-suave");
            Controles.mostrarMensaje(avisoPlantilla, "Plantilla guardada en " + guardada + ". Llénala y elígela con «Elegir archivo…».");
        } catch (ValidacionException e) {
            avisoPlantilla.getStyleClass().setAll("label", "mensaje-error");
            Controles.mostrarMensaje(avisoPlantilla, e.getMessage());
        } catch (UncheckedIOException e) {
            avisoPlantilla.getStyleClass().setAll("label", "mensaje-error");
            Controles.mostrarMensaje(avisoPlantilla, "No se pudo guardar la plantilla. Revisa que no esté abierta en Excel y que la carpeta exista.");
        }
    }

    private void elegir() {
        Path p = Archivos.abrirInventario(tabla, "Elegir de dónde importar");
        if (p != null) {
            elegido = p;
            analizar(null);
        }
    }

    /**
     * Lee el archivo elegido y muestra la vista previa (no guarda nada).
     *
     * @param motivo un aviso que debe quedar a la vista después (p. ej. por qué no se importó)
     */
    private void analizar(String motivo) {
        vista = null;
        tabla.getItems().clear();
        // Junto a los botones y en un renglón: un nombre muy largo se acorta (el completo va al pasar el ratón y, para
        // teclado y pantalla táctil, en el resumen de la vista previa)
        String nombre = elegido.getFileName().toString();
        archivo.setText("Archivo: " + (nombre.length() > 40
                ? nombre.substring(0, 24) + "…" + nombre.substring(nombre.length() - 14) : nombre));
        archivo.setTooltip(new javafx.scene.control.Tooltip(nombre));
        limpiarError();
        Controles.mostrarMensaje(avisoArchivo, null);
        ocupar(true, "Revisando el archivo…");
        Path archivoElegido = elegido;
        boolean conExistencias = existencias.isSelected();
        String sesion = com.pos.core.session.Sesion.id();
        SegundoPlano.ejecutar(() -> com.pos.core.service.Permisos.enSesion(sesion,
                () -> Contenedor.importacion().analizar(archivoElegido, conExistencias)), a -> {
            vista = a;
            ocupar(false, null);
            mostrarVista(motivo);
        }, e -> {
            ocupar(false, "");
            fallo(e, "No se pudo revisar el archivo. Vuelve a elegirlo para intentar de nuevo.");
        });
    }

    private void mostrarVista(String motivo) {
        ayuda.setVisible(false);
        ayuda.setManaged(false);
        tabla.getItems().setAll(vista.renglones());
        verExistencias(vista.deOtroPunto());
        String repetido = vista.repetido() == null ? "" : "Este mismo archivo ya se importó el " + vista.repetido() + ". ";
        Controles.mostrarMensaje(avisoArchivo, (repetido + vista.aviso()).isEmpty() ? null : repetido + vista.aviso());
        long errores = vista.cuantos(Accion.ERROR);
        String nombre = elegido.getFileName().toString();
        resumen.setText(textoResumen() + (nombre.length() > 40 ? "\nArchivo: " + nombre : ""));
        if (errores > 0) {
            // El primer error, con su fila y qué corregir, en el aviso fijo: se lee aunque la tabla quede abajo
            Renglon primero = vista.renglones().stream().filter(r -> r.accion() == Accion.ERROR).findFirst().orElseThrow();
            enElAviso = primero;
            error((motivo == null ? "" : motivo + " ")
                    + "Fila " + primero.fila() + (primero.nombre().isEmpty() ? "" : " · " + primero.nombre()) + ": "
                    + primero.detalle().replaceAll("[.]\\s*$", "") + (errores > 1 ? " (y " + (errores - 1) + " fila" + (errores > 2 ? "s" : "")
                    + " más con error)" : "") + ". Corrígelo en Excel y vuelve a elegir el archivo: no se importa nada "
                    + "mientras haya errores.");
            tabla.getSelectionModel().select(primero);
            Tablas.desplazarA(tabla, primero);
        } else if (!vista.sePuedeImportar()) {
            error(vista.deOtroPunto() ? "No hay nada que importar: todos sus productos ya están en OKZO."
                    : "El archivo no trae nada que importar (ningún producto nuevo ni cantidad que sumar).");
        } else if (motivo != null) {
            error(motivo + " Revisa la nueva vista previa y, si está bien, vuelve a importar.");
        }
        importar.setDisable(!vista.sePuedeImportar());
        (vista.sePuedeImportar() ? importar : elegir).requestFocus();
        // Lo que hay que leer (resumen y primer error) queda a la vista aunque la pantalla sea chica
        desplazarHasta(resultado);
    }

    private void importar() {
        if (vista == null || !vista.sePuedeImportar() || ocupado) {
            return;
        }
        Analisis aprobada = vista;
        Path archivoElegido = elegido;
        if (!confirmado(!aprobada.duplicaria() ? null : "Este archivo ya se importó el " + aprobada.repetido()
                + ": su mercancía se sumaría otra vez.", null)) {
            return;
        }
        limpiarError();
        ocupar(true, "Importando…");
        String sesion = com.pos.core.session.Sesion.id();
        SegundoPlano.ejecutar(() -> com.pos.core.service.Permisos.enSesion(sesion,
                () -> Contenedor.importacion().importar(archivoElegido, aprobada)), r -> {
            ocupar(false, null);
            aceptar(r);
        }, e -> {
            ocupar(false, null);
            resumen.setText(textoResumen()); // no se queda en «Importando…»: vuelven los conteos del lote
            if (e instanceof ValidacionException) {
                // El archivo o el inventario cambiaron: se vuelve a revisar para mostrar el estado de ahora
                analizar(e.getMessage());
            } else {
                fallo(e, "No se pudo importar; no se guardó nada. Intenta de nuevo; si sigue, reinicia la aplicación.");
            }
        });
    }

    private void fallo(RuntimeException e, String tecnico) {
        if (e instanceof ValidacionException) {
            error(e.getMessage());
        } else {
            e.printStackTrace(); // detalle técnico a la consola; al jefe, qué hacer
            error(tecnico);
        }
    }

    private String textoResumen() {
        if (vista == null) {
            return "";
        }
        return cuantos(vista.cuantos(Accion.NUEVO), "producto nuevo", "productos nuevos") + " · "
                + (vista.deOtroPunto() ? "" : cuantos(vista.cuantos(Accion.ENTRADA), "entrada", "entradas") + " · ")
                + cuantos(vista.cuantos(Accion.SIN_CAMBIO), "sin cambios", "sin cambios") + " · "
                + (vista.deOtroPunto() ? cuantos(vista.cuantos(Accion.OMITIDO), "no se importa", "no se importan") : cuantos(vista.cuantos(Accion.ERROR), "con error", "con error"));
    }

    private static String cuantos(long n, String uno, String varios) {
        return n + " " + (n == 1 ? uno : varios);
    }

    @Override
    protected Node enfoqueInicial() {
        return elegir;
    }

    /** Nombre sugerido para exportaciones: "OKZO productos 2026-12-01.xlsx". */
    public static String nombreSugerido(String que) {
        return "OKZO " + que + " " + LocalDate.now(Contenedor.reloj()) + ".xlsx";
    }
}
