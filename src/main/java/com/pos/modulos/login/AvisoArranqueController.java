package com.pos.modulos.login;

import com.pos.app.PuestaEnMarcha;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Aviso de arranque: explica por qué OKZO no puede abrir los datos y qué hacer; su única acción es salir. */
public class AvisoArranqueController {

    @FXML private Label titulo;
    @FXML private Label texto;
    @FXML private Button botonSalir;

    @FXML
    private void initialize() {
        titulo.setText(PuestaEnMarcha.avisoTitulo());
        texto.setText(PuestaEnMarcha.avisoTexto());
        Platform.runLater(botonSalir::requestFocus);
    }

    @FXML
    private void salir() {
        Platform.exit();
    }
}
