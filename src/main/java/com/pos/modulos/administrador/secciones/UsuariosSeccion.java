package com.pos.modulos.administrador.secciones;

import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Permiso;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.core.service.Permisos;
import com.pos.core.service.ValidacionException;
import com.pos.core.session.Sesion;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.PermisosDialogo;
import com.pos.modulos.administrador.dialogos.UsuarioDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.SegundoPlano;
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
    private final Button cambiar = Botones.conTecla("Cambiar PIN  Enter");
    private final Button estado = new Button("Desactivar");
    private final Button permisosBoton = new Button("Permisos");
    /** Permisos de cada cajero, leídos con la lista (un cajero sin ninguno no aparece). */
    private java.util.Map<Integer, java.util.Set<Permiso>> permisos = java.util.Map.of();
    private final Button nuevoCajero = Botones.conTecla("Nuevo cajero  Ctrl+N");

    public UsuariosSeccion(PanelJefe panel) {
        super(panel, Seccion.USUARIOS);
        nuevoCajero.getStyleClass().add("primario");
        nuevoCajero.setOnAction(e -> nuevo(Rol.TRABAJADOR));
        Button nuevoJefe = new Button("Nuevo jefe");
        nuevoJefe.setOnAction(e -> nuevo(Rol.ADMINISTRADOR));
        cambiar.setOnAction(e -> cambiarSecreto());
        estado.setOnAction(e -> cambiarEstado());
        permisosBoton.setOnAction(e -> cambiarPermisos());

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Nombre",
                (Usuario u) -> u.nombre() + (u.activo() ? "" : " (desactivado)"), false), 14));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Entra con",
                u -> u.esJefe() ? "Contraseña (jefe)" : "PIN (cajero)", false), 10));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Permisos", this::textoPermisos, false), 10));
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
        HBox acciones = new HBox(cambiar, permisosBoton, estado);
        acciones.getStyleClass().add("fila");
        getChildren().addAll(arriba, tabla, acciones);
        secundario(nuevoJefe, estado);
        actualizarBotones();
    }

    @Override
    public void alMostrar() {
        recargar();
        if (ocupado) {
            aviso(enCurso); // se cambió de sección a la mitad: al volver se sigue viendo qué está pasando
        }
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
            permisos = Contenedor.usuarios().permisosDeCajeros();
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
        boolean yoMismo = u != null && Sesion.activa() && u.id() == Sesion.usuario().id();
        estado.setDisable(u == null || yoMismo);
        // El jefe ya puede todo: solo los cajeros tienen permisos que elegir
        permisosBoton.setDisable(u == null || u.esJefe());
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
        if (u == null || ocupado) {
            return;
        }
        panel.mostrar(UsuarioDialogo.cambiarSecreto(u), r -> {
            if (Sesion.activa() && u.id() == Sesion.usuario().id()) {
                // Cambiar la contraseña cierra las sesiones abiertas, también esta: se vuelve a entrar con la nueva
                if (!Navegador.cerrarSesion("Tu contraseña cambió. Entra con la nueva.")) {
                    confirmar(false, r.aviso() + " Cierra sesión y entra con la nueva.");
                }
                return;
            }
            confirmar(recargar(), r.aviso());
        });
    }

    /** «Todos» para el jefe; para un cajero, cuántos de los permisos tiene. */
    private String textoPermisos(Usuario u) {
        if (u.esJefe()) {
            return "Todos";
        }
        int n = permisos.getOrDefault(u.id(), java.util.Set.of()).size();
        return n == 0 ? "Ninguno" : n + " de " + Permiso.values().length;
    }

    private void cambiarPermisos() {
        Usuario u = seleccionado();
        if (u == null || u.esJefe() || ocupado) {
            return;
        }
        // Se leen al abrir: la lista pudo cargarse antes de que otro jefe los cambiara
        intentar(() -> {
            permisos = Contenedor.usuarios().permisosDeCajeros();
            tabla.refresh();
            panel.mostrar(new PermisosDialogo(u, permisos.getOrDefault(u.id(), java.util.Set.of()), this::recargar),
                    r -> confirmar(recargar(), r.aviso()));
        });
    }

    private void cambiarEstado() {
        Usuario u = seleccionado();
        if (u == null || ocupado) {
            return;
        }
        if (!u.activo()) {
            cambiarActivo(u, true, "«" + u.nombre() + "» puede volver a entrar.");
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar a «" + u.nombre() + "»?",
                "Ya no aparecerá en el login ni podrá hacer nada en el sistema. Su historial (ventas, cortes) "
                        + "se conserva y puedes reactivarlo cuando quieras.", "Desactivar"),
                ok -> cambiarActivo(u, false, "«" + u.nombre() + "» quedó desactivado."));
    }

    /**
     * Desactivar o reactivar revoca accesos: puede esperar a que termine de guardarse un archivo y a la base. Va en
     * segundo plano (la ventana sigue respondiendo); mientras tanto la lista y sus botones no aceptan otro cambio.
     */
    private void cambiarActivo(Usuario u, boolean activo, String hecho) {
        enCurso = (activo ? "Reactivando a «" : "Desactivando a «") + u.nombre() + "»…";
        limpiarMensaje();
        aviso(enCurso);
        ocupar(true);
        String sesion = Sesion.id();
        // El resultado pasa por la cola de la sección: si el jefe se fue a otra, lo ve al volver
        SegundoPlano.ejecutar(() -> Permisos.enSesion(sesion, () -> Contenedor.usuarios().cambiarActivo(u.id(), activo)),
                r -> {
                    ocupar(false);
                    boolean alDia = recargar();
                    resultado(alDia ? hecho
                            : hecho + " Se guardó, pero no se pudo actualizar la lista: vuelve a abrir la sección.", !alDia);
                }, e -> {
                    ocupar(false);
                    if (e instanceof ValidacionException) {
                        resultado(e.getMessage(), true);
                    } else {
                        e.printStackTrace(); // detalle técnico a la consola; al jefe, qué hacer
                        resultado("No se pudo confirmar el cambio. Revisa la lista e intenta de nuevo.", true);
                    }
                });
    }

    private boolean ocupado;
    /** Lo que se está haciendo («Desactivando a …»), para volver a mostrarlo si se regresa a la sección. */
    private String enCurso;
    private Runnable alTerminar = () -> { };

    private void ocupar(boolean valor) {
        ocupado = valor;
        tabla.setDisable(valor);
        // Mientras se guarda, ni la X ni «Cerrar sesión» cortan el cambio a la mitad
        alTerminar.run();
        alTerminar = valor ? Navegador.trabajoQueNoSeCorta() : () -> { };
        if (valor) {
            cambiar.setDisable(true);
            estado.setDisable(true);
            permisosBoton.setDisable(true);
        } else {
            actualizarBotones();
        }
    }
}
