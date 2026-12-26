package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Paquete;
import com.pos.core.model.Producto;
import com.pos.core.service.PaqueteService;
import com.pos.core.service.ProductoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.Dialogo;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.FlowPane;

/** Alta o edición de un paquete: cómo se llama, cuántas piezas trae, a cómo se vende y su código. */
public class PaqueteDialogo extends Dialogo<Paquete> {

    private final Producto producto;
    private final Paquete actual;
    private final boolean veCostos;
    private final TextField nombre = new TextField();
    private final TextField piezas = new TextField();
    private final TextField precio = new TextField();
    private final TextField codigo = new TextField();
    private final Label cuenta = new Label();

    /** @param actual null para dar de alta */
    public PaqueteDialogo(Producto producto, Paquete actual, boolean veCostos) {
        super(actual == null ? "Nuevo paquete" : "Editar paquete");
        this.producto = producto;
        this.actual = actual;
        this.veCostos = veCostos;
        limitar(nombre, PaqueteService.MAX_NOMBRE);
        limitar(codigo, ProductoService.MAX_CODIGO);
        piezas.setTextFormatter(Controles.soloDigitos(3));
        nombre.setPromptText("Por ejemplo: Six");
        piezas.setPromptText("Por ejemplo: 6");
        precio.setPromptText("En pesos, por ejemplo 100");
        recibeCodigos(codigo).setPromptText("Escanéalo; vacío si no tiene");
        FlowPane comunes = new FlowPane();
        comunes.getStyleClass().add("opciones");
        for (String n : new String[] {"Six", "Doce", "Caja", "Cajetilla", "Paquete"}) {
            Button b = new Button(n);
            b.getStyleClass().add("chip");
            b.setOnAction(e -> {
                nombre.setText(n);
                if (piezas.getText().isBlank()) {
                    piezas.setText(n.equals("Six") ? "6" : n.equals("Doce") ? "12" : "");
                }
                (piezas.getText().isBlank() ? piezas : precio).requestFocus();
            });
            comunes.getChildren().add(b);
        }
        if (actual != null) {
            nombre.setText(actual.nombre());
            piezas.setText(Integer.toString(actual.piezas()));
            precio.setText(Campos.montoParaEditar(actual.precioCentavos()));
            codigo.setText(actual.codigoBarras() == null ? "" : actual.codigoBarras());
        }
        nombre.setOnAction(e -> piezas.requestFocus());
        piezas.setOnAction(e -> precio.requestFocus());
        precio.setOnAction(e -> codigo.requestFocus());
        codigo.setOnAction(e -> guardar()); // el lector termina con Enter
        piezas.textProperty().addListener((o, a, n) -> mostrarCuenta());
        precio.textProperty().addListener((o, a, n) -> mostrarCuenta());
        cuenta.setWrapText(true);
        cuenta.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        cuerpo.getChildren().addAll(Campos.campo("¿Cómo se llama?", nombre), comunes,
                Campos.campo("¿Cuántas piezas de «" + producto.nombre() + "» trae?", piezas),
                Campos.campo("Precio del paquete", precio), cuenta,
                Campos.campo("Código de barras del paquete", codigo,
                        new Label("El que trae impreso el paquete, distinto al de la pieza.")));
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
        mostrarCuenta();
    }

    private static void limitar(TextField campo, int maximo) {
        campo.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() <= maximo ? c : null));
    }

    /** Lo que sale cada pieza, al centavo (medio centavo hacia arriba). */
    static long porPieza(long precioCentavos, int piezas) {
        return (precioCentavos * 2 + piezas) / (2L * piezas);
    }

    /** La cuenta que haría el jefe: en cuánto sale cada pieza, cuánto ahorra el cliente y si se vende perdiendo. */
    private void mostrarCuenta() {
        cuenta.getStyleClass().setAll("label", "texto-suave");
        long p;
        int n;
        try {
            p = Dinero.aCentavos(precio.getText());
            n = Integer.parseInt(piezas.getText().trim());
        } catch (IllegalArgumentException e) {
            p = 0;
            n = 0;
        }
        if (p <= 0 || n < 2) {
            cuenta.setText("La pieza suelta se vende a " + Dinero.formato(producto.precioCentavos()) + ".");
            return;
        }
        long sueltas = producto.precioCentavos() * n;
        if (veCostos && producto.costoCentavos() > 0 && p < producto.costoCentavos() * n) {
            cuenta.getStyleClass().setAll("label", "etiqueta-stock-bajo");
            cuenta.setText("Ojo: esas " + n + " piezas te cuestan " + Dinero.formato(producto.costoCentavos() * n)
                    + ". A este precio pierdes.");
            return;
        }
        cuenta.setText("Cada pieza sale en " + Dinero.formato(porPieza(p, n)) + ". Sueltas serían " + Dinero.formato(sueltas)
                + (p < sueltas ? ": el cliente ahorra " + Dinero.formato(sueltas - p) + "."
                        : p > sueltas ? ": el paquete sale más caro que comprarlas sueltas." : ", lo mismo."));
    }

    /** Con el foco en cualquier campo, el código del paquete cae en el suyo. */
    @Override
    protected boolean alEscanear(String leido) {
        if (!codigo.getText().isBlank() && !codigo.getText().trim().equals(leido)) {
            return false;
        }
        codigo.setText(leido);
        return true;
    }

    /** Un código que no cuadra, o un paquete que se vende perdiendo o más caro que suelto: casi siempre está mal escrito. */
    private List<Duda> dudas(int cuantas, long precioCentavos) {
        List<Duda> dudas = new ArrayList<>();
        String suCodigo = Campos.dudaDeCodigo(codigo, actual == null ? null : actual.codigoBarras());
        if (suCodigo != null) {
            dudas.add(new Duda(suCodigo, codigo));
        }
        long suCosto = veCostos ? producto.costoCentavos() * cuantas : 0;
        long sueltas = producto.precioCentavos() * cuantas;
        if (actual != null && actual.piezas() == cuantas && actual.precioCentavos() == precioCentavos) {
            return dudas; // así estaba
        }
        if (precioCentavos < suCosto) {
            dudas.add(new Duda("Esas " + cuantas + " piezas cuestan " + Dinero.formato(suCosto)
                    + " y el paquete se vendería a " + Dinero.formato(precioCentavos) + ".", precio));
        } else if (precioCentavos > sueltas) {
            dudas.add(new Duda("El paquete sale más caro que comprar las " + cuantas + " piezas sueltas ("
                    + Dinero.formato(sueltas) + ").", precio));
        }
        return dudas;
    }

    private void guardar() {
        Paquete hecho;
        try {
            limpiarError();
            if (piezas.getText().isBlank()) {
                throw new CampoInvalido(piezas, "Escribe cuántas piezas trae.");
            }
            int cuantas = Integer.parseInt(piezas.getText().trim());
            long precioCentavos = Campos.leerMonto(precio, "el precio del paquete", null);
            if (!confirmado(dudas(cuantas, precioCentavos))) {
                return;
            }
            hecho = Contenedor.paquetes().guardar(actual, new Paquete(0, producto.id(), nombre.getText(), cuantas,
                    precioCentavos, codigo.getText()));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola
            error("No se pudo guardar por un problema técnico; no se cambió nada. Vuelve a intentarlo.");
            return;
        }
        aceptar(hecho);
    }

    @Override
    protected Node enfoqueInicial() {
        return nombre;
    }
}
