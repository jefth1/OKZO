package com.pos.core.tema;

import com.pos.core.tema.Opciones.ModoColor;
import java.util.Random;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;

/**
 * Paisaje de ocaso de una estación: cielo degradado, sol a medio ocultar, colinas
 * (o mar en verano) y el detalle propio de la estación.
 *
 * <p>Se puede usar en FXML: {@code <EscenaOcaso estacion="INVIERNO" modo="CLARO"/>}.
 * Se redibuja sola al cambiar de tamaño, de estación o de modo.
 */
public class EscenaOcaso extends Region {

    private final Canvas lienzo = new Canvas();
    private Estacion estacion = Estacion.INVIERNO;
    private ModoColor modo = ModoColor.CLARO;

    public EscenaOcaso() {
        getChildren().add(lienzo);
        getStyleClass().add("escena-ocaso");
        setMinSize(0, 0);
        setPrefSize(400, 240);
    }

    public EscenaOcaso(Estacion estacion, ModoColor modo) {
        this();
        this.estacion = estacion;
        this.modo = modo;
    }

    public Estacion getEstacion() {
        return estacion;
    }

    public void setEstacion(Estacion estacion) {
        this.estacion = estacion;
        dibujar();
    }

    public ModoColor getModo() {
        return modo;
    }

    public void setModo(ModoColor modo) {
        this.modo = modo;
        dibujar();
    }

    /**
     * Redondea las esquinas del paisaje (0 = rectas). Sirve para que una miniatura no
     * sobresalga del contorno redondeado de su tarjeta.
     */
    public void setRadioEsquinas(double radio) {
        if (radio <= 0) {
            setClip(null);
            return;
        }
        Rectangle recorte = new Rectangle();
        recorte.widthProperty().bind(widthProperty());
        recorte.heightProperty().bind(heightProperty());
        recorte.setArcWidth(radio * 2);
        recorte.setArcHeight(radio * 2);
        setClip(recorte);
    }

    @Override
    protected void layoutChildren() {
        lienzo.setWidth(getWidth());
        lienzo.setHeight(getHeight());
        dibujar();
    }

    private void dibujar() {
        double w = lienzo.getWidth();
        double h = lienzo.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        GraphicsContext g = lienzo.getGraphicsContext2D();
        Paleta p = estacion.paleta(modo);
        // Semilla fija por estación: el paisaje se ve igual en cada redibujado
        Random azar = new Random(estacion.ordinal() * 31L + 7);

        // 1) Cielo: de arriba hacia el horizonte, lo más cálido abajo
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, c(p.cielo1())), new Stop(0.6, c(p.cielo2())), new Stop(1, c(p.cielo3()))));
        g.fillRect(0, 0, w, h);

        // 2) Sol con halo, centrado sobre el horizonte
        double horizonte = h * 0.68;
        double radio = Math.min(w, h) * 0.17;
        g.setGlobalAlpha(0.22);
        g.setFill(c(p.sol()));
        circulo(g, w / 2, horizonte, radio * 1.9);
        g.setGlobalAlpha(1);
        circulo(g, w / 2, horizonte, radio);

        // 3) Tierra: mar en verano, colinas en las demás estaciones (tapan la mitad del sol)
        if (estacion.ornamento() == Estacion.Ornamento.MAR) {
            dibujarMar(g, p, w, h, horizonte, radio);
        } else {
            colina(g, c(p.colina1()), w, h, h * 0.66, h * 0.12);
            colina(g, c(p.colina2()), w, h, h * 0.78, h * 0.09);
            colina(g, c(p.colina3()), w, h, h * 0.89, h * 0.06);
        }

        // 4) Detalle de la estación
        switch (estacion.ornamento()) {
            case NIEVE -> dibujarNieve(g, p, w, h, azar);
            case FLORES -> dibujarFlores(g, p, w, h, azar);
            case HOJAS -> dibujarHojas(g, p, w, h, azar);
            case MAR -> { /* el mar ya es el detalle del verano */ }
        }
    }

    private void dibujarMar(GraphicsContext g, Paleta p, double w, double h, double horizonte, double radio) {
        g.setFill(c(p.colina3()));
        g.fillRect(0, horizonte, w, h - horizonte);
        // Reflejo del sol: franjas que se acortan hacia la orilla
        g.setFill(c(p.sol()));
        for (int i = 0; i < 5; i++) {
            double ancho = radio * 2 * (1 - i * 0.16);
            g.setGlobalAlpha(0.8 - i * 0.13);
            g.fillRoundRect(w / 2 - ancho / 2, horizonte + h * 0.03 + i * h * 0.045, ancho, h * 0.015, 4, 4);
        }
        g.setGlobalAlpha(1);
        // Dos cerros en los costados enmarcan la bahía
        g.setFill(c(p.colina1()));
        g.beginPath();
        g.moveTo(0, h);
        g.lineTo(0, h * 0.84);
        g.quadraticCurveTo(w * 0.13, h * 0.74, w * 0.27, h * 0.83);
        g.lineTo(w * 0.33, h);
        g.closePath();
        g.fill();
        g.setFill(c(p.colina2()));
        g.beginPath();
        g.moveTo(w * 0.75, h);
        g.quadraticCurveTo(w * 0.83, h * 0.8, w, h * 0.78);
        g.lineTo(w, h);
        g.closePath();
        g.fill();
    }

    private void dibujarNieve(GraphicsContext g, Paleta p, double w, double h, Random azar) {
        // Pinos sobre la colina cercana
        g.setFill(c(p.detalle()));
        double[] posiciones = {0.10, 0.155, 0.82, 0.875, 0.93};
        for (int i = 0; i < posiciones.length; i++) {
            double x = w * posiciones[i];
            double base = h * (0.95 - (i % 2) * 0.03);
            double alto = h * 0.13;
            g.fillPolygon(new double[]{x, x + alto * 0.4, x - alto * 0.4},
                    new double[]{base - alto, base, base}, 3);
        }
        // Copos
        g.setFill(c(p.brillo()));
        g.setGlobalAlpha(modo == ModoColor.CLARO ? 0.9 : 0.6);
        for (int i = 0; i < 45; i++) {
            circulo(g, azar.nextDouble() * w, azar.nextDouble() * h * 0.85, 0.8 + azar.nextDouble() * 1.6);
        }
        g.setGlobalAlpha(1);
    }

    private void dibujarFlores(GraphicsContext g, Paleta p, double w, double h, Random azar) {
        // Rama que entra desde la esquina superior izquierda
        g.setStroke(c(p.colina3()));
        g.setLineWidth(Math.max(2, h * 0.02));
        g.beginPath();
        g.moveTo(-10, h * 0.09);
        g.quadraticCurveTo(w * 0.15, h * 0.15, w * 0.3, h * 0.35);
        g.stroke();
        Color petalo = c(p.detalle());
        double r = Math.max(2.5, h * 0.014);
        for (int i = 0; i < 7; i++) {
            double x = w * (0.03 + i * 0.04) + azar.nextDouble() * w * 0.02;
            double y = h * (0.12 + i * 0.035) + azar.nextDouble() * h * 0.03;
            g.setFill(petalo);
            for (int k = 0; k < 5; k++) {
                double angulo = Math.toRadians(k * 72);
                circulo(g, x + Math.cos(angulo) * r * 1.2, y + Math.sin(angulo) * r * 1.2, r);
            }
            g.setFill(c(p.primario()));
            circulo(g, x, y, r * 0.65);
        }
    }

    private void dibujarHojas(GraphicsContext g, Paleta p, double w, double h, Random azar) {
        Color[] colores = {c(p.colina1()), c(p.primario()), c(p.acento())};
        double largo = Math.max(5, h * 0.025);
        for (int i = 0; i < 14; i++) {
            g.save();
            g.translate(w * 0.05 + azar.nextDouble() * w * 0.9, h * 0.08 + azar.nextDouble() * h * 0.5);
            g.rotate(azar.nextDouble() * 180);
            g.setFill(colores[i % colores.length]);
            g.setGlobalAlpha(0.85);
            g.fillOval(-largo, -largo * 0.45, largo * 2, largo * 0.9);
            g.restore();
        }
        g.setGlobalAlpha(1);
    }

    /** Colina suave que cruza todo el ancho y rellena hasta abajo. */
    private static void colina(GraphicsContext g, Color color, double w, double h, double base, double amplitud) {
        g.setFill(color);
        g.beginPath();
        g.moveTo(0, h);
        g.lineTo(0, base);
        g.quadraticCurveTo(w * 0.25, base - amplitud, w * 0.5, base);
        g.quadraticCurveTo(w * 0.75, base + amplitud, w, base - amplitud * 0.3);
        g.lineTo(w, h);
        g.closePath();
        g.fill();
    }

    private static void circulo(GraphicsContext g, double cx, double cy, double r) {
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
    }

    private static Color c(String hex) {
        return Color.web(hex);
    }
}
