package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.AltaPendiente;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.ProductoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Desglose;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Elegible;
import java.util.List;
import java.util.Objects;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Alta o edición de un producto, con su precio de mayoreo, sus paquetes y su categoría. La existencia no se edita aquí: al
 * dar de alta se captura la inicial (entra como movimiento ENTRADA); después cambia con una entrada o un ajuste.
 *
 * <p>Un cajero (G3c) solo puede cambiar lo que el jefe le permite ({@link Alcance}); lo demás se ve en gris. Su alta
 * queda por aprobar. El jefe abre un producto por aprobar en modo «Revisar y aprobar», con lo que llegó con el alta.
 */
public class ProductoDialogo extends Dialogo<Producto> {

    /**
     * Qué puede cambiar quien abre el formulario. El servicio lo vuelve a exigir campo por campo.
     *
     * @param datos    nombre, código, categoría, proveedor y mínimo («Alta y edición de productos»)
     * @param precios  precio, costo, unidad, mayoreo y paquetes («Cambiar precios y costos»)
     * @param veCostos ve el costo (sin él, el campo no se muestra y el servicio conserva el guardado)
     * @param entradas captura lo que llegó con el alta («Registrar entradas»)
     */
    public record Alcance(boolean jefe, boolean datos, boolean precios, boolean veCostos, boolean entradas) {

        public static final Alcance JEFE = new Alcance(true, true, true, true, true);
    }

    private final Producto actual;
    private final Alcance alcance;
    /** Lo que propuso el cajero, si el jefe está revisando un producto por aprobar (null si no). */
    private final AltaPendiente pendiente;
    /** ¿Puede cambiar precio y unidad? Con su permiso o, en una propuesta (alta o por aprobar), con el de datos. */
    private final boolean puedePrecio;
    /**
     * Datos del producto como estaban al abrir (o al último aviso de cambio). El servicio los compara con
     * lo guardado: si otra ventana lo cambió, no se pisa su cambio.
     */
    private DatosProducto original;
    /** Lo que se vio al abrir: contra eso se nota un dedazo. */
    private final DatosProducto alAbrir;
    /**
     * En qué unidad está pensado el valor de cada campo numérico (precio, costo, mínimo): la del producto
     * al abrir, la elegida cuando el jefe lo escribió, la de la otra ventana si se adoptó de ella, o la
     * unidad en que el jefe lo confirmó. Regla única: al guardar, todo valor cuya unidad no sea la que se
     * va a guardar necesita confirmación explícita en ESA unidad. Así no importa el orden de conflictos,
     * cambios de unidad o rechazos del servicio.
     */
    private final java.util.Map<TextField, Unidad> unidadDe = new java.util.HashMap<>();
    /** Unidad en la que se mostró la confirmación pendiente (null si no se ha mostrado). */
    private Unidad confirmacionMostradaEn;
    /**
     * Parte del aviso que describe el conflicto con la otra ventana (qué cambió, qué revisar fuera de las
     * unidades). Se conserva hasta el siguiente Guardar; la parte de valores por unidad se recalcula sola.
     */
    private String avisoConflicto;
    /** ¿El mensaje visible lo compone {@link #actualizarAviso()}? (Si no, es otro error y no se toca.) */
    private boolean avisoCompuesto;
    /** Mientras el propio formulario cambia un campo (no cuenta como captura del jefe). */
    private boolean sincronizando;
    private final TextField codigo = new TextField();
    private final TextField nombre = new TextField();
    /** Lo que no hace falta para empezar a venderlo. */
    private final Desglose masDatos;
    private final ComboBox<Elegible> categoria = new ComboBox<>();
    private final ComboBox<Elegible> proveedor = new ComboBox<>();
    private final ToggleGroup unidad = new ToggleGroup();
    private final ToggleButton pieza = new ToggleButton("Pieza");
    private final ToggleButton kilo = new ToggleButton("Kilo (granel)");
    private final TextField precio = new TextField();
    private final TextField costo = new TextField();
    private final Label margen = new Label();
    private final TextField minimo = new TextField();
    private final TextField mayoreo = new TextField();
    private final TextField inicial = new TextField();
    private final Label ayudaUnidad = new Label();
    private final Label etiquetaPrecio = new Label();
    private final Label etiquetaCosto = new Label();
    private final Label etiquetaMinimo = new Label();
    private final Label etiquetaMayoreo = new Label();
    /** A dónde vuelve el foco al cerrar una ventana que se abrió desde aquí (null: donde empieza). */
    private Node volverA;
    private final CheckBox alcohol = new CheckBox("Es bebida alcohólica (Caja no la vende fuera del horario permitido)");

    /**
     * @param actual       null para dar de alta
     * @param unidadFija   el producto ya tiene movimientos: su unidad no se puede cambiar
     */
    public ProductoDialogo(Producto actual, List<Categoria> categorias, List<Proveedor> proveedores, boolean unidadFija) {
        this(actual, categorias, proveedores, unidadFija, Alcance.JEFE, null);
    }

    /**
     * @param alcance   qué puede cambiar quien lo abre
     * @param pendiente lo que propuso el cajero: el jefe revisa y aprueba (null para dar de alta o editar)
     */
    public ProductoDialogo(Producto actual, List<Categoria> categorias, List<Proveedor> proveedores, boolean unidadFija,
                           Alcance alcance, AltaPendiente pendiente) {
        super(pendiente != null ? "Revisar y aprobar producto" : actual == null ? "Nuevo producto" : "Editar producto");
        this.actual = actual;
        this.alcance = Objects.requireNonNull(alcance, "alcance");
        this.pendiente = actual == null ? null : pendiente;
        this.puedePrecio = alcance.jefe() || alcance.precios()
                || (alcance.datos() && (actual == null || actual.porAprobar()));
        this.original = actual == null ? null : DatosProducto.de(actual);
        this.alAbrir = original;
        this.masDatos = new Desglose("PRODUCTO", alcance.precios() ? "Más datos: mayoreo, paquetes, categoría…"
                : "Más datos: categoría, proveedor…", "Menos datos").conTecla();
        tarjeta.getStyleClass().add("dialogo-ancho");

        recibeCodigos(codigo).setPromptText("Escanéalo o escríbelo; vacío si no tiene");
        nombre.setPromptText("Por ejemplo: Leche entera 1 L");
        precio.setPromptText("Por ejemplo 29.50");
        costo.setPromptText("A cuánto lo compras (opcional)");
        mayoreo.setPromptText("Vacío si no tiene");

        llenar(categoria, "Sin categoría", categorias.stream().map(c -> new Elegible(c.id(), c.nombre())).toList(),
                actual == null ? null : actual.categoriaId());
        llenar(proveedor, "Sin proveedor", proveedores.stream().map(p -> new Elegible(p.id(), p.nombre())).toList(),
                actual == null ? null : actual.proveedorId());

        pieza.setUserData(Unidad.PIEZA);
        kilo.setUserData(Unidad.KG);
        BotonTecla.ponerEn(pieza, "F5").getStyleClass().add("chip");
        BotonTecla.ponerEn(kilo, "F6").getStyleClass().add("chip");
        pieza.setToggleGroup(unidad);
        kilo.setToggleGroup(unidad);
        Controles.evitarDeseleccion(unidad);
        unidad.selectToggle(actual != null && actual.unidad() == Unidad.KG ? kilo : pieza);
        fijarUnidad(unidadFija);
        unidad.selectedToggleProperty().addListener((o, a, n) -> {
            actualizarEjemplos();
            if (!sincronizando) {
                alCambiarUnidad();
            }
        });

        if (actual != null) {
            codigo.setText(Objects.requireNonNullElse(actual.codigoBarras(), ""));
            nombre.setText(actual.nombre());
            precio.setText(Campos.montoParaEditar(actual.precioCentavos()));
            costo.setText(actual.costoCentavos() == 0 ? "" : Campos.montoParaEditar(actual.costoCentavos()));
            minimo.setText(actual.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(actual.unidad(), actual.stockMinimo()));
            mayoreo.setText(monto(actual.mayoreoCentavos()));
            alcohol.setSelected(actual.esAlcohol());
        }
        precio.textProperty().addListener((o, a, n) -> actualizarMargen());
        costo.textProperty().addListener((o, a, n) -> actualizarMargen());
        // El costo que capturó el cajero con la mercancía, a la vista: se aprueba exactamente lo que el jefe ve
        if (this.pendiente != null && actual.costoCentavos() == 0 && this.pendiente.costoUnitarioCentavos() != null
                && this.pendiente.unidad() == actual.unidad()) {
            costo.setText(Campos.montoParaEditar(this.pendiente.costoUnitarioCentavos()));
        }
        // Lo que el jefe escribe está pensado en la unidad elegida en ese momento
        if (this.pendiente != null && this.pendiente.cantidad() > 0) {
            inicial.setText(Campos.cantidadParaEditar(this.pendiente.unidad(), this.pendiente.cantidad()));
        }
        for (TextField campo : numericos()) {
            unidadDe.put(campo, campo == inicial && this.pendiente != null ? this.pendiente.unidad()
                    : actual != null ? actual.unidad() : unidadElegida());
            campo.textProperty().addListener((o, a, n) -> {
                if (!sincronizando) {
                    unidadDe.put(campo, unidadElegida());
                    marcar();
                    if (avisoCompuesto) {
                        actualizarAviso(); // el aviso nunca muestra un valor que ya se corrigió
                    }
                }
            });
        }
        actualizarMargen();
        actualizarEjemplos();
        margen.setWrapText(true);

        // El lector de códigos manda Enter al final: en el código, Enter pasa al nombre (no guarda a medias)
        codigo.setOnAction(e -> nombre.requestFocus());
        for (TextField campo : List.of(nombre, precio, costo, minimo, mayoreo, inicial)) {
            // Al aprobar, Enter lleva primero a la marca de alcohol (para verla antes de aprobar); Enter ahí aprueba
            campo.setOnAction(e -> {
                if (pendiente != null) {
                    alcohol.requestFocus();
                } else {
                    guardar();
                }
            });
        }
        HBox chips = new HBox(pieza, kilo);
        chips.getStyleClass().add("fila");
        GridPane rejilla = new GridPane();
        rejilla.getStyleClass().add("rejilla-formulario");
        for (int i = 0; i < 2; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(50);
            col.setHgrow(Priority.ALWAYS);
            rejilla.getColumnConstraints().add(col);
        }
        Label explicacion = new Label(explicacion());
        explicacion.setWrapText(true);
        explicacion.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        explicacion.getStyleClass().add(pendiente != null || (!alcance.jefe() && actual == null)
                ? "mensaje-aviso" : "texto-suave");
        if (!explicacion.getText().isEmpty()) {
            cuerpo.getChildren().add(explicacion);
        }
        rejilla.add(Campos.campo("Código de barras", codigo), 0, 0);
        rejilla.add(Campos.campo("Nombre", nombre), 1, 0);
        rejilla.add(Campos.campo("Se vende por", chips, ayudaUnidad), 0, 2, 2, 1);
        ayudaUnidad.setWrapText(true);
        rejilla.add(conEtiqueta(etiquetaPrecio, precio), 0, 3);
        if (alcance.veCostos()) { // sin costos: ni el campo ni la ganancia (el servicio conserva el costo guardado)
            rejilla.add(conEtiqueta(etiquetaCosto, costo), 1, 3);
            rejilla.add(margen, 0, 4, 2, 1); // la ganancia, junto al costo con el que se calcula
        }
        // La marca de alcohol va junto al precio y la unidad: es lo que el jefe revisa al aprobar
        if (pendiente != null) {
            Label revisaMarca = new Label("Revisa la marca: Enter en un campo te trae aquí y Enter otra vez aprueba.");
            revisaMarca.getStyleClass().add("texto-suave");
            revisaMarca.setWrapText(true);
            revisaMarca.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            rejilla.add(new javafx.scene.layout.VBox(alcohol, revisaMarca), 0, 5, 2, 1);
        } else {
            rejilla.add(alcohol, 0, 5, 2, 1);
        }
        Button nuevaCategoria = new Button("Nueva…");
        nuevaCategoria.setOnAction(e -> nuevaCategoria());
        HBox conNueva = new HBox(categoria);
        conNueva.getStyleClass().add("fila");
        HBox.setHgrow(categoria, Priority.ALWAYS);
        if (alcance.jefe()) {
            conNueva.getChildren().add(nuevaCategoria);
        }
        javafx.scene.layout.VBox suCategoria = Campos.campo("Categoría", conNueva);
        javafx.scene.layout.VBox suProveedor = Campos.campo("Proveedor", proveedor, proveedores.isEmpty()
                ? new Label("Aún no hay proveedores: se agregan en la sección Proveedores.") : null);
        javafx.scene.layout.VBox suMinimo = conEtiqueta(etiquetaMinimo, minimo);
        rejilla.add(masDatos, 0, 8, 2, 1);
        rejilla.add(suCategoria, 0, 9);
        rejilla.add(suProveedor, 1, 9);
        rejilla.add(suMinimo, 0, 10);
        masDatos.nodos(suCategoria, suProveedor, suMinimo);
        if (alcance.precios()) {
            javafx.scene.layout.VBox suMayoreo = conEtiqueta(etiquetaMayoreo, mayoreo);
            rejilla.add(suMayoreo, 1, 10);
            masDatos.nodos(suMayoreo);
            if (actual != null && pendiente == null) {
                Button paquetes = new Button("Paquetes (six, caja…)");
                paquetes.disableProperty().bind(kilo.selectedProperty()); // lo que va por kilo no lleva paquetes
                paquetes.setOnAction(e -> {
                    volverA = paquetes;
                    new PaquetesDialogo(actual, alcance.veCostos()).mostrar(capas(), nada -> { });
                });
                rejilla.add(paquetes, 0, 11);
                masDatos.nodos(paquetes);
            }
        }
        if (pendiente != null) {
            rejilla.add(Campos.campo("Lo que llegó con el alta", inicial, new Label(pendiente.cantidad() > 0
                    ? "Lo capturó " + pendiente.propuestoPor() + ". Entra al inventario al aprobar."
                    : "No capturó mercancía. Si llegó, escríbela: entra al inventario al aprobar.")), 0, 7, 2, 1);
        } else if (actual == null && alcance.jefe()) {
            rejilla.add(Campos.campo("Existencia inicial", inicial,
                    new Label("Lo que tienes hoy en tienda. Después cambia con «Registrar entrada».")), 0, 7, 2, 1);
        } else if (actual == null && alcance.entradas()) {
            rejilla.add(Campos.campo("Lo que llegó", inicial,
                    new Label("Queda pendiente: entra al inventario cuando el jefe apruebe el producto.")), 0, 7, 2, 1);
        } else if (actual == null) {
            Label sinEntradas = new Label("La mercancía la registra el jefe al aprobarlo.");
            sinEntradas.getStyleClass().add("texto-suave");
            sinEntradas.setWrapText(true);
            rejilla.add(Campos.campo("Existencia", sinEntradas), 0, 7, 2, 1);
        } else {
            Label existencia = new Label(actual.unidad().formato(actual.existencia()));
            existencia.getStyleClass().add("cifra");
            rejilla.add(Campos.campo("Existencia", existencia,
                    new Label("Cambia con «Registrar entrada» o «Ajustar existencia».")), 0, 7, 2, 1);
        }
        if (!alcance.datos()) {
            alcohol.setDisable(true); // marcar alcohol es dato del producto («Alta y edición»)
        }
        if (!alcance.jefe() && actual != null && actual.esAlcohol()) {
            // El cajero puede marcar un producto como alcohol, nunca quitar la marca
            alcohol.setDisable(true);
            Label soloJefe = new Label("Solo el jefe puede quitar esta marca.");
            soloJefe.getStyleClass().add("texto-suave");
            rejilla.add(soloJefe, 0, 6, 2, 1);
        }
        if (!alcance.jefe() && actual != null && (!puedePrecio || alcohol.isDisable())) {
            // Lo bloqueado se lee en texto con el contraste normal (en gris cuesta leer el valor)
            Label bloqueado = new Label("Lo cambia el jefe: " + (puedePrecio ? "" : Dinero.formato(actual.precioCentavos())
                    + " por " + (actual.unidad() == Unidad.KG ? "kilo" : "pieza")) + (!puedePrecio && alcohol.isDisable()
                    ? " · " : "") + (alcohol.isDisable() ? (actual.esAlcohol() ? "bebida alcohólica"
                    : "no es bebida alcohólica") : "") + ".");
            bloqueado.setWrapText(true);
            bloqueado.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            cuerpo.getChildren().add(bloqueado);
        }
        cuerpo.getChildren().add(rejilla);
        // Lo que no le toca se ve en gris (el servicio tampoco lo deja cambiar)
        for (Node campo : List.of(codigo, nombre, categoria, proveedor, minimo)) {
            campo.setDisable(!alcance.datos());
        }
        precio.setDisable(!puedePrecio);

        botonCancelar();
        boton(pendiente != null ? "Aprobar  Enter" : "Guardar  Enter", true, this::guardar);
    }

    /** Lo que ya se buscó y no estaba: no se vuelve a escribir. */
    public void proponer(String suCodigo, String suNombre) {
        codigo.setText(suCodigo);
        nombre.setText(suNombre);
        volverA = suCodigo.isEmpty() ? codigo : nombre;
    }

    /** Con el foco en cualquier campo, el código escaneado cae en el suyo (si aún no tiene otro). */
    @Override
    protected boolean alEscanear(String leido) {
        if (codigo.isDisabled() || !codigo.getText().isBlank() && !codigo.getText().trim().equals(leido)) {
            return false;
        }
        codigo.setText(leido);
        return true;
    }

    private void nuevaCategoria() {
        volverA = categoria;
        new CategoriaDialogo(null).mostrar(capas(), c -> {
            recargarOpciones();
            elegir(categoria, c.id());
        });
    }

    private static String monto(Long centavos) {
        return centavos == null || centavos == 0 ? "" : Campos.montoParaEditar(centavos);
    }

    /** Qué hace este formulario, según quién lo abre y para qué. */
    private String explicacion() {
        if (pendiente != null) {
            return "Lo dio de alta " + pendiente.propuestoPor() + " el " + com.pos.core.util.Fechas.fechaLarga(
                    java.time.LocalDate.parse(pendiente.fecha().substring(0, 10))).toLowerCase(com.pos.core.util.Fechas.ES_MX)
                    + ". Revisa el precio, la unidad y si es bebida alcohólica: al aprobarlo, Caja ya lo puede vender.";
        }
        if (alcance.jefe()) {
            return "";
        }
        if (actual == null) {
            return "El jefe revisará el precio, la unidad y si es bebida alcohólica antes de que Caja lo venda.";
        }
        if (actual.porAprobar()) {
            return "Está por aprobar: Caja lo venderá cuando el jefe lo revise.";
        }
        return !alcance.datos() || !puedePrecio ? "Lo que está en gris lo cambia el jefe." : "";
    }

    /** Con movimientos o en una venta en pausa, la unidad ya no se puede cambiar; sin permiso, la cambia el jefe. */
    private void fijarUnidad(boolean fija) {
        ayudaUnidad.setText(fija
                ? "No se puede cambiar: ya tiene movimientos o está en un ticket pendiente."
                : !puedePrecio ? "La unidad la cambia el jefe."
                : pendiente != null && pendiente.cantidad() > 0
                        ? "Revísala bien: lo que llegó con el alta entra en esta unidad."
                        : actual != null ? "" : "Después de la primera venta o entrada ya no se cambia.");
        pieza.setDisable(fija || !puedePrecio);
        kilo.setDisable(fija || !puedePrecio);
    }

    private static void llenar(ComboBox<Elegible> combo, String ninguna, List<Elegible> opciones, Long elegido) {
        combo.getItems().add(new Elegible(null, ninguna));
        combo.getItems().addAll(opciones);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getSelectionModel().select(0);
        if (elegido != null) {
            combo.getItems().stream().filter(e -> elegido.equals(e.id())).findFirst()
                    .ifPresentOrElse(e -> combo.getSelectionModel().select(e), () -> {
                        // Su categoría o proveedor se desactivó: se conserva (el servicio lo permite) y se nota
                        Elegible conservado = new Elegible(elegido, "(desactivado, se conserva)");
                        combo.getItems().add(1, conservado);
                        combo.getSelectionModel().select(conservado);
                    });
        }
    }

    private Unidad unidadElegida() {
        return (Unidad) unidad.getSelectedToggle().getUserData();
    }

    /** Ejemplos y rótulos con la unidad elegida: el precio, el costo y el mínimo se leen en ella. */
    private void actualizarEjemplos() {
        boolean kg = unidadElegida() == Unidad.KG;
        minimo.setPromptText(Campos.ejemploCantidad(unidadElegida()));
        inicial.setPromptText(Campos.ejemploCantidad(unidadElegida()));
        etiquetaPrecio.setText("Precio de venta por " + (kg ? "kilo" : "pieza"));
        etiquetaCosto.setText("Costo por " + (kg ? "kilo" : "pieza"));
        etiquetaMinimo.setText("Stock mínimo en " + (kg ? "kilos" : "piezas") + " (avisa para resurtir)");
        etiquetaMayoreo.setText("Mayoreo por " + (kg ? "kilo" : "pieza") + " (en Caja, F11)");
    }

    /** Un campo con su rótulo (que cambia con la unidad). */
    private static javafx.scene.layout.VBox conEtiqueta(Label etiqueta, TextField campo) {
        javafx.scene.layout.VBox caja = Campos.campo("", campo);
        caja.getChildren().set(0, etiqueta);
        etiqueta.setLabelFor(campo);
        return caja;
    }

    /** Ganancia por unidad mientras se escribe; avisa si se vende por debajo del costo. */
    private void actualizarMargen() {
        margen.getStyleClass().setAll("label", "texto-suave");
        try {
            long p = Dinero.aCentavos(precio.getText());
            long c = costo.getText().isBlank() ? 0 : Dinero.aCentavos(costo.getText());
            if (c == 0 || p == 0) {
                margen.setText("Con el costo se calcula la ganancia por unidad.");
            } else if (c > p) {
                margen.getStyleClass().setAll("label", "mensaje-error");
                margen.setText("Se vende por debajo del costo: pierdes " + Dinero.formato(c - p) + " por unidad.");
            } else {
                margen.setText("Ganancia por unidad: " + Dinero.formato(p - c) + " (" + (p - c) * 100 / p + " % del precio).");
            }
        } catch (IllegalArgumentException e) {
            margen.setText("Con el costo se calcula la ganancia por unidad.");
        }
    }

    /** Campos con valor pensado en otra unidad distinta de la que se guardaría. */
    private List<TextField> pendientes() {
        return numericos().stream()
                .filter(c -> !c.getText().isBlank() && unidadDe.get(c) != unidadElegida())
                .toList();
    }

    /** Marca en rojo lo que hay que revisar (y quita la marca de lo que ya no). */
    private void marcar() {
        List<TextField> pendientes = pendientes();
        for (TextField c : numericos()) {
            c.getStyleClass().remove("campo-a-revisar");
            if (pendientes.contains(c)) {
                c.getStyleClass().add("campo-a-revisar");
            }
        }
        if (pendientes.contains(minimo) || pendientes.contains(mayoreo)) {
            masDatos.abrirPorAhora();
        }
    }

    private String nombreUnidad() {
        return unidadElegida() == Unidad.KG ? "kilo" : "pieza";
    }

    /** Al elegir otra unidad, cualquier confirmación previa deja de valer y el aviso se pone al día. */
    private void alCambiarUnidad() {
        confirmacionMostradaEn = null;
        marcar();
        if (avisoCompuesto || !pendientes().isEmpty()) {
            actualizarAviso();
        }
    }

    /**
     * Compone el aviso: el conflicto con la otra ventana (si lo hubo) y los valores que aún están pensados
     * en otra unidad, con sus cifras actuales. Si no queda nada, lo quita.
     */
    private void actualizarAviso() {
        List<TextField> pendientes = pendientes();
        String unidadTexto = null;
        if (!pendientes.isEmpty()) {
            String valores = String.join(", ", pendientes.stream().map(this::describir).toList());
            boolean uno = pendientes.size() == 1;
            unidadTexto = confirmacionMostradaEn == unidadElegida()
                    ? (uno
                            ? "Confirma " + nombreDe(pendientes.get(0)) + " de " + cifra(pendientes.get(0)) + " por "
                                    + nombreUnidad() + ". Si es correcto, presiona Guardar otra vez; si no, corrígelo."
                            : "Confirma que estos valores son por " + nombreUnidad() + ": " + valores
                                    + ". Si están bien, presiona Guardar otra vez; si no, corrígelos.")
                    : uno
                            ? "Revisa " + nombreDe(pendientes.get(0)) + " de " + cifra(pendientes.get(0))
                                    + ": se escribió en otra unidad y se guardará por " + nombreUnidad() + "."
                            : "Revisa " + valores + ": se escribieron en otra unidad y se guardarán por "
                                    + nombreUnidad() + ".";
        }
        // Una sola instrucción, al final (la confirmación ya trae la suya). Si hay valores por revisar, el
        // siguiente Guardar muestra su confirmación: se dice así para que nadie espere que aplique el cambio.
        boolean confirmando = !pendientes.isEmpty() && confirmacionMostradaEn == unidadElegida();
        String cierre = confirmando ? null
                : !pendientes.isEmpty() ? "Pulsa Guardar para ver la confirmación por " + nombreUnidad() + "."
                : avisoConflicto != null ? "Después guarda otra vez." : null;
        String texto = java.util.stream.Stream.of(avisoConflicto, unidadTexto, cierre)
                .filter(Objects::nonNull).collect(java.util.stream.Collectors.joining(" "));
        avisoCompuesto = !texto.isEmpty();
        if (avisoCompuesto) {
            error(texto);
        } else {
            limpiarError();
        }
    }

    private void guardar() {
        Producto guardado = null;
        try {
            limpiarError();
            avisoConflicto = null; // el jefe ya vio el conflicto y decidió guardar
            avisoCompuesto = false;
            Unidad u = unidadElegida();
            List<TextField> pendientes = pendientes();
            if (!pendientes.isEmpty()) {
                if (confirmacionMostradaEn != u) {
                    // Confirmación explícita, con los valores en la unidad que se va a guardar
                    confirmacionMostradaEn = u;
                    actualizarAviso();
                    pendientes.get(0).requestFocus();
                    return;
                }
                // Confirmados en esta unidad: así quedan aunque el servicio rechace y haya que reintentar
                pendientes.forEach(c -> unidadDe.put(c, u));
                marcar();
            }
            confirmacionMostradaEn = null;
            long precioCentavos = Campos.leerMonto(precio, "el precio de venta", null);
            long costoCentavos = Campos.leerMonto(costo, "el costo", 0L);
            long minimoMilesimas = Campos.leerCantidad(minimo, u, "el stock mínimo");
            Long mayoreoCentavos = !alcance.precios() ? original == null ? null : original.mayoreoCentavos()
                    : mayoreo.getText().isBlank() ? null : (Long) Campos.leerMonto(mayoreo, "el precio de mayoreo", null);
            if (mayoreoCentavos != null && alcance.precios() && mayoreoCentavos >= precioCentavos) {
                throw new CampoInvalido(mayoreo, "El mayoreo (" + Dinero.formato(mayoreoCentavos) + ") debe ser menor que el "
                        + "precio normal (" + Dinero.formato(precioCentavos) + "). Si ya no tiene, déjalo vacío.");
            }
            long inicialMilesimas = actual == null || pendiente != null
                    ? Campos.leerCantidad(inicial, u, nombreDe(inicial)) : 0;
            DatosProducto datos = new DatosProducto(codigo.getText(), nombre.getText(),
                    categoria.getValue().id(), proveedor.getValue().id(), u, precioCentavos, costoCentavos,
                    minimoMilesimas, alcohol.isSelected(), mayoreoCentavos);
            if (!confirmado(dudas(datos))) {
                return;
            }
            guardado = actual == null
                    ? Contenedor.productos().crear(datos, inicialMilesimas)
                    : pendiente != null
                            ? Contenedor.productos().aprobar(actual.id(), original, datos, inicialMilesimas)
                            : Contenedor.productos().editar(actual.id(), original, datos);
        } catch (CampoInvalido e) {
            error(e.getMessage());
            if (e.campo == minimo || e.campo == mayoreo) {
                masDatos.abrirPorAhora();
            }
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (ProductoService.ProductoDesactualizadoException e) {
            // Con la MISMA versión que comparó el servicio: lo que el jefe no tocó se pone al día; lo que
            // cambió en ambas ventanas conserva su captura y se le pide revisarlo
            masDatos.abrirPorAhora(); // lo que cambió puede ser su categoría, su proveedor o su mínimo
            recargarOpciones();
            sincronizando = true;
            List<String> ambos;
            try {
                ambos = new java.util.ArrayList<>(ponerAlDia(e.vigente()));
            } finally {
                sincronizando = false;
            }
            original = e.vigente();
            confirmacionMostradaEn = null;
            marcar();
            // Lo que cambió en ambas ventanas (también precio, costo o mínimo) se queda en la parte del conflicto
            // hasta el siguiente Guardar: elegir la unidad aclara cómo leer la cifra, pero falta decidir cuál
            // conservar. La parte de unidad del aviso solo dice qué cifras están pensadas en otra unidad.
            // Sin instrucción de guardar aquí: actualizarAviso() pone una sola al final, después de la unidad
            avisoConflicto = e.getMessage() + (ambos.isEmpty()
                    ? " El formulario ya muestra esos cambios."
                    : " Revisa " + enumerar(List.copyOf(new java.util.LinkedHashSet<>(ambos))) + ".");
            actualizarAviso();
            try {
                fijarUnidad(Contenedor.productos().unidadFija(actual.id()));
            } catch (ValidacionException noExiste) {
                avisoCompuesto = false; // este error no lo recalcula el aviso compuesto
                error(noExiste.getMessage());
            }
        } catch (ValidacionException e) {
            error(e.getMessage());
        } catch (com.pos.core.db.DatosException e) {
            // No se guardó nada (la transacción se deshizo): lo capturado sigue aquí para reintentar
            e.printStackTrace();
            error("No se pudo guardar. Intenta de nuevo; si sigue, reinicia la aplicación.");
        }
        // Fuera del manejo de arriba: un fallo al recargar la lista no se confunde con un fallo al guardar
        if (guardado != null) {
            aceptar(guardado);
        }
    }

    /**
     * El código mal tecleado, un producto que ya existe, un dedazo en el precio (2950 por 29.50) o uno con el que se pierde
     * dinero. Solo de lo que se capturó ahora; al aprobar, de todo: lo capturó otro.
     */
    private List<Duda> dudas(DatosProducto d) {
        List<Duda> dudas = new java.util.ArrayList<>();
        DatosProducto ya = pendiente != null ? null : original;
        String suCodigo = Campos.dudaDeCodigo(codigo, ya == null ? null : ya.codigoBarras());
        if (suCodigo != null) {
            dudas.add(new Duda(suCodigo, codigo));
        }
        if (ya == null || !ya.nombre().equals(d.nombre().trim())) {
            Contenedor.productos().conNombre(d.nombre(), actual == null ? null : actual.id()).ifPresent(p -> dudas.add(new Duda(
                    "Ya tienes otro «" + p.nombre() + "», a " + Dinero.formato(p.precioCentavos())
                            + (p.codigoBarras() == null ? "" : " y con el código " + p.codigoBarras())
                            + (p.activo() ? "." : " (desactivado)."), nombre)));
        }
        // Contra el precio que se vio al abrir: si otra ventana lo cambió, eso ya se avisa aparte
        long antes = alAbrir == null || alAbrir.unidad() != d.unidad() ? 0 : alAbrir.precioCentavos();
        boolean otroPrecio = ya == null || ya.precioCentavos() != d.precioCentavos();
        if (antes > 0 && (d.precioCentavos() >= antes * 3 || d.precioCentavos() * 3 <= antes)) {
            dudas.add(new Duda("El precio pasa de " + Dinero.formato(antes) + " a " + Dinero.formato(d.precioCentavos())
                    + ".", precio));
        } else if (d.costoCentavos() > d.precioCentavos() && (otroPrecio || ya.costoCentavos() != d.costoCentavos())) {
            dudas.add(new Duda("Se vende a " + Dinero.formato(d.precioCentavos()) + " y cuesta "
                    + Dinero.formato(d.costoCentavos()) + ": pierdes dinero.", otroPrecio ? precio : costo));
        }
        return dudas;
    }

    /** Vuelve a leer las categorías y proveedores (otra ventana pudo crear uno), conservando lo elegido. */
    private void recargarOpciones() {
        try {
            Long cat = categoria.getValue() == null ? null : categoria.getValue().id();
            Long prov = proveedor.getValue() == null ? null : proveedor.getValue().id();
            List<Elegible> cats = Contenedor.categorias().listar(false).stream()
                    .map(c -> new Elegible(c.id(), c.nombre())).toList();
            List<Elegible> provs = Contenedor.productos().proveedores().stream()
                    .map(p -> new Elegible(p.id(), p.nombre())).toList();
            categoria.getItems().clear();
            llenar(categoria, "Sin categoría", cats, cat);
            proveedor.getItems().clear();
            llenar(proveedor, "Sin proveedor", provs, prov);
        } catch (ValidacionException e) {
            // Si no se pudieron leer, elegir() agrega la opción que haga falta
        }
    }

    /**
     * Pone el formulario al día con {@code vigente}: cada campo que el jefe dejó como estaba en
     * {@link #original} toma el valor nuevo (se compara por valor: "29.5" es lo mismo que "29.50").
     * Devuelve los campos que hay que revisar: los que cambiaron en ambas ventanas y, si otra ventana
     * cambió la unidad, el precio, el costo o el mínimo que el jefe capturó en la unidad anterior.
     */
    private List<String> ponerAlDia(DatosProducto vigente) {
        java.util.Set<String> ambos = new java.util.LinkedHashSet<>();
        java.util.function.BiPredicate<String, String> mismoTexto =
                (a, b) -> a.trim().replaceAll("\\s+", " ").equals(b.trim().replaceAll("\\s+", " "));
        java.util.function.BiPredicate<String, String> mismoMonto = ProductoDialogo::mismoMonto;
        sincronizar(codigo, Objects.requireNonNullElse(original.codigoBarras(), ""),
                Objects.requireNonNullElse(vigente.codigoBarras(), ""), "el código", ambos, mismoTexto);
        sincronizar(nombre, original.nombre(), vigente.nombre(), "el nombre", ambos, mismoTexto);
        // Precio, costo y mínimo se comparan por cifra Y unidad: $15 por kilo no es lo mismo que $15 por pieza
        sincronizarNumero(precio, Campos.montoParaEditar(original.precioCentavos()),
                Campos.montoParaEditar(vigente.precioCentavos()), "el precio", ambos, mismoMonto, vigente.unidad());
        sincronizarNumero(costo, original.costoCentavos() == 0 ? "" : Campos.montoParaEditar(original.costoCentavos()),
                vigente.costoCentavos() == 0 ? "" : Campos.montoParaEditar(vigente.costoCentavos()), "el costo", ambos,
                mismoMonto, vigente.unidad());
        sincronizarNumero(mayoreo, monto(original.mayoreoCentavos()), monto(vigente.mayoreoCentavos()), "el mayoreo", ambos,
                mismoMonto, vigente.unidad());
        java.util.function.BiPredicate<String, String> mismaCantidad = (a, b) -> mismaCantidad(a, b, original.unidad());
        sincronizarNumero(minimo, original.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(original.unidad(), original.stockMinimo()),
                vigente.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(vigente.unidad(), vigente.stockMinimo()),
                "el stock mínimo", ambos, mismaCantidad, vigente.unidad());
        if (!Objects.equals(original.categoriaId(), vigente.categoriaId())) {
            if (Objects.equals(categoria.getValue().id(), original.categoriaId())) {
                elegir(categoria, vigente.categoriaId());
            } else {
                ambos.add("la categoría");
            }
        }
        if (!Objects.equals(original.proveedorId(), vigente.proveedorId())) {
            if (Objects.equals(proveedor.getValue().id(), original.proveedorId())) {
                elegir(proveedor, vigente.proveedorId());
            } else {
                ambos.add("el proveedor");
            }
        }
        if (original.unidad() != vigente.unidad()) {
            if (unidadElegida() == original.unidad()) {
                unidad.selectToggle(vigente.unidad() == Unidad.KG ? kilo : pieza);
            } else {
                ambos.add("la unidad");
            }
        }
        if (original.esAlcohol() != vigente.esAlcohol()) {
            if (alcohol.isSelected() == original.esAlcohol()) {
                alcohol.setSelected(vigente.esAlcohol());
            } else {
                ambos.add("la marca de alcohol");
            }
        }
        return List.copyOf(ambos);
    }

    /** Campos cuyo valor depende de la unidad: precio, costo, mínimo, mayoreo y, en un alta, la existencia inicial. */
    private List<TextField> numericos() {
        return actual == null || pendiente != null ? List.of(precio, costo, minimo, mayoreo, inicial)
                : List.of(precio, costo, minimo, mayoreo);
    }

    private String nombreDe(TextField c) {
        return c == precio ? "el precio" : c == costo ? "el costo" : c == mayoreo ? "el mayoreo"
                : c == inicial ? (actual == null && alcance.jefe() ? "la existencia inicial" : "lo que llegó")
                : "el stock mínimo";
    }

    /** "a", "a y b", "a, b y c". */
    private static String enumerar(List<String> partes) {
        if (partes.size() <= 1) {
            return String.join("", partes);
        }
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " y " + partes.get(partes.size() - 1);
    }

    /** "$16.00" o "12" (sin el nombre del campo). */
    private String cifra(TextField c) {
        return (c == precio || c == costo || c == mayoreo ? "$" : "") + c.getText().trim();
    }

    /** "precio $16.00" para la confirmación de valores en duda. */
    private String describir(TextField c) {
        String valor = c.getText().trim();
        return (c == precio ? "precio $" : c == costo ? "costo $" : c == mayoreo ? "mayoreo $" : c == inicial ? "existencia inicial " : "stock mínimo ") + valor;
    }

    /**
     * Un campo de texto frente al cambio de otra ventana: si el jefe no lo tocó, toma el valor nuevo; si
     * lo tocó y la otra ventana también, se anota para revisarlo.
     *
     * @return true si adoptó el valor de la otra ventana
     */
    private static boolean sincronizar(TextField campo, String antes, String ahora, String nombre,
                                       java.util.Set<String> ambos, java.util.function.BiPredicate<String, String> igual) {
        if (igual.test(antes, ahora)) {
            return false;
        }
        if (!igual.test(campo.getText(), antes)) {
            ambos.add(nombre);
            return false;
        }
        campo.setText(ahora);
        return true;
    }

    /**
     * Como {@link #sincronizar}, para un valor que depende de la unidad. Es "del jefe" si cambió la cifra o
     * la unidad en que está pensado (p. ej. confirmó $15 por kilo); la otra ventana lo cambió si cambió la
     * cifra o la unidad del producto. Si se adopta, queda pensado en la unidad de la otra ventana.
     */
    private void sincronizarNumero(TextField campo, String antes, String ahora, String nombre, java.util.Set<String> ambos,
                                   java.util.function.BiPredicate<String, String> igual, Unidad unidadVigente) {
        boolean otraCambio = !igual.test(antes, ahora) || original.unidad() != unidadVigente;
        if (!otraCambio) {
            return;
        }
        boolean delJefe = !igual.test(campo.getText(), antes) || unidadDe.get(campo) != original.unidad();
        if (delJefe) {
            ambos.add(nombre); // se conserva su captura; si además quedó en otra unidad, se pide confirmar
        } else {
            campo.setText(ahora);
            unidadDe.put(campo, unidadVigente);
        }
    }

    private static boolean mismoMonto(String a, String b) {
        if (a.isBlank() || b.isBlank()) {
            return a.isBlank() && b.isBlank();
        }
        try {
            return Dinero.aCentavos(a) == Dinero.aCentavos(b);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean mismaCantidad(String a, String b, Unidad unidad) {
        if (a.isBlank() || b.isBlank()) {
            return a.isBlank() && b.isBlank();
        }
        try {
            return unidad.leer(a) == unidad.leer(b);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Elige la opción con ese id; si no está (desactivada), la agrega para que el formulario la muestre. */
    private static void elegir(ComboBox<Elegible> combo, Long id) {
        combo.getItems().stream().filter(e -> Objects.equals(e.id(), id)).findFirst()
                .ifPresentOrElse(e -> combo.getSelectionModel().select(e), () -> {
                    Elegible conservado = new Elegible(id, "(desactivado, se conserva)");
                    combo.getItems().add(1, conservado);
                    combo.getSelectionModel().select(conservado);
                });
    }

    /** Al editar, el precio: es lo que más se cambia. */
    @Override
    protected Node enfoqueInicial() {
        return volverA != null ? volverA : actual == null ? codigo : puedePrecio ? precio : nombre;
    }
}
