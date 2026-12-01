package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.VentaPausada;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;

/**
 * Ventas en pausa (F7): elegir una para reanudarla, o cancelarla con autorización del jefe.
 * Devuelve el id de la venta a reanudar (la pantalla pausa antes la venta actual si hace falta).
 */
public class PausadasDialogo extends Dialogo<Long> {

    private final ListView<VentaPausada> lista = new ListView<>();

    public PausadasDialogo() {
        super("Ventas en pausa");
        tarjeta.getStyleClass().add("dialogo-ancho");
        lista.getStyleClass().add("lista-corta");
        lista.setPlaceholder(new Label("No hay ventas en pausa."));
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(VentaPausada v, boolean vacio) {
                super.updateItem(v, vacio);
                setText(vacio || v == null ? null
                        : (v.nota().isBlank() ? "Sin nota" : v.nota()) + "   ·   " + v.creadaEn().substring(11, 16)
                        + "   ·   " + v.renglones().size() + (v.renglones().size() == 1 ? " producto" : " productos")
                        + "   ·   " + Dinero.formato(v.totalCentavos()));
            }
        });
        lista.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                reanudar();
            }
        });
        lista.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                reanudar();
            }
        });
        cuerpo.getChildren().add(lista);
        boton("Cancelar esta venta", false, this::cancelarVenta);
        botonCancelar();
        boton("Reanudar  Enter", true, this::reanudar);
    }

    @Override
    protected void alAbrir() {
        intentar(() -> {
            lista.getItems().setAll(Contenedor.ventas().pausadas());
            lista.getSelectionModel().selectFirst();
        });
    }

    private VentaPausada elegida() {
        VentaPausada v = lista.getSelectionModel().getSelectedItem();
        if (v == null) {
            error("Elige una venta de la lista.");
        }
        return v;
    }

    private void reanudar() {
        VentaPausada v = elegida();
        if (v != null) {
            aceptar(v.id());
        }
    }

    /** Cancelar una venta en pausa exige la contraseña del jefe (diálogo encima de este). */
    private void cancelarVenta() {
        VentaPausada v = elegida();
        if (v == null) {
            return;
        }
        new AutorizacionDialogo(Operacion.CANCELAR_PAUSADA, "Cancelar la venta en pausa de "
                + Dinero.formato(v.totalCentavos()) + (v.nota().isBlank() ? "" : " («" + v.nota() + "»)"))
                .mostrar(capas(), autorizacion -> intentar(() -> {
                    Contenedor.ventas().cancelarPausada(v.id(), autorizacion);
                    alAbrir();
                    lista.requestFocus();
                }));
    }

    @Override
    protected Node enfoqueInicial() {
        return lista;
    }
}
