package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.core.service.Permisos;
import com.pos.core.service.Secretos;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.UsuarioService;
import com.pos.core.session.Sesion;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.SegundoPlano;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Alta de un usuario (cajero con PIN o jefe con contraseña), o cambio del PIN o la contraseña de
 * uno existente. Lo escrito en los campos secretos se borra al cerrar, pase lo que pase.
 */
public class UsuarioDialogo extends Dialogo<UsuarioDialogo.Resultado> {

    /** Usuario creado o modificado y el aviso para la sección. */
    public record Resultado(int usuarioId, String aviso) {
    }


    private final Usuario existente;
    private final Rol rol;
    private final TextField nombre = new TextField();
    private final PasswordField secreto = new PasswordField();
    private final PasswordField confirmacion = new PasswordField();
    private final Button cancelar;
    private final Button guardar;
    /** Guardando un cambio de PIN o contraseña en segundo plano: no se reenvía ni se cierra hasta que termine. */
    private boolean ocupado;
    /** Estado mientras se guarda, con el contraste normal del tema (el botón deshabilitado se ve tenue). */
    private final Label estado = new Label();
    private Runnable alTerminar = () -> { };

    /** Alta de un usuario nuevo con ese rol. */
    public static UsuarioDialogo nuevo(Rol rol) {
        return new UsuarioDialogo(null, rol);
    }

    /** Cambio del PIN (cajero) o de la contraseña (jefe). */
    public static UsuarioDialogo cambiarSecreto(Usuario usuario) {
        return new UsuarioDialogo(usuario, usuario.rol());
    }

    private UsuarioDialogo(Usuario existente, Rol rol) {
        super(existente == null
                ? (rol == Rol.ADMINISTRADOR ? "Nuevo jefe" : "Nuevo cajero")
                : (rol == Rol.ADMINISTRADOR ? "Contraseña de " : "PIN de ") + existente.nombre());
        this.existente = existente;
        this.rol = rol;
        boolean jefe = rol == Rol.ADMINISTRADOR;
        if (existente == null) {
            nombre.setPromptText("Nombre como aparecerá en el login");
            nombre.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                    c.getControlNewText().length() <= UsuarioService.MAX_NOMBRE ? c : null));
            cuerpo.getChildren().add(Campos.campo("Nombre", nombre));
        }
        if (jefe) {
            secreto.setPromptText("Al menos " + Secretos.MIN_CONTRASENA + " caracteres");
            confirmacion.setPromptText("Escríbela otra vez");
            boolean propia = existente != null && Sesion.activa()
                    && existente.id() == Sesion.usuario().id();
            cuerpo.getChildren().addAll(Campos.campo("Contraseña", secreto), propia
                    ? Campos.campo("Confirmar contraseña", confirmacion,
                            new Label("Al guardar se cierra tu sesión: entra otra vez con la contraseña nueva."))
                    : Campos.campo("Confirmar contraseña", confirmacion));
        } else {
            secreto.setPromptText(Secretos.LONGITUD_PIN + " números");
            secreto.setTextFormatter(Controles.soloDigitos(Secretos.LONGITUD_PIN));
            Label ayuda = new Label("Dáselo en persona al cajero: lo usará para entrar.");
            cuerpo.getChildren().add(Campos.campo("PIN", secreto, ayuda));
        }
        for (TextField campo : List.of(nombre, secreto, confirmacion)) {
            campo.setOnAction(e -> guardar());
        }
        estado.getStyleClass().add("mensaje-aviso");
        estado.setWrapText(true);
        estado.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Controles.mostrarMensaje(estado, null);
        // Fuera del cuerpo desplazable, junto a los botones: siempre a la vista
        tarjeta.getChildren().add(tarjeta.getChildren().indexOf(botones), estado);
        cancelar = botonCancelar();
        guardar = boton("Guardar  Enter", true, this::guardar);
    }

    private void guardar() {
        if (ocupado) {
            return;
        }
        if (existente == null) {
            intentar(() -> {
                String limpio = UsuarioService.validarNombre(nombre.getText());
                int id = rol == Rol.ADMINISTRADOR
                        ? Contenedor.usuarios().crearJefe(limpio, secreto.getText(), confirmacion.getText())
                        : Contenedor.usuarios().crearCajero(limpio, secreto.getText());
                aceptar(new Resultado(id, (rol == Rol.ADMINISTRADOR ? "Se dio de alta al jefe «"
                        : "Se dio de alta al cajero «") + limpio + "»."));
            });
            return;
        }
        // Cambiar el secreto revoca accesos: puede esperar a que termine de guardarse un archivo (Excel, respaldo) y
        // a la base. Va en segundo plano: la ventana sigue respondiendo y se ve que se está guardando.
        String nuevo = secreto.getText();
        String otraVez = confirmacion.getText();
        boolean jefe = rol == Rol.ADMINISTRADOR;
        String sesion = Sesion.id();
        limpiarError();
        ocupar(true);
        SegundoPlano.ejecutar(() -> Permisos.enSesion(sesion, () -> {
            if (jefe) {
                Contenedor.usuarios().cambiarContrasena(existente.id(), nuevo, otraVez);
            } else {
                Contenedor.usuarios().cambiarPin(existente.id(), nuevo);
            }
            return (jefe ? "Se cambió la contraseña de «" : "Se cambió el PIN de «") + existente.nombre() + "».";
        }), texto -> {
            ocupar(false);
            aceptar(new Resultado(existente.id(), texto));
        }, e -> {
            ocupar(false);
            if (e instanceof ValidacionException) {
                error(e.getMessage());
            } else {
                e.printStackTrace(); // detalle técnico a la consola; al jefe, qué hacer
                error("No se pudo confirmar el cambio. Cierra y revisa la lista; si no cambió, intenta de nuevo.");
            }
        });
    }

    private void ocupar(boolean valor) {
        ocupado = valor;
        cancelar.setDisable(valor);
        guardar.setDisable(valor);
        for (TextField campo : List.of(nombre, secreto, confirmacion)) {
            campo.setDisable(valor);
        }
        Controles.mostrarMensaje(estado, valor ? "Guardando… espera un momento." : null);
        // Mientras se guarda, ni la X ni «Cerrar sesión» cortan el cambio a la mitad
        alTerminar.run();
        alTerminar = valor ? Navegador.trabajoQueNoSeCorta() : () -> { };
        if (!valor) {
            javafx.application.Platform.runLater(secreto::requestFocus);
        }
    }

    @Override
    protected boolean cerrablePorEsc() {
        return !ocupado;
    }

    @Override
    protected void alCerrarPropio() {
        secreto.clear();
        confirmacion.clear();
    }

    @Override
    protected Node enfoqueInicial() {
        return existente == null ? nombre : secreto;
    }
}
