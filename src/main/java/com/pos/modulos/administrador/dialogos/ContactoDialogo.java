package com.pos.modulos.administrador.dialogos;

import com.pos.core.model.Contacto;
import com.pos.core.service.DirectorioService;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.TextField;

/** Alta o edición de un proveedor o cliente: nombre, teléfono y notas. */
public class ContactoDialogo extends Dialogo<Contacto> {

    private final DirectorioService servicio;
    private final Contacto actual;
    private final TextField nombre = new TextField();
    private final TextField telefono = new TextField();
    private final TextField notas = new TextField();

    /**
     * @param singular "proveedor" o "cliente"
     * @param actual   null para dar de alta
     */
    public ContactoDialogo(DirectorioService servicio, String singular, Contacto actual) {
        super((actual == null ? "Nuevo " : "Editar ") + singular);
        this.servicio = servicio;
        this.actual = actual;
        nombre.setPromptText(singular.equals("proveedor") ? "Por ejemplo: Distribuidora del Golfo" : "Por ejemplo: Doña Lupe");
        telefono.setPromptText("Opcional, por ejemplo 833 123 4567");
        notas.setPromptText("Opcional: días de visita, dirección, lo que sirva");
        limitar(nombre, DirectorioService.MAX_NOMBRE);
        limitar(telefono, DirectorioService.MAX_TELEFONO);
        limitar(notas, DirectorioService.MAX_NOTAS);
        if (actual != null) {
            nombre.setText(actual.nombre());
            telefono.setText(actual.telefono());
            notas.setText(actual.notas());
        }
        for (TextField campo : List.of(nombre, telefono, notas)) {
            campo.setOnAction(e -> guardar());
        }
        cuerpo.getChildren().addAll(Campos.campo("Nombre", nombre), Campos.campo("Teléfono", telefono),
                Campos.campo("Notas", notas));
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    private static void limitar(TextField campo, int maximo) {
        campo.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= maximo ? c : null));
    }

    private void guardar() {
        intentar(() -> aceptar(actual == null
                ? servicio.crear(nombre.getText(), telefono.getText(), notas.getText())
                : servicio.editar(actual.id(), nombre.getText(), telefono.getText(), notas.getText())));
    }

    @Override
    protected Node enfoqueInicial() {
        return nombre;
    }
}
