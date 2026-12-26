package com.pos.modulos.comun;

import com.pos.app.Contenedor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.TableColumn;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/**
 * «Ver más» / «Ver menos»: la pantalla abre con lo esencial y aquí se despliega lo demás (columnas, cifras y botones que se
 * usan de vez en cuando). Es el mismo control en toda la aplicación, y su tecla también. OKZO recuerda cómo lo dejó cada
 * quien.
 */
public final class Desglose extends ToggleButton {

    public static final String TECLA = "F9";

    private final String clave;
    private final String cerrado;
    private final String abierto;
    private final List<Consumer<Boolean>> alCambiar = new ArrayList<>();
    private final Set<Node> suyos = new HashSet<>();

    /** @param clave con qué nombre se recuerda, o null si siempre empieza recogido (diálogos) */
    public Desglose(String clave) {
        this(clave, "Ver más", "Ver menos");
    }

    public Desglose(String clave, String cerrado, String abierto) {
        this.clave = clave;
        this.cerrado = cerrado;
        this.abierto = abierto;
        getStyleClass().add("desglose");
        Region flecha = new Region();
        flecha.getStyleClass().add("flecha-desglose");
        setGraphic(flecha);
        setSelected(clave != null && recordado(clave));
        setText(isSelected() ? abierto : cerrado);
        setMinWidth(Region.USE_PREF_SIZE);
        selectedProperty().addListener((o, antes, ahora) -> aplicar());
        setOnAction(e -> recordar());
    }

    public boolean estaAbierto() {
        return isSelected();
    }

    /** Enseña su tecla (el «Más» del menú no la lleva: esa es de la sección). */
    public Desglose conTecla() {
        HBox grafico = new HBox(getGraphic(), BotonTecla.dibujar(TECLA));
        grafico.getStyleClass().add("grafico-desglose");
        setGraphic(grafico);
        BotonTecla.anotar(this, TECLA);
        return this;
    }

    /** Lo despliega sin que quede recordado: algo de adentro necesita verse ahora (un aviso, un campo por corregir). */
    public void abrirPorAhora() {
        setSelected(true);
    }

    /** Solo se ven desplegado. Lo que ya estaba oculto por permisos sigue oculto. */
    public Desglose nodos(Node... nodos) {
        for (Node n : nodos) {
            if (n.isManaged()) {
                suyos.add(n);
                alCambiar(ver -> {
                    n.setVisible(ver);
                    n.setManaged(ver);
                });
            }
        }
        return this;
    }

    /** ¿Es de lo que se despliega aquí? (Lo que falta por permisos, no.) */
    public boolean guarda(Node nodo) {
        return suyos.contains(nodo);
    }

    public Desglose columnas(TableColumn<?, ?>... columnas) {
        return alCambiar(ver -> List.of(columnas).forEach(c -> c.setVisible(ver)));
    }

    /** @param accion recibe si está abierto; corre una vez al registrarla */
    public Desglose alCambiar(Consumer<Boolean> accion) {
        alCambiar.add(accion);
        accion.accept(isSelected());
        return this;
    }

    private void aplicar() {
        setText(isSelected() ? abierto : cerrado);
        alCambiar.forEach(a -> a.accept(isSelected()));
    }

    private static boolean recordado(String clave) {
        try {
            return Contenedor.apariencia().desglosado(clave);
        } catch (RuntimeException e) {
            e.printStackTrace(); // solo es cómo se ve: se abre recogido
            return false;
        }
    }

    private void recordar() {
        if (clave == null) {
            return;
        }
        try {
            Contenedor.apariencia().desglosar(clave, isSelected());
        } catch (RuntimeException e) {
            e.printStackTrace(); // se ve como lo pidió; solo no quedó recordado
        }
    }
}
