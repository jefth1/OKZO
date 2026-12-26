package com.pos.modulos.administrador.secciones;

import com.pos.app.Actualizaciones;
import com.pos.app.Contenedor;
import com.pos.core.model.DiasVisita;
import com.pos.core.model.Producto;
import com.pos.core.model.Reportes.ResumenInicio;
import com.pos.core.model.Reportes.TotalDia;
import com.pos.core.model.Reportes;
import com.pos.core.session.Sesion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.ActualizarDialogo;
import com.pos.modulos.comun.BotonTecla;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Inicio del jefe: saludo, accesos a las secciones (si navega con tarjetas), las ventas de hoy y de la
 * semana (lunes a hoy) y el stock por acabarse.
 */
public class InicioSeccion extends VistaSeccion {

    /** Renglones del aviso de stock en Inicio; el resto se ve en Productos. */
    private static final int MAX_STOCK = 5;
    private static final DateTimeFormatter DIA_CORTO = DateTimeFormatter.ofPattern("EEE d", Fechas.ES_MX);

    private final VBox listaStock = new VBox();
    private final Button verPorResurtir = new Button("Ver por resurtir");
    private final FlowPane tarjetas = new FlowPane();
    /** La fecha se pone al mostrar la sección (con el reloj de la app): pasada la medianoche, ya es otro día. */
    private final Label fecha = new Label();
    private final Label mensajeVentas = new Label();
    private final Indicador hoy = new Indicador("Vendido hoy");
    private final Indicador semana = new Indicador("Esta semana");
    private final VBox dias = new VBox();
    private final Button verReportes = new Button("Ver reportes");
    /** Aviso de horario de alcohol sin confirmar (tienda que actualizó desde la 1.0.0); se oculta al confirmarlo. */
    private final VBox avisoAlcohol = new VBox();
    /** Aviso de que los cajeros recibieron los permisos por omisión al actualizar; se quita al revisarlo. */
    private final VBox avisoPermisos = new VBox();
    /** Productos que dieron de alta los cajeros y esperan la aprobación del jefe (G3c). */
    private final VBox avisoPorAprobar = new VBox();
    private final Label tituloPorAprobar = new Label();
    /** Hay una versión nueva de OKZO. */
    private final VBox avisoVersion = new VBox();
    private final Label tituloVersion = new Label();
    /** En un campo: Actualizaciones solo lo recuerda mientras exista esta pantalla. */
    private final javafx.beans.value.ChangeListener<com.pos.core.actualizacion.VersionDisponible> alHaberVersion =
            (o, antes, ahora) -> mostrarVersionNueva(ahora);
    /** Proveedores a los que les toca venir hoy (según sus días de visita). */
    private final VBox avisoVisitas = new VBox();
    private final Label tituloVisitas = new Label();

    public InicioSeccion(PanelJefe panel) {
        super(panel, Seccion.INICIO);
        Label saludo = new Label("Hola, " + (Sesion.activa() ? Sesion.usuario().nombre() : "jefe"));
        saludo.getStyleClass().add("subtitulo");
        fecha.getStyleClass().add("texto-suave");

        VBox contenido = new VBox(new VBox(saludo, fecha));
        contenido.getStyleClass().add("grupo");
        tituloVersion.getStyleClass().add("mensaje-aviso");
        tituloVersion.setWrapText(true);
        Button actualizar = new Button("Ver qué trae y actualizar");
        actualizar.getStyleClass().add("primario");
        actualizar.setOnAction(e -> panel.mostrar(new ActualizarDialogo(Actualizaciones.disponible().get()), x -> { }));
        avisoVersion.getChildren().addAll(tituloVersion, actualizar);
        avisoVersion.getStyleClass().add("tarjeta");
        contenido.getChildren().add(avisoVersion);
        Actualizaciones.disponible().addListener(new javafx.beans.value.WeakChangeListener<>(alHaberVersion));
        mostrarVersionNueva(Actualizaciones.disponible().get());
        if (Contenedor.otraBaseAnterior()) {
            // Una copia de una versión anterior de OKZO creó otra base en esta computadora (ver contexto/05-modulos.md)
            Label titulo = new Label("Hay otra base de una versión anterior en esta computadora");
            titulo.getStyleClass().add("mensaje-aviso");
            titulo.setWrapText(true);
            Label detalle = new Label("Alguien siguió usando una versión anterior de OKZO y registró datos aparte: "
                    + "esas ventas no aparecen aquí. Cierra la versión anterior y deja de usarla; las próximas ventas "
                    + "van solo en esta. No borres sus datos: OKZO los conservó tal cual. Pide ayuda a quien instaló "
                    + "OKZO si necesitas revisarlos.");
            detalle.getStyleClass().add("texto-suave");
            detalle.setWrapText(true);
            VBox aviso = new VBox(titulo, detalle);
            aviso.getStyleClass().add("tarjeta");
            contenido.getChildren().add(aviso);
        }
        Label tituloAlcohol = new Label("Caja no vende alcohol: falta confirmar el horario");
        tituloAlcohol.getStyleClass().add("mensaje-aviso");
        tituloAlcohol.setWrapText(true);
        Label detalleAlcohol = new Label("Esta versión de OKZO pide que revises el horario de venta de alcohol con el "
                + "reglamento de tu municipio. Mientras no lo confirmes, Caja vende todo lo demás, pero no alcohol.");
        detalleAlcohol.getStyleClass().add("texto-suave");
        detalleAlcohol.setWrapText(true);
        detalleAlcohol.setMinHeight(Region.USE_PREF_SIZE);
        Button revisarHorario = new Button("Revisar horario");
        revisarHorario.setOnAction(e -> panel.irA(Seccion.CONFIGURACION));
        avisoAlcohol.getChildren().addAll(tituloAlcohol, detalleAlcohol, revisarHorario);
        avisoAlcohol.getStyleClass().add("tarjeta");
        mostrarAvisoAlcohol(false);
        contenido.getChildren().add(avisoAlcohol);
        Label tituloPermisos = new Label("Tus cajeros pueden cuidar los productos cuando no estás");
        tituloPermisos.getStyleClass().add("mensaje-aviso");
        tituloPermisos.setWrapText(true);
        Label detallePermisos = new Label("Al actualizar, tus cajeros recibieron permiso para ver productos e "
                + "inventario, registrar entradas de mercancía, agregar proveedores, anotar las entradas y salidas de "
                + "dinero de la caja, y fiar solo a los clientes que tú autorices; los costos se permiten aparte. "
                + "Lo que puede hacer hoy cada uno se ve en Usuarios: elige al cajero y presiona «Permisos».");
        detallePermisos.getStyleClass().add("texto-suave");
        detallePermisos.setWrapText(true);
        detallePermisos.setMinHeight(Region.USE_PREF_SIZE);
        Button revisarPermisos = new Button("Revisar permisos");
        revisarPermisos.getStyleClass().add("primario");
        revisarPermisos.setOnAction(e -> {
            if (permisosRevisados()) {
                panel.irA(Seccion.USUARIOS);
            }
        });
        Button entendido = new Button("Entendido");
        entendido.setOnAction(e -> permisosRevisados());
        HBox botonesPermisos = new HBox(revisarPermisos, entendido);
        botonesPermisos.getStyleClass().add("fila");
        avisoPermisos.getChildren().addAll(tituloPermisos, detallePermisos, botonesPermisos);
        avisoPermisos.getStyleClass().add("tarjeta");
        mostrarSi(avisoPermisos, false);
        contenido.getChildren().add(avisoPermisos);
        tituloPorAprobar.getStyleClass().add("mensaje-aviso");
        tituloPorAprobar.setWrapText(true);
        Label detallePorAprobar = new Label("Caja no los vende hasta que los apruebes. Antes de aprobar, revisa el "
                + "precio, la unidad y si se trata de una bebida alcohólica.");
        detallePorAprobar.getStyleClass().add("texto-suave");
        detallePorAprobar.setWrapText(true);
        detallePorAprobar.setMinHeight(Region.USE_PREF_SIZE);
        Button revisarPorAprobar = new Button("Revisar productos");
        revisarPorAprobar.getStyleClass().add("primario");
        revisarPorAprobar.setOnAction(e -> irAProductos(ProductosSeccion::mostrarPorAprobar));
        avisoPorAprobar.getChildren().addAll(tituloPorAprobar, detallePorAprobar, revisarPorAprobar);
        avisoPorAprobar.getStyleClass().add("tarjeta");
        mostrarSi(avisoPorAprobar, false);
        contenido.getChildren().add(avisoPorAprobar);
        tituloVisitas.getStyleClass().add("subtitulo");
        tituloVisitas.setWrapText(true);
        tituloVisitas.setMinHeight(Region.USE_PREF_SIZE);
        Button verProveedores = new Button("Ver qué se les compra");
        verProveedores.setOnAction(e -> panel.irA(Seccion.PROVEEDORES));
        avisoVisitas.getChildren().addAll(tituloVisitas, verProveedores);
        avisoVisitas.getStyleClass().add("tarjeta");
        mostrarSi(avisoVisitas, false);
        contenido.getChildren().add(avisoVisitas);
        if (panel.conTarjetas()) {
            tarjetas.getStyleClass().add("rejilla-tarjetas");
            for (Seccion s : Seccion.values()) {
                if (s != Seccion.INICIO) {
                    tarjetas.getChildren().add(tarjeta(s));
                }
            }
            contenido.getChildren().add(tarjetas);
        }

        Label tituloStock = new Label("Por resurtir");
        tituloStock.getStyleClass().add("subtitulo");
        listaStock.getStyleClass().add("grupo");
        verPorResurtir.setOnAction(e -> irAProductos(ProductosSeccion::mostrarPorResurtir));
        VBox panelStock = new VBox(tituloStock, listaStock, verPorResurtir);
        panelStock.getStyleClass().addAll("tarjeta", "panel-stock");
        FlowPane indicadores = new FlowPane(hoy, semana);
        indicadores.getStyleClass().add("rejilla-indicadores");
        hoy.getStyleClass().add("indicador-ancho");
        semana.getStyleClass().add("indicador-ancho");
        mensajeVentas.setWrapText(true);
        mensajeVentas.setMinHeight(Region.USE_PREF_SIZE);
        mensajeVentas.getStyleClass().add("mensaje-error");
        Controles.mostrarMensaje(mensajeVentas, null);
        Label tituloDias = new Label("La semana día por día");
        tituloDias.getStyleClass().add("subtitulo");
        dias.getStyleClass().add("grupo");
        verReportes.setOnAction(e -> panel.irA(Seccion.REPORTES));
        VBox panelDias = new VBox(tituloDias, dias, verReportes);
        panelDias.getStyleClass().addAll("tarjeta", "panel-stock");
        // Con ancho, la semana y el stock lado a lado; en pantalla chica o con letra grande, uno bajo el otro
        panelDias.getStyleClass().add("panel-lado");
        panelStock.getStyleClass().add("panel-lado");
        FlowPane paneles = new FlowPane(panelDias, panelStock);
        paneles.getStyleClass().add("rejilla-indicadores");
        paneles.setRowValignment(javafx.geometry.VPos.TOP);
        panelDias.setMaxHeight(Region.USE_PREF_SIZE); // cada tarjeta mide lo suyo, sin estirarse al alto de la otra
        panelStock.setMaxHeight(Region.USE_PREF_SIZE);
        contenido.getChildren().addAll(indicadores, mensajeVentas, paneles);
        secundario(panelDias);
        verMas.alCambiar(ver -> {
            if (ultimas != null) {
                ponerVentas(ultimas);
            }
        });

        // Con letra grande o pantalla chica, Inicio se desplaza en lugar de cortarse
        ScrollPane desplazable = new ScrollPane(contenido);
        desplazable.setFitToWidth(true);
        Controles.lugarParaElAnillo(desplazable, contenido);
        VBox.setVgrow(desplazable, Priority.ALWAYS);
        getChildren().add(desplazable);
    }

    private void irAProductos(java.util.function.Consumer<ProductosSeccion> filtro) {
        panel.irA(Seccion.PRODUCTOS, v -> filtro.accept((ProductosSeccion) v));
    }

    private Button tarjeta(Seccion s) {
        Label titulo = new Label(s.titulo());
        titulo.getStyleClass().add("subtitulo");
        // Una línea por texto: un Label con salto de línea dentro de un botón calcula mal su alto
        Label descripcion = new Label(s.descripcion());
        descripcion.getStyleClass().add("texto-suave");
        HBox encabezado = new HBox(titulo);
        encabezado.getStyleClass().add("fila");
        encabezado.setAlignment(Pos.CENTER_LEFT);
        VBox texto = new VBox(encabezado, descripcion);
        Button b = new Button();
        if (!s.tecla().isEmpty()) {
            encabezado.getChildren().add(BotonTecla.dibujar(s.tecla()));
            b.getStyleClass().add("con-tecla");
        }
        b.setMaxHeight(Region.USE_PREF_SIZE);
        b.setGraphic(texto);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.getStyleClass().add("tarjeta-seccion");
        b.setAlignment(Pos.TOP_LEFT);
        b.setOnAction(e -> panel.irA(s));
        b.setAccessibleText(s.titulo());
        return b;
    }

    /** @return true si quedó anotado (el aviso ya no vuelve a salir) */
    private boolean permisosRevisados() {
        try {
            Contenedor.tienda().permisosRevisados();
            mostrarSi(avisoPermisos, false);
            return true;
        } catch (com.pos.core.service.ValidacionException e) {
            error(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al jefe, qué hacer
            error("No se pudo guardar. Intenta de nuevo; si sigue, reinicia la aplicación.");
        }
        return false;
    }

    private void mostrarVersionNueva(com.pos.core.actualizacion.VersionDisponible v) {
        tituloVersion.setText(v == null ? "" : "Hay una versión nueva de OKZO: " + v.version());
        mostrarSi(avisoVersion, v != null);
    }

    private void mostrarAvisoAlcohol(boolean visible) {
        avisoAlcohol.setVisible(visible);
        avisoAlcohol.setManaged(visible);
    }

    @Override
    public void alMostrar() {
        try {
            mostrarAvisoAlcohol(!Contenedor.tienda().horarioAlcoholConfirmado());
        } catch (RuntimeException e) {
            mostrarAvisoAlcohol(false); // si no se pudo leer, no se inventa un aviso; Configuración lo dirá
        }
        try {
            mostrarSi(avisoPermisos, Contenedor.tienda().hayQueRevisarPermisos());
        } catch (RuntimeException e) {
            mostrarSi(avisoPermisos, false); // sin inventar un aviso: los permisos se ven en Usuarios
        }
        try {
            int n = Contenedor.productos().porAprobar();
            tituloPorAprobar.setText(n == 1 ? "1 producto por aprobar" : n + " productos por aprobar");
            mostrarSi(avisoPorAprobar, n > 0);
        } catch (RuntimeException e) {
            mostrarSi(avisoPorAprobar, false); // Productos los marca «Por aprobar» de todos modos
        }
        try {
            List<String> hoyVienen = Contenedor.proveedores().listar(false).stream()
                    .filter(p -> DiasVisita.viene(p.diasVisita(), java.time.LocalDate.now(Contenedor.reloj())))
                    .map(com.pos.core.model.Contacto::nombre).toList();
            tituloVisitas.setText((hoyVienen.size() == 1 ? "Hoy te visita " : "Hoy te visitan ")
                    + ProveedoresSeccion.enumerar(hoyVienen));
            mostrarSi(avisoVisitas, !hoyVienen.isEmpty());
        } catch (RuntimeException e) {
            mostrarSi(avisoVisitas, false); // Proveedores también lo dice
        }
        // Ventas y stock por separado: si una lectura falla, la otra se sigue viendo y su aviso queda en su lugar
        fecha.setText(Fechas.fechaLarga(Contenedor.reportes().hoy().desde()));
        try {
            Controles.mostrarMensaje(mensajeVentas, null);
            mostrarVentas();
        } catch (RuntimeException e) {
            if (!(e instanceof com.pos.core.service.ValidacionException)) {
                e.printStackTrace();
            }
            // Sin cifras viejas que parezcan las de hoy
            ultimas = null;
            hoy.poner("—", null);
            semana.poner("—", null);
            dias.getChildren().clear();
            Controles.mostrarMensaje(mensajeVentas, "No se pudieron cargar las ventas. Vuelve a entrar a Inicio en un momento.");
        }
        cargarStock(() -> {
            List<Producto> bajos = Contenedor.inventario().stockBajo();
            listaStock.getChildren().clear();
            if (bajos.isEmpty()) {
                Label ok = new Label("Todo en orden: ningún producto está agotado, en su mínimo ni en negativo.");
                ok.setWrapText(true);
                listaStock.getChildren().add(ok);
                return;
            }
            for (Producto p : bajos.subList(0, Math.min(MAX_STOCK, bajos.size()))) {
                Label nombre = new Label(p.nombre());
                nombre.setWrapText(true);
                Region espacio = new Region();
                HBox.setHgrow(espacio, Priority.ALWAYS);
                // La misma marca que Productos, Inventario y Excel («Agotado», «Negativo», «Bajo»), con el mínimo si hay
                Label cifras = new Label(p.marcaResurtir() + " · " + p.unidad().formato(p.existencia())
                        + (p.stockMinimo() > 0 ? " / mín " + p.unidad().formato(p.stockMinimo()) : ""));
                cifras.getStyleClass().add("etiqueta-stock-bajo");
                HBox renglon = new HBox(nombre, espacio, cifras);
                renglon.getStyleClass().addAll("fila", "renglon-stock");
                renglon.setAlignment(Pos.CENTER_LEFT);
                listaStock.getChildren().add(renglon);
            }
            if (bajos.size() > MAX_STOCK) {
                Label mas = new Label("…y " + (bajos.size() - MAX_STOCK) + " más.");
                mas.getStyleClass().add("texto-suave");
                listaStock.getChildren().add(mas);
            }
        });
    }

    /** Si falla, la tarjeta no conserva un estado anterior ("Todo en orden"): dice que no se pudo consultar. */
    private void cargarStock(Runnable carga) {
        try {
            carga.run();
        } catch (RuntimeException e) {
            if (!(e instanceof com.pos.core.service.ValidacionException)) {
                e.printStackTrace();
            }
            listaStock.getChildren().clear();
            Label error = new Label("No se pudo consultar el stock. Vuelve a entrar a Inicio para reintentar.");
            error.setWrapText(true);
            error.getStyleClass().add("mensaje-error");
            listaStock.getChildren().add(error);
        }
    }

    /** Lo último que se leyó: «Ver más» le agrega detalle sin volver a leer. */
    private ResumenInicio ultimas;

    private void mostrarVentas() {
        ponerVentas(Contenedor.reportes().inicio());
    }

    private void ponerVentas(ResumenInicio r) {
        ultimas = r;
        boolean todo = verMas.estaAbierto();
        TotalDia d = r.hoy();
        hoy.poner(Dinero.formato(d.vendidoCentavos()), d.tickets() + (d.tickets() == 1 ? " ticket" : " tickets")
                + (!todo ? "" : (d.tickets() > 0 ? " · promedio " + Dinero.formato(Reportes.promedio(d.vendidoCentavos(), d.tickets())) : "")
                + (d.devueltoCentavos() > 0 ? " · devoluciones " + Dinero.formato(d.devueltoCentavos()) : "")));
        semana.poner(Dinero.formato(r.vendidoSemanaCentavos()), (todo ? "De lunes a hoy · " : "") + r.ticketsSemana()
                + (r.ticketsSemana() == 1 ? " ticket" : " tickets")
                + (todo ? " · neto " + Dinero.formato(r.netoSemanaCentavos()) : ""));
        long maximo = r.semana().stream().mapToLong(TotalDia::vendidoCentavos).max().orElse(0);
        dias.getChildren().clear();
        for (TotalDia dia : r.semana()) {
            Label nombre = new Label(dia.dia().format(DIA_CORTO));
            nombre.getStyleClass().add("dia-semana");
            ProgressBar barra = new ProgressBar(maximo == 0 ? 0 : (double) dia.vendidoCentavos() / maximo);
            barra.getStyleClass().add("barra-dia");
            barra.setFocusTraversable(false);
            Label monto = new Label(Dinero.formato(dia.vendidoCentavos()));
            monto.getStyleClass().add("cifra");
            HBox renglon = new HBox(nombre, barra, monto);
            renglon.getStyleClass().add("fila");
            renglon.setAlignment(Pos.CENTER_LEFT);
            renglon.setAccessibleText(dia.dia().format(DIA_CORTO) + ": " + Dinero.formato(dia.vendidoCentavos()));
            dias.getChildren().add(renglon);
        }
    }

    @Override
    public Node enfoqueInicial() {
        return panel.conTarjetas() && !tarjetas.getChildren().isEmpty() ? tarjetas.getChildren().get(0) : verPorResurtir;
    }
}
