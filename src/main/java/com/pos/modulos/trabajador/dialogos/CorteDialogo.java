package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.Turno;
import com.pos.core.service.TurnoService;
import com.pos.core.service.TurnoService.CorteDesactualizadoException;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Dialogo;
import javafx.geometry.HPos;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

/**
 * Corte de caja: muestra las cifras del turno, el cajero captura el efectivo contado y se cierra
 * el turno. Si hubo ventas después de abrir el corte, se actualizan las cifras y se pide confirmar.
 */
public class CorteDialogo extends Dialogo<Turno> {

    private final GridPane cifras = new GridPane();
    private final TextField contado = new TextField();
    private final Label diferencia = new Label();
    private ResumenCorte resumen;

    public CorteDialogo() {
        super("Corte de caja");
        tarjeta.getStyleClass().add("dialogo-ancho");
        cifras.getStyleClass().add("rejilla-opciones");
        ColumnConstraints derecha = new ColumnConstraints();
        derecha.setHalignment(HPos.RIGHT); // los importes en columna, alineados a la derecha
        cifras.getColumnConstraints().addAll(new ColumnConstraints(), derecha);
        contado.setPromptText("Efectivo contado en caja");
        contado.textProperty().addListener((o, a, n) -> mostrarDiferencia());
        contado.setOnAction(e -> cerrarTurno());
        diferencia.getStyleClass().add("cifra");
        cuerpo.getChildren().addAll(cifras, new Label("¿Cuánto efectivo hay en la caja?"), contado, diferencia);
        botonCancelar();
        boton("Revisar y cerrar turno  Enter", true, this::cerrarTurno);
    }

    @Override
    protected void alAbrir() {
        cargar();
    }

    private void cargar() {
        // Sin cifras viejas a la vista: si la lectura falla, no se confunden con las vigentes (lo contado se queda)
        resumen = null;
        cifras.getChildren().clear();
        mostrarDiferencia();
        try {
            leerCifras();
        } catch (ValidacionException e) {
            error(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            error("No se pudieron leer las cifras del corte. Presiona «Revisar y cerrar turno» para reintentar "
                    + "o Cancelar para volver a la caja.");
        }
    }

    private void leerCifras() {
        limpiarError();
        ResumenCorte r = Contenedor.turnos().resumen();
        fila(0, "Fondo inicial", r.fondoCentavos());
        fila(1, "Ventas (" + r.numeroVentas() + ")", r.totalVendidoCentavos());
        fila(2, "Efectivo de ventas (sin el cambio)", r.efectivoNetoCentavos());
        fila(3, "Tarjeta", r.tarjetaCentavos());
        fila(4, "Transferencia", r.transferenciaCentavos());
        int n = 5;
        if (r.fiadoCentavos() > 0) {
            fila(n++, "Fiado (no entró dinero)", r.fiadoCentavos());
        }
        fila(n++, "Devoluciones en efectivo", -r.devolucionesCentavos());
        if (r.abonosEfectivoCentavos() > 0) {
            fila(n++, "Abonos de fiado en efectivo", r.abonosEfectivoCentavos());
        }
        if (r.abonosOtrosCentavos() > 0) {
            fila(n++, "Abonos con tarjeta o transferencia (no están en la caja)", r.abonosOtrosCentavos());
        }
        if (r.entradasCentavos() > 0) {
            fila(n++, "Entradas de dinero", r.entradasCentavos());
        }
        if (r.salidasCentavos() > 0) {
            fila(n++, "Salidas de dinero (proveedores, gastos, retiros)", -r.salidasCentavos());
        }
        Label esperado = new Label(Dinero.formato(r.esperadoCentavos()));
        esperado.getStyleClass().add("cifra-grande");
        cifras.addRow(n, new Label("Efectivo esperado"), esperado);
        resumen = r; // solo con todas las cifras a la vista se puede confirmar contra ellas
        mostrarDiferencia();
    }

    private void fila(int n, String texto, long centavos) {
        Label valor = new Label(centavos < 0 ? "− " + Dinero.formato(-centavos) : Dinero.formato(centavos));
        valor.getStyleClass().add("cifra");
        cifras.addRow(n, new Label(texto), valor);
    }

    private Long leerContado() {
        try {
            return Dinero.aCentavos(contado.getText());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void mostrarDiferencia() {
        Long c = leerContado();
        diferencia.setText(c == null || resumen == null ? ""
                : "Diferencia: " + TurnoService.textoDiferencia(c - resumen.esperadoCentavos()));
    }

    private void cerrarTurno() {
        if (resumen == null) {
            cargar(); // las cifras no cargaron: se reintenta y se muestra el motivo si vuelve a fallar
            return;
        }
        Long c = leerContado();
        if (c == null) {
            error("Escribe el efectivo contado en pesos, por ejemplo 1520.50.");
            return;
        }
        // Confirmación explícita con las cifras: un Enter al terminar de capturar no cierra el turno solo
        ResumenCorte visto = resumen;
        String explicacion = "Vas a cerrar el turno con " + Dinero.formato(c) + " contados. Efectivo esperado: "
                + Dinero.formato(visto.esperadoCentavos()) + ". Diferencia: "
                + TurnoService.textoDiferencia(c - visto.esperadoCentavos())
                + ". Después de cerrar ya no se pueden registrar ventas en este turno.";
        new ConfirmacionDialogo("¿Cerrar el turno?", explicacion, "Cerrar turno")
                .mostrar(capas(), ok -> confirmado(visto, c));
    }

    private void confirmado(ResumenCorte visto, long c) {
        Turno cerrado;
        try {
            limpiarError();
            cerrado = Contenedor.turnos().cerrar(visto, c);
        } catch (CorteDesactualizadoException e) {
            cargar(); // cifras al día; el cajero revisa y confirma otra vez
            if (resumen != null) {
                error(e.getMessage()); // solo con las cifras nuevas a la vista; si no, queda el aviso de la lectura
            }
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            // El cierre y su lectura van en una sola transacción, que se deshizo: el turno sigue abierto
            e.printStackTrace();
            error("No se pudo cerrar el turno por un problema técnico; sigue abierto. Vuelve a intentarlo.");
            return;
        }
        aceptar(cerrado); // fuera del try: el turno ya se cerró (la caja sigue con el respaldo y la apertura)
    }

    @Override
    protected Node enfoqueInicial() {
        return contado;
    }
}
