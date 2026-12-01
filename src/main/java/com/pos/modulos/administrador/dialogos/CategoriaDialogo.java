package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.service.CategoriaService;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.TextField;

/** Crear o renombrar una categoría. */
public class CategoriaDialogo extends Dialogo<Categoria> {

    private final Categoria actual;
    private final TextField nombre = new TextField();

    /** @param actual null para crear */
    public CategoriaDialogo(Categoria actual) {
        super(actual == null ? "Nueva categoría" : "Renombrar categoría");
        this.actual = actual;
        nombre.setPromptText("Por ejemplo: Lácteos");
        nombre.setPrefColumnCount(24);
        nombre.setTextFormatter(new javafx.scene.control.TextFormatter<String>(cambio ->
                cambio.getControlNewText().length() <= CategoriaService.MAX_NOMBRE ? cambio : null));
        if (actual != null) {
            nombre.setText(actual.nombre());
        }
        nombre.setOnAction(e -> guardar());
        cuerpo.getChildren().add(Campos.campo("Nombre", nombre));
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    private void guardar() {
        intentar(() -> aceptar(actual == null
                ? Contenedor.categorias().crear(nombre.getText())
                : Contenedor.categorias().renombrar(actual.id(), nombre.getText())));
    }

    @Override
    protected Node enfoqueInicial() {
        return nombre;
    }
}
