package com.pos.modulos.administrador.secciones;

import com.pos.core.model.Contacto;
import com.pos.core.service.DirectorioService;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.ContactoDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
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

/**
 * Directorio de proveedores o de clientes (misma pantalla): alta (Ctrl+N), edición (Enter o doble
 * clic) y desactivar o reactivar.
 */
public class DirectorioSeccion extends VistaSeccion {

    private final DirectorioService servicio;
    private final String singular;
    private final String plural;
    private final CheckBox desactivados = new CheckBox("Ver desactivados");
    private final TableView<Contacto> tabla;
    private final Button nuevo;
    private final Button editar = new Button("Editar  Enter");
    private final Button estado = new Button("Desactivar");

    /** @param singular "proveedor" o "cliente"; @param plural "proveedores" o "clientes" */
    public DirectorioSeccion(PanelJefe panel, Seccion seccion, DirectorioService servicio, String singular, String plural) {
        super(panel, seccion);
        this.servicio = servicio;
        this.singular = singular;
        this.plural = plural;
        tabla = Tablas.nueva("");
        nuevo = new Button("Nuevo " + singular + "  Ctrl+N");
        nuevo.getStyleClass().add("primario");
        nuevo.setOnAction(e -> nuevo());
        editar.setOnAction(e -> editar());
        estado.setOnAction(e -> cambiarEstado());
        desactivados.setOnAction(e -> recargar());

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Nombre", Contacto::nombre, false), 14));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Teléfono",
                c -> c.telefono().isBlank() ? "—" : c.telefono(), false), 9));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Notas", Contacto::notas, false), 14));
        if (jefe) { // un cajero solo ve los activos: el estado no le dice nada
            tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Estado", c -> c.activo() ? "Activo" : "Desactivado", false), 8));
        }
        VBox.setVgrow(tabla, Priority.ALWAYS);
        if (jefe) { // editar y desactivar siguen siendo del jefe
            tabla.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    editar();
                    e.consume();
                }
            });
            tabla.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && seleccionado() != null) {
                    editar();
                }
            });
        }
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        HBox arriba = new HBox(nuevo, desactivados);
        arriba.getStyleClass().add("fila");
        arriba.setAlignment(Pos.CENTER_LEFT);
        HBox acciones = new HBox(editar, estado);
        acciones.getStyleClass().add("fila");
        mostrarSi(desactivados, jefe);
        mostrarSi(acciones, jefe);
        getChildren().addAll(arriba, tabla, acciones);
        actualizarBotones();
    }

    @Override
    public void alMostrar() {
        recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return tabla.getItems().isEmpty() ? nuevo : tabla;
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            nuevo();
            return true;
        }
        return false;
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Contacto elegido = seleccionado();
        boolean bien = intentar(() -> {
            tabla.getItems().setAll(servicio.listar(desactivados.isSelected()));
            Tablas.mensajeVacio(tabla, !jefe
                    ? "No hay " + plural + " activos. Da de alta uno con «Nuevo " + singular + "»."
                    : desactivados.isSelected()
                    ? "Aún no hay " + plural + ". Da de alta el primero con «Nuevo " + singular + "»."
                    : "No hay " + plural + " activos. Da de alta uno con «Nuevo " + singular + "» o marca «Ver desactivados».");
            if (elegido != null) {
                seleccionar(elegido.id());
            }
        });
        actualizarBotones();
        return bien;
    }

    private void seleccionar(long id) {
        tabla.getItems().stream().filter(c -> c.id() == id).findFirst().ifPresent(c -> {
            tabla.getSelectionModel().select(c);
            javafx.application.Platform.runLater(() -> Tablas.desplazarA(tabla, c));
        });
    }

    private Contacto seleccionado() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void actualizarBotones() {
        Contacto c = seleccionado();
        editar.setDisable(c == null);
        estado.setDisable(c == null);
        estado.setText(c != null && !c.activo() ? "Reactivar" : "Desactivar");
    }

    private void nuevo() {
        panel.mostrar(new ContactoDialogo(servicio, singular, null), c -> {
            boolean alDia = recargar();
            seleccionar(c.id());
            confirmar(alDia, "Se dio de alta «" + c.nombre() + "».");
        });
    }

    private void editar() {
        Contacto c = seleccionado();
        if (c == null) {
            return;
        }
        panel.mostrar(new ContactoDialogo(servicio, singular, c),
                editado -> confirmar(recargar(), "Se guardaron los cambios de «" + editado.nombre() + "»."));
    }

    private void cambiarEstado() {
        Contacto c = seleccionado();
        if (c == null) {
            return;
        }
        if (!c.activo()) {
            if (intentar(() -> servicio.cambiarActivo(c.id(), true))) {
                confirmar(recargar(), "«" + c.nombre() + "» está activo otra vez.");
            }
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar «" + c.nombre() + "»?",
                "Ya no se ofrecerá en las listas. Su historial se conserva y puedes reactivarlo cuando quieras.",
                "Desactivar"), ok -> {
            if (intentar(() -> servicio.cambiarActivo(c.id(), false))) {
                confirmar(recargar(), "«" + c.nombre() + "» quedó desactivado.");
            }
        });
    }
}
