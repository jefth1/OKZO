package com.pos.core.impresion;

import com.pos.core.impresion.LineaTicket.Estilo;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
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

    HojaTicket(List<LineaTicket> lineas, int letras) {
        this.lineas = lineas;
        this.letras = letras;
    }

    @Override
    public int print(Graphics g, PageFormat hoja, int pagina) {
        Graphics2D g2 = (Graphics2D) g;
        double ancho = Math.min(hoja.getImageableWidth(), ANCHO_MAXIMO);
        // En una letra monoespaciada, cada letra mide 0.6 de su tamaño
        Font normal = new Font(Font.MONOSPACED, Font.PLAIN, 1).deriveFont((float) (ancho / letras / 0.602));
        double alto = normal.getSize2D() * 1.2;
        double y = 0;
        int enPagina = 0;
        g2.translate(hoja.getImageableX(), hoja.getImageableY());
        g2.setColor(Color.BLACK);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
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
