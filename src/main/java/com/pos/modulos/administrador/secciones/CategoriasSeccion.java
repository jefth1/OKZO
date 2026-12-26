package com.pos.modulos.administrador.secciones;

import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.Categoria;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.CategoriaDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
import java.util.HashMap;
import java.util.Map;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Categorías: crear (Ctrl+N), renombrar (Enter o doble clic), desactivar o reactivar. */
public class CategoriasSeccion extends VistaSeccion {

    private final CheckBox desactivadas = new CheckBox("Ver desactivadas");
    private final TableView<Categoria> tabla = Tablas.nueva(
            "Aún no hay categorías. Crea la primera con «Nueva categoría» (por ejemplo: Lácteos, Botanas).");
    private final Button renombrar = Botones.conTecla("Renombrar  Enter");
    private final Button estado = new Button("Desactivar");
    private final Button nueva = Botones.conTecla("Nueva categoría  Ctrl+N");
    private final Map<Long, Integer> productos = new HashMap<>();

    public CategoriasSeccion(PanelJefe panel) {
        super(panel, Seccion.CATEGORIAS);
        nueva.getStyleClass().add("primario");
        nueva.setOnAction(e -> nueva());
        renombrar.setOnAction(e -> renombrar());
        estado.setOnAction(e -> cambiarEstado());
        desactivadas.setOnAction(e -> recargar());

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Categoría",
                (Categoria c) -> c.nombre() + (c.activa() ? "" : " (desactivada)"), false), 14));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Productos activos",
                c -> Integer.toString(productos.getOrDefault(c.id(), 0)), true), 9.5));
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                renombrar();
                e.consume();
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && seleccionada() != null) {
                renombrar();
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        HBox arriba = new HBox(nueva, desactivadas);
        arriba.getStyleClass().add("fila");
        arriba.setAlignment(Pos.CENTER_LEFT);
        HBox acciones = new HBox(renombrar, estado);
        acciones.getStyleClass().add("fila");
        getChildren().addAll(arriba, tabla, acciones);
        secundario(desactivadas, estado);
        actualizarBotones();
    }

    @Override
    public void alMostrar() {
        recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return tabla.getItems().isEmpty() ? nueva : tabla;
    }

    @Override
    public Node enfoqueTrasDialogo() {
        return seleccionada() != null ? tabla : nueva;
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            nueva();
            return true;
        }
        return false;
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Categoria elegida = seleccionada();
        boolean bien = intentar(() -> {
            var lista = Contenedor.categorias().listar(desactivadas.isSelected());
            productos.clear();
            for (Categoria c : lista) {
                productos.put(c.id(), Contenedor.categorias().productosActivos(c.id()));
            }
            tabla.getItems().setAll(lista);
            Tablas.mensajeVacio(tabla, desactivadas.isSelected()
                    ? "Aún no hay categorías. Crea la primera con «Nueva categoría» (por ejemplo: Lácteos, Botanas)."
                    : "No hay categorías activas. Crea una con «Nueva categoría» o marca «Ver desactivadas».");
            if (elegida != null) {
                seleccionar(elegida.id());
            } else if (!lista.isEmpty()) {
                tabla.getSelectionModel().select(0);
            }
        });
        actualizarBotones();
        return bien;
    }

    private void seleccionar(long id) {
        tabla.getItems().stream().filter(c -> c.id() == id).findFirst()
                .ifPresent(c -> tabla.getSelectionModel().select(c));
    }

    private Categoria seleccionada() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void actualizarBotones() {
        Categoria c = seleccionada();
        renombrar.setDisable(c == null);
        estado.setDisable(c == null);
        estado.setText(c != null && !c.activa() ? "Reactivar" : "Desactivar");
    }

    private void nueva() {
        panel.mostrar(new CategoriaDialogo(null), c -> {
            boolean alDia = recargar();
            seleccionar(c.id());
            confirmar(alDia, "Se creó la categoría «" + c.nombre() + "».");
        });
    }

    private void renombrar() {
        Categoria c = seleccionada();
        if (c == null) {
            return;
        }
        panel.mostrar(new CategoriaDialogo(c), nuevaVersion -> {
            confirmar(recargar(), "La categoría ahora se llama «" + nuevaVersion.nombre() + "».");
        });
    }

    private void cambiarEstado() {
        Categoria c = seleccionada();
        if (c == null) {
            return;
        }
        if (!c.activa()) {
            if (intentar(() -> Contenedor.categorias().cambiarActiva(c.id(), true))) {
                confirmar(recargar(), "«" + c.nombre() + "» está activa otra vez.");
            }
            return;
        }
        int conProductos = productos.getOrDefault(c.id(), 0);
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar «" + c.nombre() + "»?",
                "Ya no se ofrecerá al dar de alta productos."
                        + (conProductos == 0 ? "" : " Sus " + conProductos + " productos la conservan y se siguen vendiendo."),
                "Desactivar"), ok -> {
            if (intentar(() -> Contenedor.categorias().cambiarActiva(c.id(), false))) {
                confirmar(recargar(), "«" + c.nombre() + "» quedó desactivada.");
            }
        });
    }
}
