package com.pos.core.impresion;

import com.pos.core.model.AjustesTicket;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.service.ValidacionException;
import java.util.ArrayList;
import java.util.List;
import javax.print.Doc;
import javax.print.DocFlavor;
import javax.print.PrintException;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.print.SimpleDoc;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.PrintRequestAttributeSet;
import javax.print.attribute.standard.JobName;
import javax.print.attribute.standard.MediaPrintableArea;

/** Las impresoras instaladas en Windows o Linux, con {@code javax.print}. */
public class ImpresoraSistema implements Impresora {

    private static final System.Logger LOG = System.getLogger(ImpresoraSistema.class.getName());

    @Override
    public List<String> disponibles() {
        List<String> nombres = new ArrayList<>();
        for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) {
            nombres.add(s.getName());
        }
        PrintService suya = PrintServiceLookup.lookupDefaultPrintService();
        if (suya != null && nombres.remove(suya.getName())) {
            nombres.add(0, suya.getName());
        }
        return nombres;
    }

    @Override
    public synchronized void imprimir(AjustesTicket a, List<LineaTicket> lineas, boolean abrirCajon) {
        if (a.papel() == Papel.HOJA && lineas.isEmpty()) {
            return; // una impresora normal no abre el cajón
        }
        PrintService servicio = null;
        for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) {
            if (s.getName().equals(a.impresora())) {
                servicio = s;
            }
        }
        if (servicio == null) {
            throw new ValidacionException("No encontramos la impresora «" + a.impresora() + "» en esta computadora. Revisa que "
                    + "esté conectada, o que el jefe elija otra en Configuración › Ticket.");
        }
        try {
            PrintRequestAttributeSet como = new HashPrintRequestAttributeSet();
            como.add(new JobName("Ticket OKZO", null));
            Doc doc;
            if (a.papel() == Papel.HOJA) {
                DocFlavor dibujado = DocFlavor.SERVICE_FORMATTED.PRINTABLE;
                doc = new SimpleDoc(new HojaTicket(a.logo(), lineas, a.papel()), dibujado, null);
                aprovecharElPapel(servicio, dibujado, como);
            } else {
                doc = new SimpleDoc(EscPos.de(a.logo(), lineas, a.papel(), a.sinAcentos(), abrirCajon),
                        DocFlavor.BYTE_ARRAY.AUTOSENSE, null);
            }
            servicio.createPrintJob().print(doc, como);
        } catch (PrintException e) {
            LOG.log(System.Logger.Level.WARNING, "No se pudo imprimir el ticket", e);
            throw new ValidacionException("La impresora «" + a.impresora() + "» no recibió el ticket. Revisa que esté "
                    + "prendida, conectada y con papel, y vuelve a intentarlo.");
        }
    }

    /** Java deja una pulgada de margen por lado: en papel de ticket no cabría nada. Se usa todo lo que la impresora permite. */
    private static void aprovecharElPapel(PrintService servicio, DocFlavor flavor, PrintRequestAttributeSet como) {
        if (servicio.getSupportedAttributeValues(MediaPrintableArea.class, flavor, null) instanceof MediaPrintableArea[] areas
                && areas.length > 0) {
            como.add(areas[0]);
        }
    }
}
