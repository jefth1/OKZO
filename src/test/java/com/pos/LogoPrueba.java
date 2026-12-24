package com.pos;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Un logo de tienda de mentira: fondo transparente, bordes vacíos, color plano, degradado y letras. */
public final class LogoPrueba {

    private LogoPrueba() {
    }

    public static Path escribir(Path archivo) throws IOException {
        BufferedImage b = new BufferedImage(1200, 900, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new java.awt.GradientPaint(300, 200, new Color(0xF2A541), 900, 500, new Color(0xB3261E)));
        g.fillRoundRect(300, 200, 600, 300, 90, 90);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 190));
        g.drawString("Mary", 600 - g.getFontMetrics().stringWidth("Mary") / 2, 420);
        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 90));
        g.drawString("ABARROTES", 600 - g.getFontMetrics().stringWidth("ABARROTES") / 2, 610);
        g.dispose();
        ImageIO.write(b, "png", archivo.toFile());
        return archivo;
    }
}
