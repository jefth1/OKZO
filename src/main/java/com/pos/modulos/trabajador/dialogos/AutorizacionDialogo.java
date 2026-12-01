package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.ValidacionException;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;

/**
 * El jefe escribe su contraseña para autorizar una operación delicada. Devuelve una
 * autorización de un solo uso para esa operación (la valida y consume el servicio).
 */
public class AutorizacionDialogo extends Dialogo<Autorizacion> {

    private final PasswordField contrasena = new PasswordField();
    private final Operacion operacion;

    /** @param motivo qué se autoriza, en palabras del cajero ("Cancelar la venta de $398.00") */
    public AutorizacionDialogo(Operacion operacion, String motivo) {
        super("Autorización del jefe");
        this.operacion = operacion;
        Label que = new Label(motivo);
        que.setWrapText(true);
        Label ayuda = new Label("Pide al jefe que escriba su contraseña.");
        ayuda.getStyleClass().add("texto-suave");
        contrasena.setPromptText("Contraseña del jefe");
        contrasena.setOnAction(e -> autorizar());
        cuerpo.getChildren().addAll(que, ayuda, contrasena);
        // En cualquier salida (autorizada, Esc, Cancelar) se borra lo escrito: nada queda en memoria
        alCerrar(contrasena::clear);
        botonCancelar();
        boton("Autorizar  Enter", true, this::autorizar);
    }

    private void autorizar() {
        try {
            limpiarError();
            Autorizacion autorizacion = Contenedor.auth().autorizarJefe(contrasena.getText(), operacion);
            contrasena.clear();
            aceptar(autorizacion);
        } catch (ValidacionException e) {
            error(e.getMessage());
            contrasena.clear();
            contrasena.requestFocus();
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return contrasena;
    }
}
