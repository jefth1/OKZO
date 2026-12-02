package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.UsuarioDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Usuarios: alta de cajeros (Ctrl+N) y jefes, cambio de PIN o contraseña (Enter o doble clic) y
 * desactivar o reactivar (no a uno mismo ni al último jefe: lo impide el servicio).
 */
public class UsuariosSeccion extends VistaSeccion {

    private final TableView<Usuario> tabla = Tablas.nueva("Aún no hay usuarios.");
    private final Button cambiar = new Button("Cambiar PIN  Enter");
    private final Button estado = new Button("Desactivar");
    private final Button nuevoCajero = new Button("Nuevo cajero  Ctrl+N");

    public UsuariosSeccion(PanelJefe panel) {
        super(panel, Seccion.USUARIOS);
        nuevoCajero.getStyleClass().add("primario");
        nuevoCajero.setOnAction(e -> nuevo(Rol.TRABAJADOR));
        Button nuevoJefe = new Button("Nuevo jefe");
        nuevoJefe.setOnAction(e -> nuevo(Rol.ADMINISTRADOR));
        cambiar.setOnAction(e -> cambiarSecreto());
        estado.setOnAction(e -> cambiarEstado());

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Nombre", Usuario::nombre, false), 14));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Entra con",
                u -> u.esJefe() ? "Contraseña (jefe)" : "PIN (cajero)", false), 10));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Estado", u -> u.activo() ? "Activo" : "Desactivado", false), 8));
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                cambiarSecreto();
                e.consume();
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && seleccionado() != null) {
                cambiarSecreto();
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        HBox arriba = new HBox(nuevoCajero, nuevoJefe);
        arriba.getStyleClass().add("fila");
        arriba.setAlignment(Pos.CENTER_LEFT);
        HBox acciones = new HBox(cambiar, estado);
        acciones.getStyleClass().add("fila");
        getChildren().addAll(arriba, tabla, acciones);
        actualizarBotones();
    }

    @Override
    public void alMostrar() {
        recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return tabla.getItems().isEmpty() ? nuevoCajero : tabla;
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            nuevo(Rol.TRABAJADOR);
            return true;
        }
        return false;
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Usuario elegido = seleccionado();
        boolean bien = intentar(() -> {
            tabla.getItems().setAll(Contenedor.usuarios().listarTodos());
            tabla.getItems().stream().filter(u -> elegido != null && u.id() == elegido.id()).findFirst()
                    .ifPresentOrElse(u -> tabla.getSelectionModel().select(u), () -> {
                        if (!tabla.getItems().isEmpty()) {
                            tabla.getSelectionModel().select(0);
                        }
                    });
        });
        actualizarBotones();
        return bien;
    }

    private Usuario seleccionado() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void actualizarBotones() {
        Usuario u = seleccionado();
        // También para desactivados: el jefe puede cambiar la credencial antes de reactivar (la vieja no vuelve)
        cambiar.setDisable(u == null);
        cambiar.setText(u != null && u.esJefe() ? "Cambiar contraseña  Enter" : "Cambiar PIN  Enter");
        // Uno mismo no se puede desactivar (lo impide también el servicio): el botón ni se ofrece
        boolean yoMismo = u != null && com.pos.core.session.Sesion.activa() && u.id() == com.pos.core.session.Sesion.usuario().id();
        estado.setDisable(u == null || yoMismo);
        estado.setText(u != null && !u.activo() ? "Reactivar" : "Desactivar");
    }

    private void nuevo(Rol rol) {
        panel.mostrar(UsuarioDialogo.nuevo(rol), r -> {
            boolean alDia = recargar();
            // Queda elegido el recién creado: el aviso y la lista hablan de la misma persona
            tabla.getItems().stream().filter(u -> u.id() == r.usuarioId()).findFirst().ifPresent(u -> {
                tabla.getSelectionModel().select(u);
                javafx.application.Platform.runLater(() -> Tablas.desplazarA(tabla, u));
            });
            confirmar(alDia, r.aviso());
        });
    }

    private void cambiarSecreto() {
        Usuario u = seleccionado();
        if (u == null) {
            return;
        }
        panel.mostrar(UsuarioDialogo.cambiarSecreto(u), r -> confirmar(recargar(), r.aviso()));
    }

    private void cambiarEstado() {
        Usuario u = seleccionado();
        if (u == null) {
            return;
        }
        if (!u.activo()) {
            if (intentar(() -> Contenedor.usuarios().cambiarActivo(u.id(), true))) {
                confirmar(recargar(), "«" + u.nombre() + "» puede volver a entrar.");
            }
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar a «" + u.nombre() + "»?",
                "Ya no aparecerá en el login ni podrá hacer nada en el sistema. Su historial (ventas, cortes) "
                        + "se conserva y puedes reactivarlo cuando quieras.", "Desactivar"), ok -> {
            if (intentar(() -> Contenedor.usuarios().cambiarActivo(u.id(), false))) {
                confirmar(recargar(), "«" + u.nombre() + "» quedó desactivado.");
            }
        });
    }
}
