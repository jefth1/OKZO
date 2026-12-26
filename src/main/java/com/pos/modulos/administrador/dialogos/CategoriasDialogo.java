package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;

/** Las categorías: crear (Ctrl+N), renombrar (Enter), desactivar o reactivar. A un producto se le pone la suya al editarlo. */
public class CategoriasDialogo extends Dialogo<Void> {

    private final Runnable alCambiar;
    private final TableView<Categoria> tabla = Tablas.nueva(
            "Aún no hay categorías. Crea la primera con «Nueva categoría» (por ejemplo: Lácteos, Botanas).");
    private final BotonTecla renombrar = BotonTecla.de("Renombrar  Enter");
    private final BotonTecla estado = BotonTecla.de("Desactivar  Del");
    private final Label hecho = new Label();
    private final Map<Long, Integer> productos = new HashMap<>();

    /** @param alCambiar la lista de productos enseña sus nombres: corre con cada cambio */
    public CategoriasDialogo(Runnable alCambiar) {
        super("Categorías");
        this.alCambiar = alCambiar;
        tabla.getStyleClass().add("tabla-categorias");
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Categoría",
                (Categoria c) -> c.nombre() + (c.activa() ? "" : " (desactivada)"), false), 14));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Productos",
                c -> Integer.toString(productos.getOrDefault(c.id(), 0)), true), 6));
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                renombrar();
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && elegida() != null) {
                renombrar();
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());
        renombrar.setOnAction(e -> renombrar());
        estado.setOnAction(e -> cambiarEstado());
        FlowPane acciones = new FlowPane(renombrar, estado);
        acciones.getStyleClass().add("opciones");
        Controles.mostrarMensaje(hecho, null);
        hecho.getStyleClass().add("mensaje-aviso");
        hecho.setWrapText(true);
        cuerpo.getChildren().addAll(tabla, acciones, hecho);
        boton("Cerrar  Esc", false, this::cerrar);
        boton("Nueva categoría  Ctrl+N", true, this::nueva);
        cargar(null);
    }

    private Categoria elegida() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void cargar(Long elegir) {
        List<Categoria> lista = Contenedor.categorias().listar(true);
        productos.clear();
        lista.forEach(c -> productos.put(c.id(), Contenedor.categorias().productosActivos(c.id())));
        tabla.getItems().setAll(lista);
        lista.stream().filter(c -> elegir != null && c.id() == elegir).findFirst().or(() -> lista.stream().findFirst())
                .ifPresent(c -> tabla.getSelectionModel().select(c));
        actualizarBotones();
    }

    private void actualizarBotones() {
        Categoria c = elegida();
        renombrar.setDisable(c == null);
        estado.setDisable(c == null);
        estado.poner(c != null && !c.activa() ? "Reactivar" : "Desactivar  Del");
    }

    private void listo(Categoria c, String aviso) {
        intentar(() -> cargar(c.id()));
        Controles.mostrarMensaje(hecho, aviso);
        alCambiar.run();
    }

    private void nueva() {
        new CategoriaDialogo(null).mostrar(capas(), c -> listo(c, "Se creó «" + c.nombre() + "»."));
    }

    private void renombrar() {
        Categoria c = elegida();
        if (c != null) {
            new CategoriaDialogo(c).mostrar(capas(), r -> listo(r, "«" + c.nombre() + "» ahora se llama «" + r.nombre() + "»."));
        }
    }

    private void cambiarEstado() {
        Categoria c = elegida();
        if (!c.activa()) {
            intentar(() -> listo(Contenedor.categorias().cambiarActiva(c.id(), true), "«" + c.nombre() + "» está activa otra vez."));
            return;
        }
        int suyos = productos.getOrDefault(c.id(), 0);
        new ConfirmacionDialogo("¿Desactivar «" + c.nombre() + "»?", "Ya no se ofrecerá para otros productos."
                + (suyos == 0 ? "" : suyos == 1 ? " El que la tiene la conserva y se sigue vendiendo."
                        : " Los " + suyos + " que la tienen la conservan y se siguen vendiendo."), "Desactivar")
                .mostrar(capas(), ok -> intentar(() ->
                        listo(Contenedor.categorias().cambiarActiva(c.id(), false), "«" + c.nombre() + "» quedó desactivada.")));
    }

    @Override
    protected Node enfoqueInicial() {
        return tabla;
    }
}
