package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Permiso;
import com.pos.core.model.Usuario;
import com.pos.core.service.UsuarioService;
import com.pos.core.service.ValidacionException;
import com.pos.modulos.comun.Dialogo;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * El jefe elige con casillas qué puede hacer un cajero cuando él no está (G3). Vender, cobrar y la caja los tiene
 * siempre. Si otro jefe cambió los permisos mientras tanto, no se guarda: se muestran los actuales.
 */
public class PermisosDialogo extends Dialogo<PermisosDialogo.Resultado> {

    /** Permisos que quedaron guardados y el aviso para la sección. */
    public record Resultado(Set<Permiso> guardados, String aviso) {
    }

    private final Usuario cajero;
    private final Map<Permiso, CheckBox> casillas = new EnumMap<>(Permiso.class);
    /** Los permisos que muestra la pantalla tal como están guardados (para detectar un cambio de otro jefe). */
    private Set<Permiso> vistos;

    public PermisosDialogo(Usuario cajero, Set<Permiso> actuales) {
        super("Permisos de " + cajero.nombre());
        this.cajero = cajero;
        this.vistos = copia(actuales);
        tarjeta.getStyleClass().add("dialogo-ancho");
        Label intro = new Label("Lo que " + cajero.nombre() + " puede hacer cuando no estás. Vender, cobrar y hacer "
                + "su corte siempre puede. Si quitas un permiso, vale desde su siguiente acción.");
        intro.setWrapText(true);
        intro.setMinHeight(Region.USE_PREF_SIZE);
        cuerpo.getChildren().add(intro);
        for (Permiso p : Permiso.values()) {
            CheckBox casilla = new CheckBox(p.etiqueta());
            Label ayuda = new Label(p.descripcion() + (p.necesitaVer()
                    ? " Necesita «" + Permiso.VER_INVENTARIO.etiqueta() + "»." : ""));
            ayuda.getStyleClass().add("texto-suave");
            ayuda.setWrapText(true);
            ayuda.setMinHeight(Region.USE_PREF_SIZE);
            ayuda.setLabelFor(casilla);
            VBox fila = new VBox(casilla, ayuda);
            fila.getStyleClass().add("campo-formulario");
            casillas.put(p, casilla);
            cuerpo.getChildren().add(fila);
        }
        // Sin «Ver productos e inventario», lo que depende de verlos no se puede marcar
        casillas.get(Permiso.VER_INVENTARIO).selectedProperty().addListener((o, antes, ahora) -> ajustarDependientes());
        mostrar(vistos);
        // Espacio marca la casilla enfocada; Enter guarda (las casillas no usan Enter)
        cuerpo.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                e.consume();
                guardar();
            }
        });
        botonCancelar();
        boton("Guardar permisos  Enter", true, this::guardar);
    }

    private void mostrar(Set<Permiso> permisos) {
        casillas.forEach((p, c) -> c.setSelected(permisos.contains(p)));
        ajustarDependientes();
    }

    private void ajustarDependientes() {
        boolean ver = casillas.get(Permiso.VER_INVENTARIO).isSelected();
        casillas.forEach((p, c) -> {
            if (p.necesitaVer()) {
                if (!ver) {
                    c.setSelected(false);
                }
                c.setDisable(!ver);
            }
        });
    }

    private Set<Permiso> marcados() {
        Set<Permiso> s = EnumSet.noneOf(Permiso.class);
        casillas.forEach((p, c) -> {
            if (c.isSelected()) {
                s.add(p);
            }
        });
        return s;
    }

    private void guardar() {
        limpiarError();
        Set<Permiso> guardados;
        try {
            guardados = Contenedor.usuarios().cambiarPermisos(cajero.id(), vistos, marcados());
        } catch (UsuarioService.PermisosCambiados e) {
            // Lo que había cambió: se muestra lo actual y el jefe decide otra vez
            vistos = copia(e.actuales());
            mostrar(vistos);
            error(e.getMessage());
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al jefe, qué hacer
            error("No se pudieron guardar los permisos. Intenta de nuevo; si sigue, reinicia la aplicación.");
            return;
        }
        aceptar(new Resultado(guardados, "Permisos de «" + cajero.nombre() + "»: "
                + UsuarioService.describir(guardados) + "."));
    }

    private static Set<Permiso> copia(Set<Permiso> permisos) {
        return permisos.isEmpty() ? EnumSet.noneOf(Permiso.class) : EnumSet.copyOf(permisos);
    }

    @Override
    protected Node enfoqueInicial() {
        return casillas.get(Permiso.VER_INVENTARIO);
    }
}
