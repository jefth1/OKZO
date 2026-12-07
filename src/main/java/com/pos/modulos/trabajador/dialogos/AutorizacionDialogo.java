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
 * Si quien está en sesión ya es un jefe (vende en su caja), es una confirmación: no se pide contraseña.
 */
public class AutorizacionDialogo extends Dialogo<Autorizacion> {

    /** Ante un fallo técnico no se autorizó nada: la operación sigue como estaba y se puede reintentar. */
    static final String FALLO_TECNICO = "No se pudo autorizar por un problema técnico; no se cambió nada. "
            + "Vuelve a intentarlo o regresa.";

    private final PasswordField contrasena = new PasswordField();
    private final Operacion operacion;
    /** Quien está en sesión es un jefe y la operación es una cancelación: confirma sin contraseña. */
    private final boolean jefeEnSesion;
    private final javafx.scene.control.Button confirmar;

    /** @param motivo qué se autoriza, en palabras del cajero ("Cancelar la venta de $398.00") */
    public AutorizacionDialogo(Operacion operacion, String motivo) {
        super(confirmaElJefe(operacion) ? "Confirmar" : "Autorización del jefe");
        this.operacion = operacion;
        this.jefeEnSesion = confirmaElJefe(operacion);
        Label que = new Label(motivo);
        que.setWrapText(true);
        if (jefeEnSesion) {
            Label ayuda = new Label("Eres jefe: no hace falta tu contraseña. Quedará anotado a tu nombre.");
            ayuda.getStyleClass().add("texto-suave");
            ayuda.setWrapText(true);
            cuerpo.getChildren().addAll(que, ayuda);
            boton("Volver  Esc", false, this::cerrar); // «Cancelar» junto a «Cancelar la venta» se presta a confusión
            confirmar = boton("Confirmar  Enter", true, this::autorizar);
        } else {
            // Si el que opera ya es el jefe (devolución desde su caja), se le habla a él
            boolean esJefe = com.pos.core.session.Sesion.vigente().map(s -> s.usuario().esJefe()).orElse(false);
            Label ayuda = new Label(esJefe ? "Escribe tu contraseña para autorizar."
                    : "Pide al jefe que escriba su contraseña.");
            ayuda.getStyleClass().add("texto-suave");
            contrasena.setPromptText(esJefe ? "Tu contraseña" : "Contraseña del jefe");
            contrasena.setOnAction(e -> autorizar());
            cuerpo.getChildren().addAll(que, ayuda, contrasena);
            botonCancelar();
            confirmar = boton("Autorizar  Enter", true, this::autorizar);
        }
    }

    /** Una cancelación con un jefe en sesión: basta su confirmación. Una devolución siempre pide la contraseña. */
    private static boolean confirmaElJefe(Operacion operacion) {
        return operacion.confirmablePorElJefe()
                && com.pos.core.session.Sesion.vigente().map(s -> s.usuario().esJefe()).orElse(false);
    }

    private void autorizar() {
        if (jefeEnSesion) {
            Autorizacion confirmada;
            try {
                limpiarError();
                confirmada = Contenedor.auth().confirmarComoJefe(operacion);
            } catch (ValidacionException e) {
                error(e.getMessage());
                return;
            } catch (RuntimeException e) {
                e.printStackTrace(); // detalle técnico a la consola
                error(FALLO_TECNICO);
                return;
            }
            aceptar(confirmada); // fuera del try: lo que haga la pantalla con ella ya no es un fallo al autorizar
            return;
        }
        Autorizacion autorizada;
        try {
            limpiarError();
            // Se lee y se borra antes de validar: ni un rechazo ni un fallo técnico dejan la contraseña escrita
            String escrita = contrasena.getText();
            contrasena.clear();
            autorizada = Contenedor.auth().autorizarJefe(escrita, operacion);
        } catch (ValidacionException e) {
            error(e.getMessage());
            contrasena.requestFocus();
            return;
        } catch (RuntimeException e) {
            e.printStackTrace();
            error(FALLO_TECNICO);
            contrasena.requestFocus();
            return;
        }
        aceptar(autorizada);
    }

    /** En cualquier salida (autorizada, Esc, Cancelar) se borra lo escrito. */
    @Override
    protected void alCerrarPropio() {
        contrasena.clear();
    }

    @Override
    protected Node enfoqueInicial() {
        return jefeEnSesion ? confirmar : contrasena; // Enter sobre el botón enfocado confirma
    }
}
