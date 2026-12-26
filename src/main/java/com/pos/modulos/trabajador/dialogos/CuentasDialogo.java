package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.util.Dinero;
import com.pos.core.util.Textos;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Clientes con fiado. En Caja (F2) se abre la cuenta del elegido para ver qué debe y recibir abonos; al cobrar, se elige
 * a quién se le fía. Se escribe parte del nombre, flechas para elegir y Enter.
 */
public class CuentasDialogo extends Dialogo<Cuenta> {

    private final boolean paraFiar;
    private final TextField texto = new TextField();
    private final ListView<Cuenta> lista = new ListView<>();
    private final Label resumen = new Label();
    private List<Cuenta> cuentas = List.of();

    /** @param paraFiar true = entrega el cliente elegido (solo a quienes se les fía); false = abre su cuenta */
    public CuentasDialogo(boolean paraFiar) {
        this(paraFiar, null);
    }

    /** Desde Caja. @param irASusDatos para el jefe: pasar a dar de alta y editar clientes; null si no se ofrece */
    public CuentasDialogo(Runnable irASusDatos) {
        this(false, irASusDatos);
    }

    private CuentasDialogo(boolean paraFiar, Runnable irASusDatos) {
        super(paraFiar ? "¿A quién se le fía?" : "Clientes");
        this.paraFiar = paraFiar;
        tarjeta.getStyleClass().add("dialogo-ancho");
        texto.setPromptText("Escribe el nombre del cliente");
        texto.textProperty().addListener((o, a, n) -> filtrar());
        texto.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN && !lista.getItems().isEmpty()) {
                lista.requestFocus();
                e.consume();
            }
        });
        texto.setOnAction(e -> elegir());
        lista.getStyleClass().add("lista-corta");
        lista.setCellFactory(l -> new ListCell<>() {
            {
                setOnMouseClicked(e -> {
                    if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && getItem() != null) {
                        elegir();
                    }
                });
            }

            @Override
            protected void updateItem(Cuenta c, boolean vacio) {
                super.updateItem(c, vacio);
                setText(null);
                setGraphic(vacio || c == null ? null : renglon(c));
            }
        });
        Tablas.escribirBusca(lista, texto);
        lista.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                elegir();
            }
        });
        Label vacia = new Label(paraFiar ? "El jefe todavía no autoriza fiarle a nadie. Lo hace en su panel, en Clientes."
                : "Nadie debe, y todavía no se le fía a nadie. El jefe lo autoriza en su panel, en Clientes.");
        vacia.setWrapText(true);
        vacia.getStyleClass().add("estado-vacio");
        lista.setPlaceholder(vacia);
        resumen.getStyleClass().add("texto-suave");
        cuerpo.getChildren().addAll(texto, lista, resumen);
        if (irASusDatos != null) {
            boton("Alta y datos  F2", false, () -> {
                cerrar();
                irASusDatos.run();
            });
        }
        boton(paraFiar ? "Cancelar  Esc" : "Cerrar  Esc", false, this::cerrar);
        boton(paraFiar ? "Elegir  Enter" : "Ver su cuenta  Enter", true, this::elegir);
        cargar();
    }

    private static HBox renglon(Cuenta c) {
        Label nombre = new Label(c.nombre());
        Label debe = new Label(c.debeCentavos() == 0 ? "No debe" : "Debe " + Dinero.formato(c.debeCentavos()));
        debe.getStyleClass().add("cifra");
        Label puede = new Label(!c.sePuedeFiar() ? "Ya no se le fía" : c.limiteCentavos() == null ? "Sin límite"
                : "Se le puede fiar " + Dinero.formato(c.disponibleCentavos()));
        puede.getStyleClass().add("texto-suave");
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        VBox cifras = new VBox(debe, puede);
        cifras.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        HBox fila = new HBox(nombre, espacio, cifras);
        fila.getStyleClass().add("fila");
        return fila;
    }

    private void cargar() {
        cuentas = Contenedor.fiado().cuentas().stream().filter(c -> !paraFiar || c.sePuedeFiar()).toList();
        long deben = cuentas.stream().mapToLong(Cuenta::debeCentavos).sum();
        long cuantos = cuentas.stream().filter(c -> c.debeCentavos() > 0).count();
        resumen.setText(paraFiar || cuantos == 0 ? "" : "Deben " + Dinero.formato(deben) + " entre " + cuantos
                + (cuantos == 1 ? " cliente." : " clientes."));
        filtrar();
    }

    private void filtrar() {
        Cuenta antes = lista.getSelectionModel().getSelectedItem();
        String buscado = Textos.normalizar(texto.getText());
        lista.getItems().setAll(cuentas.stream().filter(c -> Textos.contiene(c.nombre(), buscado)
                || Textos.contiene(c.telefono(), buscado)).toList());
        lista.getSelectionModel().selectFirst();
        if (antes != null) {
            lista.getItems().stream().filter(c -> c.clienteId() == antes.clienteId()).findFirst()
                    .ifPresent(lista.getSelectionModel()::select);
        }
        if (!cuentas.isEmpty()) {
            ((Label) lista.getPlaceholder()).setText("Ningún cliente con fiado se llama así. El jefe lo autoriza en su "
                    + "panel, en Clientes.");
        }
    }

    private void elegir() {
        Cuenta c = lista.getSelectionModel().getSelectedItem();
        if (c == null) {
            error("Elige un cliente de la lista.");
        } else if (paraFiar) {
            aceptar(c);
        } else {
            intentar(() -> new CuentaDialogo(c.clienteId()).alCerrar(() -> intentar(this::cargar))
                    .mostrar(capas(), nada -> { }));
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return texto;
    }
}
