package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Producto;
import com.pos.core.service.InventarioService;
import com.pos.core.service.ValidacionException;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.Elegible;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Llegó mercancía de un producto: cantidad, costo por unidad (actualiza el costo), proveedor y nota. */
public class EntradaDialogo extends Dialogo<CambioExistencia> {

    private final Producto producto;
    private final TextField cantidad = new TextField();
    private final TextField costo = new TextField();
    private final ComboBox<Elegible> proveedor = new ComboBox<>();
    private final TextField nota = new TextField();
    private final Label queda = new Label();

    public EntradaDialogo(Producto producto, List<Proveedor> proveedores) {
        super("Entrada de mercancía");
        this.producto = producto;
        Label que = new Label(producto.nombre() + " · existencia actual: " + producto.unidad().formato(producto.existencia()));
        que.getStyleClass().add("subtitulo");
        que.setWrapText(true);

        cantidad.setPromptText(Campos.ejemploCantidad(producto.unidad()));
        costo.setPromptText("Opcional");
        if (producto.costoCentavos() > 0) {
            costo.setText(Campos.montoParaEditar(producto.costoCentavos()));
        }
        nota.setPromptText("Por ejemplo: factura 1234 (opcional)");
        nota.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= InventarioService.MAX_NOTA ? c : null));
        proveedor.getItems().add(new Elegible(null, "Sin proveedor"));
        proveedores.forEach(p -> proveedor.getItems().add(new Elegible(p.id(), p.nombre())));
        proveedor.setMaxWidth(Double.MAX_VALUE);
        proveedor.getSelectionModel().select(proveedor.getItems().stream()
                .filter(e -> e.id() != null && e.id().equals(producto.proveedorId())).findFirst().orElse(proveedor.getItems().get(0)));
        queda.getStyleClass().add("texto-suave");
        cantidad.textProperty().addListener((o, a, n) -> actualizarQueda());
        actualizarQueda();

        for (TextField campo : List.of(cantidad, costo, nota)) {
            campo.setOnAction(e -> guardar());
        }
        cuerpo.getChildren().addAll(que,
                Campos.campo("Cantidad que llegó", cantidad, queda),
                Campos.campo("Costo por " + (producto.esGranel() ? "kilo" : "pieza"), costo,
                        new Label("Si cambia, pasa a ser el costo del producto.")),
                Campos.campo("Proveedor", proveedor),
                Campos.campo("Nota", nota));
        botonCancelar();
        boton("Registrar entrada  Enter", true, this::guardar);
    }

    private void actualizarQueda() {
        try {
            long c = producto.unidad().leer(cantidad.getText());
            queda.setText("Quedará en " + producto.unidad().formato(producto.existencia() + c) + ".");
        } catch (IllegalArgumentException e) {
            queda.setText(" ");
        }
    }

    private void guardar() {
        try {
            limpiarError();
            long c = Campos.leerCantidad(cantidad, producto.unidad(), "la cantidad que llegó");
            Long costoCentavos = costo.getText().isBlank() ? null : Campos.leerMonto(costo, "el costo", null);
            aceptar(Contenedor.inventario().entrada(producto.id(), c, costoCentavos, proveedor.getValue().id(),
                    nota.getText()));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return cantidad;
    }
}
