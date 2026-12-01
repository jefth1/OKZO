package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Producto;
import com.pos.core.session.Sesion;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import java.time.LocalDate;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Inicio del jefe: saludo, accesos a las secciones (si navega con tarjetas) y el stock por
 * acabarse. Las ventas del día y de la semana llegan con la etapa de reportes.
 */
public class InicioSeccion extends VistaSeccion {

    /** Renglones del aviso de stock en Inicio; el resto se ve en Inventario. */
    private static final int MAX_STOCK = 8;

    private final VBox listaStock = new VBox();
    private final Button verInventario = new Button("Ver inventario");
    private final FlowPane tarjetas = new FlowPane();

    public InicioSeccion(PanelJefe panel) {
        super(panel, Seccion.INICIO);
        Label saludo = new Label("Hola, " + (Sesion.activa() ? Sesion.usuario().nombre() : "jefe"));
        saludo.getStyleClass().add("subtitulo");
        Label fecha = new Label(Fechas.fechaLarga(LocalDate.now()));
        fecha.getStyleClass().add("texto-suave");

        VBox contenido = new VBox(new VBox(saludo, fecha));
        contenido.getStyleClass().add("grupo");
        if (panel.conTarjetas()) {
            tarjetas.getStyleClass().add("rejilla-tarjetas");
            for (Seccion s : Seccion.values()) {
                if (s != Seccion.INICIO) {
                    tarjetas.getChildren().add(tarjeta(s));
                }
            }
            contenido.getChildren().add(tarjetas);
        }

        Label tituloStock = new Label("Stock por acabarse");
        tituloStock.getStyleClass().add("subtitulo");
        listaStock.getStyleClass().add("grupo");
        verInventario.setOnAction(e -> panel.irA(Seccion.INVENTARIO));
        VBox panelStock = new VBox(tituloStock, listaStock, verInventario);
        panelStock.getStyleClass().addAll("tarjeta", "panel-stock");
        Label ventas = new Label("Las ventas de hoy y de la semana aparecerán aquí con la etapa de reportes.");
        ventas.setWrapText(true);
        ventas.getStyleClass().add("texto-suave");
        contenido.getChildren().addAll(panelStock, ventas);

        // Con letra grande o pantalla chica, Inicio se desplaza en lugar de cortarse
        ScrollPane desplazable = new ScrollPane(contenido);
        desplazable.setFitToWidth(true);
        VBox.setVgrow(desplazable, Priority.ALWAYS);
        getChildren().add(desplazable);
    }

    private Button tarjeta(Seccion s) {
        Label titulo = new Label(s.titulo());
        titulo.getStyleClass().add("subtitulo");
        // Una línea por texto: un Label con salto de línea dentro de un botón calcula mal su alto
        Label descripcion = new Label(s.disponible() ? s.descripcion() : "Próximamente");
        descripcion.getStyleClass().add("texto-suave");
        VBox texto = new VBox(titulo, descripcion);
        Button b = new Button();
        b.setMaxHeight(Region.USE_PREF_SIZE);
        b.setGraphic(texto);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().add("tarjeta-seccion");
        b.setAlignment(Pos.TOP_LEFT);
        b.setOnAction(e -> panel.irA(s));
        b.setAccessibleText(s.titulo());
        return b;
    }

    @Override
    public void alMostrar() {
        intentar(() -> {
            List<Producto> bajos = Contenedor.inventario().stockBajo();
            listaStock.getChildren().clear();
            if (bajos.isEmpty()) {
                Label ok = new Label("Todo en orden: ningún producto está en su mínimo ni en negativo.");
                ok.setWrapText(true);
                listaStock.getChildren().add(ok);
                return;
            }
            for (Producto p : bajos.subList(0, Math.min(MAX_STOCK, bajos.size()))) {
                Label nombre = new Label(p.nombre());
                nombre.setWrapText(true);
                Region espacio = new Region();
                HBox.setHgrow(espacio, Priority.ALWAYS);
                Label cifras = new Label(p.unidad().formato(p.existencia())
                        + (p.stockMinimo() > 0 ? " / mín " + p.unidad().formato(p.stockMinimo()) : " (negativo)"));
                cifras.getStyleClass().add("etiqueta-stock-bajo");
                HBox renglon = new HBox(nombre, espacio, cifras);
                renglon.getStyleClass().addAll("fila", "renglon-stock");
                renglon.setAlignment(Pos.CENTER_LEFT);
                listaStock.getChildren().add(renglon);
            }
            if (bajos.size() > MAX_STOCK) {
                Label mas = new Label("…y " + (bajos.size() - MAX_STOCK) + " más en Inventario.");
                mas.getStyleClass().add("texto-suave");
                listaStock.getChildren().add(mas);
            }
        });
    }

    @Override
    public Node enfoqueInicial() {
        return panel.conTarjetas() && !tarjetas.getChildren().isEmpty() ? tarjetas.getChildren().get(0) : verInventario;
    }
}
