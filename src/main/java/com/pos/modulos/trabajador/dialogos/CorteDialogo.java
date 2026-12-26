package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.Turno;
import com.pos.core.service.TurnoService.CorteDesactualizadoException;
import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Desglose;
import com.pos.modulos.comun.Dialogo;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Corte de caja: muestra las cifras del turno, el cajero captura el efectivo contado y se cierra
 * el turno. Si hubo ventas después de abrir el corte, se actualizan las cifras y se pide confirmar.
 */
public class CorteDialogo extends Dialogo<Turno> {

    private final GridPane cifras = new GridPane();
    private final Label esperado = new Label("—");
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
        Label debeHaber = new Label("Debe haber en la caja");
        debeHaber.getStyleClass().add("texto-suave");
        esperado.getStyleClass().add("cifra-grande");
        Desglose desglose = new Desglose("CORTE", "Ver cómo salió", "Ocultar").conTecla();
        desglose.nodos(cifras);
        // La diferencia sale junto a lo contado: la ventana no brinca mientras se escribe
        diferencia.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(contado, Priority.ALWAYS);
        HBox cuenta = new HBox(contado, diferencia);
        cuenta.getStyleClass().add("fila");
        cuenta.setAlignment(Pos.CENTER_LEFT);
        cuerpo.getChildren().addAll(new VBox(debeHaber, esperado), new Label("¿Cuánto efectivo hay en la caja?"), cuenta,
                desglose, cifras);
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
        esperado.setText("—");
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
        renglones = 0;
        fila("Fondo inicial", r.fondoCentavos());
        fila("Efectivo de ventas (sin el cambio)", r.efectivoNetoCentavos());
        fila("Abonos de fiado en efectivo", r.abonosEfectivoCentavos());
        fila("Entradas de dinero", r.entradasCentavos());
        fila("Devoluciones en efectivo", -r.devolucionesCentavos());
        fila("Salidas de dinero (proveedores, gastos, retiros)", -r.salidasCentavos());
        fila("Se vendió en total (" + r.numeroVentas() + (r.numeroVentas() == 1 ? " venta)" : " ventas)"), r.totalVendidoCentavos());
        fila("Con tarjeta (no está en la caja)", r.tarjetaCentavos());
        fila("Con transferencia (no está en la caja)", r.transferenciaCentavos());
        fila("Fiado (no entró dinero)", r.fiadoCentavos());
        fila("Abonos con tarjeta o transferencia (no están en la caja)", r.abonosOtrosCentavos());
        esperado.setText(Dinero.formato(r.esperadoCentavos()));
        resumen = r; // solo con todas las cifras a la vista se puede confirmar contra ellas
        mostrarDiferencia();
    }

    private int renglones;

    /** Un renglón en cero no dice nada: no se muestra. */
    private void fila(String texto, long centavos) {
        if (centavos == 0) {
            return;
        }
        Label valor = new Label(centavos < 0 ? "− " + Dinero.formato(-centavos) : Dinero.formato(centavos));
        valor.getStyleClass().add("cifra");
        cifras.addRow(renglones++, new Label(texto), valor);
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
        Controles.mostrarMensaje(diferencia, c == null || resumen == null ? null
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
