package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Paquete;
import com.pos.core.model.Producto;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;

/** Los paquetes en que se vende un producto: el six, la caja, la cajetilla. Cada cambio se guarda en el acto. */
public class PaquetesDialogo extends Dialogo<Void> {

    private final Producto producto;
    private final boolean veCostos;
    private final TableView<Paquete> tabla = Tablas.nueva("Por ahora solo se vende por pieza. Agrega el six, la caja o "
            + "el paquete con «Agregar paquete».");
    private final Label hecho = new Label();
    private final Button agregar;
    private final Button editar = BotonTecla.de("Editar  Enter");
    private final Button quitar = BotonTecla.de("Quitar  Del");

    public PaquetesDialogo(Producto producto, boolean veCostos) {
        super("Paquetes de " + producto.nombre());
        this.producto = producto;
        this.veCostos = veCostos;
        tarjeta.getStyleClass().add("dialogo-ancho");
        Label explicacion = new Label("La pieza se vende a " + Dinero.formato(producto.precioCentavos()) + ". Al vender un "
                + "paquete, sus piezas salen de la misma existencia (hoy hay " + producto.unidad().formato(producto.existencia())
                + "): no se cuenta aparte.");
        explicacion.setWrapText(true);
        explicacion.getStyleClass().add("texto-suave");
        tabla.getStyleClass().add("lista-corta");
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Paquete", Paquete::nombre, false), 10));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Piezas", (Paquete p) -> Integer.toString(p.piezas()), true), 5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Precio",
                (Paquete p) -> Dinero.formato(p.precioCentavos()), true), 7));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Sale cada pieza en",
                (Paquete p) -> Dinero.formato(PaqueteDialogo.porPieza(p.precioCentavos(), p.piezas())), true), 10));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Código",
                (Paquete p) -> p.codigoBarras() == null ? "—" : p.codigoBarras(), false), 9));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && elegido() != null) {
                e.consume();
                abrir(elegido());
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && elegido() != null) {
                abrir(elegido());
            }
        });
        editar.setOnAction(e -> abrir(elegido()));
        quitar.setOnAction(e -> quitar());
        FlowPane acciones = new FlowPane(editar, quitar);
        acciones.getStyleClass().add("opciones");
        Controles.mostrarMensaje(hecho, null);
        hecho.getStyleClass().add("mensaje-aviso");
        hecho.setWrapText(true);
        cuerpo.getChildren().addAll(explicacion, tabla, acciones, hecho);
        boton("Cerrar  Esc", false, this::cerrar);
        agregar = boton("Agregar paquete  Ctrl+N", true, () -> abrir(null));
        agregar.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                abrir(null);
            }
        });
        cargar();
    }

    private Paquete elegido() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void cargar() {
        tabla.getItems().setAll(Contenedor.paquetes().de(producto.id()));
        tabla.getSelectionModel().selectFirst();
        actualizarBotones();
    }

    private void actualizarBotones() {
        editar.setDisable(elegido() == null);
        quitar.setDisable(elegido() == null);
    }

    private void abrir(Paquete p) {
        limpiarError();
        new PaqueteDialogo(producto, p, veCostos).mostrar(capas(), guardado -> {
            intentar(this::cargar);
            Controles.mostrarMensaje(hecho, "Listo: Caja ya vende «" + guardado.nombre() + "» a "
                    + Dinero.formato(guardado.precioCentavos()) + ".");
        });
    }

    private void quitar() {
        Paquete p = elegido();
        new ConfirmacionDialogo("¿Quitar «" + p.nombre() + "»?", "Caja ya no lo venderá así, ni por su código. La pieza se "
                + "sigue vendiendo y lo ya vendido no cambia.", "Quitar").mostrar(capas(), ok -> intentar(() -> {
                    Contenedor.paquetes().quitar(p);
                    cargar();
                    Controles.mostrarMensaje(hecho, "«" + p.nombre() + "» ya no se vende.");
                }));
    }

    @Override
    protected Node enfoqueInicial() {
        return tabla.getItems().isEmpty() ? agregar : tabla;
    }
}
