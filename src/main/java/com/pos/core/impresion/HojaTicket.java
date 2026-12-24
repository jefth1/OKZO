package com.pos.core.impresion;

import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.LogoTicket;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.util.List;

/**
 * El ticket dibujado, para una impresora normal (o una térmica con su controlador). Usa el ancho del papel hasta 80 mm:
 * en una hoja carta queda arriba a la izquierda, del tamaño de un ticket.
 */
final class HojaTicket implements Printable {

    private static final double ANCHO_MAXIMO = 80 / 25.4 * 72;

    private final List<LineaTicket> lineas;
    private final int letras;
    private final BufferedImage logo;
    /** Tamaño del logo como parte del ancho del ticket. */
    private final double anchoLogo;

    /** @param logo va hasta arriba, centrado y con sus colores; null = sin logo */
    HojaTicket(LogoTicket logo, List<LineaTicket> lineas, Papel papel) {
        this.lineas = lineas;
        this.letras = papel.letras();
        this.logo = logo == null ? null : Logo.imagen(logo); // completo: esta impresora sí tiene detalle para aprovecharlo
        this.anchoLogo = logo == null ? 0 : Logo.vista(logo, papel).parteDelAncho();
    }

    @Override
    public int print(Graphics g, PageFormat hoja, int pagina) {
        Graphics2D g2 = (Graphics2D) g;
        double ancho = Math.min(hoja.getImageableWidth(), ANCHO_MAXIMO);
        // En una letra monoespaciada, cada letra mide 0.6 de su tamaño
        Font normal = new Font(Font.MONOSPACED, Font.PLAIN, 1).deriveFont((float) (ancho / letras / 0.602));
        double alto = normal.getSize2D() * 1.2;
        double y = 0;
        double altoLogo = logo == null ? 0 : ancho * anchoLogo * logo.getHeight() / logo.getWidth();
        int enPagina = 0;
        g2.translate(hoja.getImageableX(), hoja.getImageableY());
        g2.setColor(Color.BLACK);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (logo != null) {
            if (pagina == 0) {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                AffineTransform donde = AffineTransform.getTranslateInstance(ancho * (1 - anchoLogo) / 2, 0);
                donde.scale(ancho * anchoLogo / logo.getWidth(), altoLogo / logo.getHeight());
                g2.drawImage(logo, donde, null);
            }
            y = altoLogo + alto / 2;
        }
        for (LineaTicket l : lineas) {
            boolean titulo = l.estilo() == Estilo.TITULO;
            double suyo = titulo ? alto * 2 : alto;
            if (y + suyo > hoja.getImageableHeight() && y > 0) {
                enPagina++;
                y = 0;
            }
            y += suyo;
            if (enPagina == pagina) {
                Font f = titulo ? normal.deriveFont(Font.BOLD, normal.getSize2D() * 2)
                        : l.estilo() == Estilo.FUERTE ? normal.deriveFont(Font.BOLD) : normal;
                g2.setFont(f);
                double x = titulo ? Math.max(0, (ancho - g2.getFontMetrics().stringWidth(l.texto())) / 2) : 0;
                g2.drawString(l.texto(), (float) x, (float) (y - suyo * 0.22));
            }
        }
        return pagina <= enPagina ? PAGE_EXISTS : NO_SUCH_PAGE;
    }
}
