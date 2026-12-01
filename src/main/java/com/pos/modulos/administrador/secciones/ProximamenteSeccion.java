package com.pos.modulos.administrador.secciones;

import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Sección que aún no se construye: dice qué hará y en qué etapa llega. */
public class ProximamenteSeccion extends VistaSeccion {

    private final Button inicio = new Button("Ir a Inicio");

    public ProximamenteSeccion(PanelJefe panel, Seccion seccion) {
        super(panel, seccion);
        Label texto = new Label(seccion.descripcion() + ": llega en " + seccion.llegaEn() + ".");
        texto.setWrapText(true);
        texto.getStyleClass().add("estado-vacio");
        inicio.setOnAction(e -> panel.irA(Seccion.INICIO));
        getChildren().addAll(texto, inicio);
    }

    @Override
    public void alMostrar() {
        // Nada que leer todavía
    }

    @Override
    public Node enfoqueInicial() {
        return inicio;
    }
}
