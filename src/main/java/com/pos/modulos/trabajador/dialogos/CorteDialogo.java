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
        resumen = null;
        intentar(() -> {
            resumen = Contenedor.turnos().resumen();
            cifras.getChildren().clear();
            fila(0, "Fondo inicial", resumen.fondoCentavos());
            fila(1, "Ventas (" + resumen.numeroVentas() + ")", resumen.totalVendidoCentavos());
            fila(2, "Efectivo de ventas (sin el cambio)", resumen.efectivoNetoCentavos());
            fila(3, "Tarjeta", resumen.tarjetaCentavos());
            fila(4, "Transferencia", resumen.transferenciaCentavos());
            fila(5, "Devoluciones en efectivo", -resumen.devolucionesCentavos());
            Label esperado = new Label(Dinero.formato(resumen.esperadoCentavos()));
            esperado.getStyleClass().add("cifra-grande");
            cifras.addRow(6, new Label("Efectivo esperado"), esperado);
            mostrarDiferencia();
        });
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
        try {
            limpiarError();
            aceptar(Contenedor.turnos().cerrar(visto.turnoId(), c, visto.esperadoCentavos()));
        } catch (CorteDesactualizadoException e) {
            cargar(); // cifras al día; el cajero revisa y confirma otra vez
            error(e.getMessage());
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return contado;
    }
}
