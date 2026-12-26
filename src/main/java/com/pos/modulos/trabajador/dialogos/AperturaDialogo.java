package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Caja.Turno;
import com.pos.core.service.TurnoService;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Apertura de caja: fondo inicial en efectivo. Sin turno abierto no se puede vender. */
public class AperturaDialogo extends Dialogo<Turno> {

    private final TextField fondo = new TextField();

    public AperturaDialogo() {
        super("Abrir caja");
        Label ayuda = new Label("Cuenta el efectivo con el que empiezas el turno (fondo de cambio).");
        ayuda.getStyleClass().add("texto-suave");
        ayuda.setWrapText(true);
        fondo.setPromptText("Fondo inicial, por ejemplo 500");
        fondo.setOnAction(e -> abrir());
        cuerpo.getChildren().addAll(ayuda, fondo);
        // Única salida además de abrir la caja (la barra superior queda bloqueada mientras tanto)
        // Si la sesión no se puede cerrar (la venta en curso no se pudo pausar), la apertura sigue aquí
        if (com.pos.core.session.Sesion.vigente().map(s -> s.usuario().esJefe()).orElse(false)) {
            // El jefe llegó desde su panel: puede volver sin abrir la caja (al regresar, la apertura sigue aquí)
            boton("Panel del jefe", false, Navegador::irAlPanel);
            tarjeta.getStyleClass().add("dialogo-ancho"); // tres botones completos con letra grande
        }
        boton("Cerrar sesión", false, () -> {
            if (Navegador.cerrarSesion()) {
                cerrar(); // libera sus listeners de la ventana (la pantalla ya cambió al login)
            } else {
                error("No se pudo cerrar sesión: la venta en curso no se pudo guardar. "
                        + "Abre la caja para cobrarla o cancelarla.");
            }
        });
        boton("Abrir caja  Enter", true, this::abrir);
    }

    private void abrir() {
        intentar(() -> {
            long centavos;
            try {
                centavos = fondo.getText().isBlank() ? 0 : Dinero.aCentavos(fondo.getText());
            } catch (IllegalArgumentException e) {
                error("Escribe el fondo en pesos, por ejemplo 500 o 500.50.");
                return;
            }
            // Un Enter por costumbre abriría en ceros y el corte saldría con sobrante (escribir 0 sí es a propósito)
            if (!confirmado(fondo.getText().isBlank() ? "Vas a abrir la caja sin nada de cambio." : null, fondo)) {
                return;
            }
            try {
                aceptar(Contenedor.turnos().abrir(centavos));
            } catch (TurnoService.TurnoYaAbiertoException e) {
                // Otra ventana lo abrió mientras tanto: se sigue vendiendo en ese turno (no se pide otro fondo)
                Contenedor.turnos().abierto().ifPresentOrElse(this::aceptar, () -> error(e.getMessage()));
            }
        });
    }

    /** Sin turno no se puede vender: este diálogo no se descarta con Esc (para salir: Cerrar sesión). */
    @Override
    protected boolean cerrablePorEsc() {
        return false;
    }

    @Override
    protected Node enfoqueInicial() {
        return fondo;
    }
}
