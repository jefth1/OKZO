package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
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
import com.pos.modulos.comun.Elegible;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import java.util.Objects;
import javafx.scene.Node;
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
 * Alta o edición de un producto. La existencia no se edita aquí: al dar de alta se captura la
 * existencia inicial (entra como movimiento ENTRADA); después cambia desde Inventario.
 */
public class ProductoDialogo extends Dialogo<Producto> {

    private final Producto actual;
    /**
     * Datos del producto como estaban al abrir (o al último aviso de cambio). El servicio los compara con
     * lo guardado: si otra ventana lo cambió, no se pisa su cambio.
     */
    private DatosProducto original;
    /**
     * Precio, costo o mínimo que quedaron en duda porque la unidad estuvo en juego en un conflicto.
     * Ningún conflicto posterior los borra: solo se quitan si el jefe vuelve a escribir el campo o los
     * confirma (primer Guardar: los muestra en la unidad que se guardará; segundo: confirma).
     */
    private final java.util.Set<TextField> porRevisar = new java.util.LinkedHashSet<>();
    /** ¿Ya se le mostraron los pendientes para confirmar? (Se reinicia con cada conflicto.) */
    private boolean revisionMostrada;
    /** Mientras el propio formulario cambia un campo (no cuenta como captura del jefe). */
    private boolean sincronizando;
    private final TextField codigo = new TextField();
    private final TextField nombre = new TextField();
    private final ComboBox<Elegible> categoria = new ComboBox<>();
    private final ComboBox<Elegible> proveedor = new ComboBox<>();
    private final ToggleGroup unidad = new ToggleGroup();
    private final ToggleButton pieza = new ToggleButton("Pieza");
    private final ToggleButton kilo = new ToggleButton("Kilo (granel)");
    private final TextField precio = new TextField();
    private final TextField costo = new TextField();
    private final Label margen = new Label();
    private final TextField minimo = new TextField();
    private final TextField inicial = new TextField();
    private final Label ayudaUnidad = new Label();
    private final Label etiquetaPrecio = new Label();
    private final Label etiquetaCosto = new Label();
    private final Label etiquetaMinimo = new Label();
    private final CheckBox alcohol = new CheckBox("Es bebida alcohólica (Caja no la vende fuera del horario permitido)");

    /**
     * @param actual       null para dar de alta
     * @param unidadFija   el producto ya tiene movimientos: su unidad no se puede cambiar
     */
    public ProductoDialogo(Producto actual, List<Categoria> categorias, List<Proveedor> proveedores, boolean unidadFija) {
        super(actual == null ? "Nuevo producto" : "Editar producto");
        this.actual = actual;
        this.original = actual == null ? null : DatosProducto.de(actual);
        tarjeta.getStyleClass().add("dialogo-ancho");

        codigo.setPromptText("Escanéalo o escríbelo; vacío si no tiene");
        nombre.setPromptText("Por ejemplo: Leche entera 1 L");
        precio.setPromptText("Por ejemplo 29.50");
        costo.setPromptText("A cuánto lo compras (opcional)");

        llenar(categoria, "Sin categoría", categorias.stream().map(c -> new Elegible(c.id(), c.nombre())).toList(),
                actual == null ? null : actual.categoriaId());
        llenar(proveedor, "Sin proveedor", proveedores.stream().map(p -> new Elegible(p.id(), p.nombre())).toList(),
                actual == null ? null : actual.proveedorId());

        pieza.setUserData(Unidad.PIEZA);
        kilo.setUserData(Unidad.KG);
        pieza.getStyleClass().add("chip");
        kilo.getStyleClass().add("chip");
        pieza.setToggleGroup(unidad);
        kilo.setToggleGroup(unidad);
        Controles.evitarDeseleccion(unidad);
        unidad.selectToggle(actual != null && actual.unidad() == Unidad.KG ? kilo : pieza);
        fijarUnidad(unidadFija);
        unidad.selectedToggleProperty().addListener((o, a, n) -> {
            actualizarEjemplos();
            // La confirmación de valores en duda es para UNA unidad: al cambiarla, se vuelve a pedir en la nueva
            if (!sincronizando && !porRevisar.isEmpty() && revisionMostrada) {
                revisionMostrada = false;
                limpiarError();
            }
        });

        if (actual != null) {
            codigo.setText(Objects.requireNonNullElse(actual.codigoBarras(), ""));
            nombre.setText(actual.nombre());
            precio.setText(Campos.montoParaEditar(actual.precioCentavos()));
            costo.setText(actual.costoCentavos() == 0 ? "" : Campos.montoParaEditar(actual.costoCentavos()));
            minimo.setText(actual.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(actual.unidad(), actual.stockMinimo()));
            alcohol.setSelected(actual.esAlcohol());
        }
        precio.textProperty().addListener((o, a, n) -> actualizarMargen());
        costo.textProperty().addListener((o, a, n) -> actualizarMargen());
        // Si el jefe vuelve a escribir un valor en duda, ya lo revisó
        for (TextField campo : List.of(precio, costo, minimo)) {
            campo.textProperty().addListener((o, a, n) -> {
                if (!sincronizando && porRevisar.remove(campo)) {
                    campo.getStyleClass().remove("campo-a-revisar");
                }
            });
        }
        actualizarMargen();
        actualizarEjemplos();
        margen.setWrapText(true);

        // El lector de códigos manda Enter al final: en el código, Enter pasa al nombre (no guarda a medias)
        codigo.setOnAction(e -> nombre.requestFocus());
        for (TextField campo : List.of(nombre, precio, costo, minimo, inicial)) {
            campo.setOnAction(e -> guardar());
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
        rejilla.add(Campos.campo("Código de barras", codigo), 0, 0);
        rejilla.add(Campos.campo("Nombre", nombre), 1, 0);
        rejilla.add(Campos.campo("Categoría", categoria), 0, 1);
        rejilla.add(Campos.campo("Proveedor", proveedor, proveedores.isEmpty()
                ? new Label("Los proveedores se dan de alta en su sección (próximamente).") : null), 1, 1);
        rejilla.add(Campos.campo("Se vende por", chips, ayudaUnidad), 0, 2, 2, 1);
        ayudaUnidad.setWrapText(true);
        rejilla.add(conEtiqueta(etiquetaPrecio, precio), 0, 3);
        rejilla.add(conEtiqueta(etiquetaCosto, costo), 1, 3);
        rejilla.add(margen, 0, 4, 2, 1);
        rejilla.add(conEtiqueta(etiquetaMinimo, minimo), 0, 5);
        if (actual == null) {
            rejilla.add(Campos.campo("Existencia inicial", inicial,
                    new Label("Lo que tienes hoy en tienda. Después se cambia desde Inventario.")), 1, 5);
        } else {
            Label existencia = new Label(actual.unidad().formato(actual.existencia()));
            existencia.getStyleClass().add("cifra");
            rejilla.add(Campos.campo("Existencia", existencia, new Label("Se cambia desde Inventario.")), 1, 5);
        }
        rejilla.add(alcohol, 0, 6, 2, 1);
        cuerpo.getChildren().add(rejilla);

        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    /** Con movimientos o en una venta en pausa, la unidad ya no se puede cambiar. */
    private void fijarUnidad(boolean fija) {
        ayudaUnidad.setText(fija
                ? "Ya tiene movimientos de inventario o está en una venta en pausa: la unidad no se puede cambiar."
                : "Revísala bien: después del primer movimiento ya no se puede cambiar.");
        pieza.setDisable(fija);
        kilo.setDisable(fija);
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

    private void guardar() {
        try {
            limpiarError();
            Unidad u = unidadElegida();
            if (!porRevisar.isEmpty()) {
                if (!revisionMostrada) {
                    // Confirmación explícita, con los valores en la unidad que se va a guardar
                    revisionMostrada = true;
                    error("Confirma que estos valores son por " + (u == Unidad.KG ? "kilo" : "pieza") + ": "
                            + String.join(", ", porRevisar.stream().map(this::describir).toList())
                            + ". Si están bien, presiona Guardar otra vez; si no, corrígelos.");
                    porRevisar.iterator().next().requestFocus();
                    return;
                }
                porRevisar.forEach(c -> c.getStyleClass().remove("campo-a-revisar"));
                porRevisar.clear();
                revisionMostrada = false;
            }
            long precioCentavos = Campos.leerMonto(precio, "el precio de venta", null);
            long costoCentavos = Campos.leerMonto(costo, "el costo", 0L);
            long minimoMilesimas = Campos.leerCantidad(minimo, u, "el stock mínimo");
            long inicialMilesimas = actual == null ? Campos.leerCantidad(inicial, u, "la existencia inicial") : 0;
            DatosProducto datos = new DatosProducto(codigo.getText(), nombre.getText(),
                    categoria.getValue().id(), proveedor.getValue().id(), u, precioCentavos, costoCentavos,
                    minimoMilesimas, alcohol.isSelected());
            aceptar(actual == null
                    ? Contenedor.productos().crear(datos, inicialMilesimas)
                    : Contenedor.productos().editar(actual.id(), original, datos));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (ProductoService.ProductoDesactualizadoException e) {
            // Con la MISMA versión que comparó el servicio: lo que el jefe no tocó se pone al día; lo que
            // cambió en ambas ventanas conserva su captura y se le pide revisarlo
            recargarOpciones();
            sincronizando = true;
            List<String> ambos;
            try {
                ambos = new java.util.ArrayList<>(ponerAlDia(e.vigente()));
            } finally {
                sincronizando = false;
            }
            original = e.vigente();
            revisionMostrada = false;
            // Lo que sigue en duda por la unidad (de este conflicto o de uno anterior) se vuelve a pedir
            String unidadAGuardar = unidadElegida() == Unidad.KG ? "kilo" : "pieza";
            for (TextField c : porRevisar) {
                ambos.add(nombreDe(c) + " (por " + unidadAGuardar + ")");
            }
            error(e.getMessage() + (ambos.isEmpty()
                    ? " El formulario ya muestra esos cambios; guarda otra vez para aplicar los tuyos."
                    : " Revisa " + String.join(", ", new java.util.LinkedHashSet<>(ambos)) + " y guarda otra vez."));
            try {
                fijarUnidad(Contenedor.productos().unidadFija(actual.id()));
            } catch (ValidacionException noExiste) {
                error(noExiste.getMessage());
            }
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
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
        sincronizar(precio, Campos.montoParaEditar(original.precioCentavos()),
                Campos.montoParaEditar(vigente.precioCentavos()), "el precio", ambos, mismoMonto);
        sincronizar(costo, original.costoCentavos() == 0 ? "" : Campos.montoParaEditar(original.costoCentavos()),
                vigente.costoCentavos() == 0 ? "" : Campos.montoParaEditar(vigente.costoCentavos()), "el costo", ambos, mismoMonto);
        java.util.function.BiPredicate<String, String> mismaCantidad = (a, b) -> mismaCantidad(a, b, original.unidad());
        sincronizar(minimo, original.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(original.unidad(), original.stockMinimo()),
                vigente.stockMinimo() == 0 ? "" : Campos.cantidadParaEditar(vigente.unidad(), vigente.stockMinimo()),
                "el stock mínimo", ambos, mismaCantidad);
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
        // Si la unidad estuvo en juego (la cambió la otra ventana o la está cambiando el jefe), precio,
        // costo y mínimo pudieron venir de una versión con otra unidad: quedan en duda hasta revisarlos
        boolean unidadEnJuego = original.unidad() != vigente.unidad() || unidadElegida() != vigente.unidad();
        if (unidadEnJuego) {
            for (TextField c : List.of(precio, costo, minimo)) {
                if (!c.getText().isBlank()) {
                    porRevisar.add(c);
                    if (!c.getStyleClass().contains("campo-a-revisar")) {
                        c.getStyleClass().add("campo-a-revisar");
                    }
                }
            }
            ambos.remove("el precio");
            ambos.remove("el costo");
            ambos.remove("el stock mínimo");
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

    private String nombreDe(TextField c) {
        return c == precio ? "el precio" : c == costo ? "el costo" : "el stock mínimo";
    }

    /** "precio $16.00" para la confirmación de valores en duda. */
    private String describir(TextField c) {
        String valor = c.getText().trim();
        return (c == precio ? "precio $" : c == costo ? "costo $" : "stock mínimo ") + valor;
    }

    /**
     * Un campo de texto frente al cambio de otra ventana.
     *
     * @return true si el jefe lo había cambiado respecto de {@code antes}
     */
    private static boolean sincronizar(TextField campo, String antes, String ahora, String nombre,
                                       java.util.Set<String> ambos, java.util.function.BiPredicate<String, String> igual) {
        boolean propio = !igual.test(campo.getText(), antes);
        if (!igual.test(antes, ahora)) {
            if (propio) {
                ambos.add(nombre);
            } else {
                campo.setText(ahora);
            }
        }
        return propio;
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

    @Override
    protected Node enfoqueInicial() {
        return actual == null ? codigo : nombre;
    }
}
