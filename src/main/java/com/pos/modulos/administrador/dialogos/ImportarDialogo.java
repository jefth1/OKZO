package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.service.ImportacionService.Accion;
import com.pos.core.service.ImportacionService.Analisis;
import com.pos.core.service.ImportacionService.Renglon;
import com.pos.core.service.ValidacionException;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;

/**
 * Importar inventario desde Excel: descargar la plantilla, elegir el archivo y revisar la vista previa
 * renglón por renglón (qué pasará con cada uno) antes de importar. Se importa todo o nada: con un solo
 * renglón con error, el botón «Importar» no se habilita y se explica qué corregir.
 */
public class ImportarDialogo extends Dialogo<Analisis> {

    private final Label archivo = new Label("Aún no eliges un archivo.");
    private final Label resumen = new Label();
    private final TableView<Renglon> tabla = Tablas.nueva("Elige un archivo para ver qué se importará.");
    private final Label detalleElegido = new Label();
    private final Button importar;
    private Path elegido;
    private Analisis vista;

    public ImportarDialogo() {
        super("Importar inventario desde Excel");
        tarjeta.getStyleClass().add("dialogo-ancho"); // la columna «Qué pasará» necesita espacio
        Label ayuda = new Label("Llena la plantilla (un producto por renglón) y elígela. Antes de guardar verás qué "
                + "pasará con cada renglón: los productos que ya existen suman su cantidad como entrada; los nuevos se dan de alta.");
        ayuda.setWrapText(true);
        ayuda.setMinHeight(Region.USE_PREF_SIZE);
        ayuda.getStyleClass().add("texto-suave");
        Button plantilla = new Button("Descargar plantilla");
        plantilla.setOnAction(e -> descargarPlantilla());
        Button elegir = new Button("Elegir archivo…");
        elegir.setOnAction(e -> elegir());
        FlowPane acciones = new FlowPane(plantilla, elegir);
        acciones.getStyleClass().add("opciones");
        archivo.setWrapText(true);
        resumen.setWrapText(true);
        resumen.setMinHeight(Region.USE_PREF_SIZE);
        resumen.getStyleClass().add("cifra");

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fila", (Renglon r) -> Integer.toString(r.fila()), true), 4));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Producto", Renglon::nombre, false), 12));
        tabla.getColumns().add(Tablas.anchoMinimo(accion(), 9));
        TableColumn<Renglon, String> detalle = Tablas.columna("Qué pasará", Renglon::detalle, false);
        tabla.getColumns().add(Tablas.anchoMinimo(detalle, 22));
        tabla.setPrefHeight(260);

        // El detalle completo del renglón elegido (en la tabla un texto largo se corta con «…»)
        detalleElegido.setWrapText(true);
        detalleElegido.setMinHeight(Region.USE_PREF_SIZE);
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, r) -> detalleElegido.setText(r == null ? ""
                : "Fila " + r.fila() + " · " + r.accion().etiqueta() + ": " + r.detalle()));
        cuerpo.getChildren().addAll(ayuda, acciones, archivo, resumen, detalleElegido, tabla);
        botonCancelar();
        importar = boton("Importar", true, this::importar);
        importar.setDisable(true);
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

    private void descargarPlantilla() {
        Path destino = Archivos.guardarExcel(tabla, "Guardar plantilla de inventario", "OKZO plantilla de inventario.xlsx");
        if (destino == null) {
            return;
        }
        try {
            limpiarError();
            Contenedor.importacion().plantilla(destino);
            archivo.setText("Plantilla guardada en " + destino + ". Llénala y elígela con «Elegir archivo…».");
        } catch (ValidacionException e) {
            error(e.getMessage());
        } catch (UncheckedIOException e) {
            error("No se pudo guardar la plantilla. Revisa que no esté abierta en Excel y que la carpeta exista.");
        }
    }

    private void elegir() {
        Path p = Archivos.abrirExcel(tabla, "Elegir archivo de inventario");
        if (p != null) {
            elegido = p;
            analizar();
        }
    }

    /** Lee el archivo elegido y muestra la vista previa (no guarda nada). */
    private void analizar() {
        vista = null;
        importar.setDisable(true);
        tabla.getItems().clear();
        resumen.setText("");
        archivo.setText("Archivo: " + elegido.getFileName());
        try {
            limpiarError();
            vista = Contenedor.importacion().analizar(elegido);
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        }
        tabla.getItems().setAll(vista.renglones());
        long errores = vista.cuantos(Accion.ERROR);
        resumen.setText(cuantos(vista.cuantos(Accion.NUEVO), "producto nuevo", "productos nuevos") + " · "
                + cuantos(vista.cuantos(Accion.ENTRADA), "entrada", "entradas") + " · "
                + cuantos(vista.cuantos(Accion.SIN_CAMBIO), "sin cambios", "sin cambios") + " · "
                + cuantos(errores, "con error", "con error"));
        if (errores > 0) {
            error("Corrige en el archivo los renglones con error (columna «Qué pasará») y vuelve a elegirlo. "
                    + "No se importa nada mientras haya errores.");
            vista.renglones().stream().filter(r -> r.accion() == Accion.ERROR).findFirst().ifPresent(r -> {
                tabla.getSelectionModel().select(r);
                Tablas.desplazarA(tabla, r);
            });
        } else if (!vista.sePuedeImportar()) {
            error("El archivo no trae nada que importar (ningún producto nuevo ni cantidad que sumar).");
        }
        importar.setDisable(!vista.sePuedeImportar());
    }

    private void importar() {
        if (vista == null || !vista.sePuedeImportar()) {
            return;
        }
        try {
            limpiarError();
            aceptar(Contenedor.importacion().importar(elegido, vista.huella()));
        } catch (ValidacionException e) {
            // El archivo o el inventario cambiaron: se vuelve a revisar para mostrar el estado de ahora
            String motivo = e.getMessage();
            analizar();
            error(motivo);
        }
    }

    private static String cuantos(long n, String uno, String varios) {
        return n + " " + (n == 1 ? uno : varios);
    }

    @Override
    protected Node enfoqueInicial() {
        return importar.isDisabled() ? cuerpo.getChildren().get(1) : importar;
    }

    /** Nombre sugerido para exportaciones: "OKZO productos 2026-12-01.xlsx". */
    public static String nombreSugerido(String que) {
        return "OKZO " + que + " " + LocalDate.now() + ".xlsx";
    }
}
