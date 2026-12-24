package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Contacto;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.DiasVisita;
import com.pos.core.service.DirectorioService;
import com.pos.modulos.comun.Dialogo;
import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Alta o edición de un proveedor o cliente: nombre, teléfono y notas; del proveedor, también los días que viene; del
 * cliente, si se le fía y hasta cuánto.
 */
public class ContactoDialogo extends Dialogo<Contacto> {

    private final DirectorioService servicio;
    private final Contacto actual;
    /** Como estaba al abrir (o al último aviso de cambio): el servicio lo compara con lo guardado. */
    private Contacto original;
    private final TextField nombre = new TextField();
    private final TextField telefono = new TextField();
    private final TextField notas = new TextField();
    /** Un botón por día, de lunes a domingo; vacío en clientes. */
    private final Map<DayOfWeek, ToggleButton> dias = new EnumMap<>(DayOfWeek.class);
    private final boolean esProveedor;
    private final CheckBox seLeFia = new CheckBox("Se le puede fiar");
    private final TextField limite = new TextField();

    /**
     * @param singular "proveedor" o "cliente"
     * @param actual   null para dar de alta
     */
    public ContactoDialogo(DirectorioService servicio, String singular, Contacto actual) {
        super((actual == null ? "Nuevo " : "Editar ") + singular);
        this.servicio = servicio;
        this.actual = actual;
        this.original = actual;
        nombre.setPromptText(singular.equals("proveedor") ? "Por ejemplo: Distribuidora del Golfo" : "Por ejemplo: Doña Lupe");
        telefono.setPromptText("Opcional, por ejemplo 833 123 4567");
        esProveedor = singular.equals("proveedor");
        notas.setPromptText(esProveedor ? "Opcional: nombre del vendedor, horario, lo que sirva"
                : "Opcional: dirección, lo que sirva");
        limitar(nombre, DirectorioService.MAX_NOMBRE);
        limitar(telefono, DirectorioService.MAX_TELEFONO);
        limitar(notas, DirectorioService.MAX_NOTAS);
        if (actual != null) {
            nombre.setText(actual.nombre());
            telefono.setText(actual.telefono());
            notas.setText(actual.notas());
        }
        for (TextField campo : List.of(nombre, telefono, notas)) {
            campo.setOnAction(e -> guardar());
        }
        cuerpo.getChildren().addAll(Campos.campo("Nombre", nombre), Campos.campo("Teléfono", telefono));
        if (esProveedor) {
            tarjeta.getStyleClass().add("dialogo-ancho"); // los siete días en un renglón
            FlowPane botones = new FlowPane();
            botones.getStyleClass().add("opciones");
            for (DayOfWeek d : DayOfWeek.values()) {
                ToggleButton b = new ToggleButton(DiasVisita.corto(d));
                b.getStyleClass().add("chip");
                dias.put(d, b);
                botones.getChildren().add(b);
            }
            mostrarDias(actual == null ? DiasVisita.NINGUNO : actual.diasVisita());
            cuerpo.getChildren().add(Campos.campo("¿Qué días viene?", botones,
                    new Label("Opcional. OKZO te avisa en Inicio el día que le toca.")));
        }
        cuerpo.getChildren().add(Campos.campo("Notas", notas));
        if (!esProveedor) {
            Cuenta cuenta = actual == null ? null : Contenedor.fiado().cuenta(actual.id());
            seLeFia.setSelected(cuenta != null && cuenta.autorizado());
            limite.setText(cuenta == null || cuenta.limiteCentavos() == null ? ""
                    : Campos.montoParaEditar(cuenta.limiteCentavos()));
            limite.setPromptText("En pesos; vacío = sin límite");
            limite.setOnAction(e -> guardar());
            VBox campoLimite = Campos.campo("¿Hasta cuánto puede deber?", limite,
                    new Label("Caja pide tu contraseña si se pasa. Tus cajeros solo pueden fiar a quien marques aquí."));
            campoLimite.visibleProperty().bind(seLeFia.selectedProperty());
            campoLimite.managedProperty().bind(seLeFia.selectedProperty());
            cuerpo.getChildren().addAll(seLeFia, campoLimite);
        }
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    private static void limitar(TextField campo, int maximo) {
        campo.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= maximo ? c : null));
    }

    private int diasElegidos() {
        return DiasVisita.de(dias.entrySet().stream().filter(e -> e.getValue().isSelected()).map(Map.Entry::getKey).toList());
    }

    private void mostrarDias(int valor) {
        dias.forEach((dia, boton) -> boton.setSelected(DiasVisita.dias(valor).contains(dia)));
    }

    private void guardar() {
        try {
            limpiarError();
            Supplier<Contacto> datos = () -> actual == null
                    ? servicio.crear(nombre.getText(), telefono.getText(), notas.getText(), diasElegidos())
                    : servicio.editar(actual.id(), original, nombre.getText(), telefono.getText(), notas.getText(),
                            diasElegidos());
            aceptar(esProveedor ? datos.get() : Contenedor.fiado().guardarCliente(datos, seLeFia.isSelected(),
                    limite.getText().isBlank() ? null : Campos.leerMonto(limite, "el límite", null)));
        } catch (Campos.CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (DirectorioService.ContactoDesactualizadoException e) {
            // Lo que el jefe no tocó toma el valor nuevo; lo que tocó se conserva para que lo revise
            Contacto vigente = e.vigente();
            java.util.List<String> ambos = new java.util.ArrayList<>();
            sincronizar(nombre, original.nombre(), vigente.nombre(), "el nombre", ambos);
            sincronizar(telefono, original.telefono(), vigente.telefono(), "el teléfono", ambos);
            sincronizar(notas, original.notas(), vigente.notas(), "las notas", ambos);
            if (vigente.diasVisita() != original.diasVisita()) {
                if (diasElegidos() == original.diasVisita()) {
                    mostrarDias(vigente.diasVisita());
                } else {
                    ambos.add("los días de visita");
                }
            }
            original = vigente;
            error(e.getMessage() + (ambos.isEmpty()
                    ? " El formulario ya muestra esos cambios. Después guarda otra vez."
                    : " Revisa " + String.join(" y ", ambos) + ". Después guarda otra vez."));
        } catch (com.pos.core.service.ValidacionException e) {
            error(e.getMessage());
        }
    }

    private static void sincronizar(TextField campo, String antes, String ahora, String nombre, java.util.List<String> ambos) {
        if (antes.equals(ahora)) {
            return;
        }
        if (campo.getText().trim().equals(antes)) {
            campo.setText(ahora);
        } else {
            ambos.add(nombre);
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return nombre;
    }
}
