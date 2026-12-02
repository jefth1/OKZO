package com.pos.modulos.comun;

import java.io.File;
import com.pos.core.util.LibroExcel.Destino;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.Node;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Elegir dónde guardar un Excel o cuál abrir. La pantalla siempre pasa por aquí; las pruebas cambian el
 * {@link Elector} para no abrir el diálogo del sistema.
 */
public final class Archivos {

    /** Quién elige el archivo. */
    public interface Elector {
        /** @return el archivo elegido, o null si se canceló */
        Path guardar(Window ventana, String titulo, String nombreSugerido);

        /** @return el archivo elegido, o null si se canceló */
        Path abrir(Window ventana, String titulo);
    }

    private static Elector elector = new DelSistema();

    private Archivos() {
    }

    /** Solo pruebas. */
    public static void usar(Elector nuevo) {
        elector = nuevo == null ? new DelSistema() : nuevo;
    }

    /**
     * Dónde guardar un .xlsx. null si se canceló. Solo se puede reemplazar si el archivo <b>ya existía al
     * elegirlo</b> con ese nombre exacto (el diálogo del sistema le preguntó al jefe). Un nombre libre al elegir,
     * o al que OKZO le agregó «.xlsx», nunca reemplaza: si al guardar ya existe, queda «nombre (2).xlsx».
     */
    public static Destino guardarExcel(Node desde, String titulo, String nombreSugerido) {
        Path p = elector.guardar(ventana(desde), titulo, nombreSugerido);
        if (p == null) {
            return null;
        }
        if (p.getFileName().toString().toLowerCase().endsWith(".xlsx")) {
            return new Destino(p, Files.exists(p));
        }
        return new Destino(p.resolveSibling(p.getFileName() + ".xlsx"), false);
    }

    /** Qué .xlsx abrir. null si se canceló. */
    public static Path abrirExcel(Node desde, String titulo) {
        return elector.abrir(ventana(desde), titulo);
    }

    private static Window ventana(Node n) {
        return n == null || n.getScene() == null ? null : n.getScene().getWindow();
    }

    /** El diálogo de archivos del sistema, en la carpeta Documentos (o la personal). */
    private static final class DelSistema implements Elector {

        private File ultimaCarpeta;

        private FileChooser nuevo(String titulo) {
            FileChooser f = new FileChooser();
            f.setTitle(titulo);
            f.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
            f.setInitialDirectory(carpetaInicial());
            return f;
        }

        private File carpetaInicial() {
            if (ultimaCarpeta != null && ultimaCarpeta.isDirectory()) {
                return ultimaCarpeta;
            }
            Path casa = Path.of(System.getProperty("user.home"));
            for (String nombre : new String[] {"Documentos", "Documents"}) {
                if (Files.isDirectory(casa.resolve(nombre))) {
                    return casa.resolve(nombre).toFile();
                }
            }
            return casa.toFile();
        }

        @Override
        public Path guardar(Window ventana, String titulo, String nombreSugerido) {
            FileChooser f = nuevo(titulo);
            f.setInitialFileName(nombreSugerido);
            return recordar(f.showSaveDialog(ventana));
        }

        @Override
        public Path abrir(Window ventana, String titulo) {
            return recordar(nuevo(titulo).showOpenDialog(ventana));
        }

        private Path recordar(File elegido) {
            if (elegido == null) {
                return null;
            }
            ultimaCarpeta = elegido.getParentFile();
            return elegido.toPath();
        }
    }
}
