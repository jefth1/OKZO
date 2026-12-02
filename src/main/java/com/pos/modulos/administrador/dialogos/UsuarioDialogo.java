package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.core.service.Secretos;
import com.pos.core.service.UsuarioService;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import javafx.scene.Node;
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
            cuerpo.getChildren().addAll(Campos.campo("Contraseña", secreto), Campos.campo("Confirmar contraseña", confirmacion));
        } else {
            secreto.setPromptText(Secretos.LONGITUD_PIN + " números");
            secreto.setTextFormatter(Controles.soloDigitos(Secretos.LONGITUD_PIN));
            Label ayuda = new Label("Dáselo en persona al cajero: lo usará para entrar.");
            cuerpo.getChildren().add(Campos.campo("PIN", secreto, ayuda));
        }
        for (TextField campo : List.of(nombre, secreto, confirmacion)) {
            campo.setOnAction(e -> guardar());
        }
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    private void guardar() {
        intentar(() -> {
            String texto;
            int id;
            if (existente == null) {
                String limpio = UsuarioService.validarNombre(nombre.getText());
                id = rol == Rol.ADMINISTRADOR
                        ? Contenedor.usuarios().crearJefe(limpio, secreto.getText(), confirmacion.getText())
                        : Contenedor.usuarios().crearCajero(limpio, secreto.getText());
                texto = (rol == Rol.ADMINISTRADOR ? "Se dio de alta al jefe «" : "Se dio de alta al cajero «") + limpio + "».";
            } else if (rol == Rol.ADMINISTRADOR) {
                id = existente.id();
                Contenedor.usuarios().cambiarContrasena(existente.id(), secreto.getText(), confirmacion.getText());
                texto = "Se cambió la contraseña de «" + existente.nombre() + "».";
            } else {
                id = existente.id();
                Contenedor.usuarios().cambiarPin(existente.id(), secreto.getText());
                texto = "Se cambió el PIN de «" + existente.nombre() + "».";
            }
            aceptar(new Resultado(id, texto));
        });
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
