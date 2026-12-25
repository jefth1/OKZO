package com.pos.modulos.comun;

import java.io.File;
import com.pos.core.util.LibroExcel.Destino;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.Node;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Elegir dónde guardar un Excel, o qué archivo o carpeta abrir. La pantalla siempre pasa por aquí; las pruebas cambian el
 * {@link Elector} para no abrir el diálogo del sistema.
 */
public final class Archivos {

    /** Quién elige el archivo. */
    public interface Elector {
        /** @return el archivo elegido, o null si se canceló */
        Path guardar(Window ventana, String titulo, String nombreSugerido);

        /** @return el archivo elegido, o null si se canceló */
        Path abrir(Window ventana, String titulo);

        /** @return la carpeta elegida, o null si se canceló */
        default Path carpeta(Window ventana, String titulo) {
            return null;
        }

        /** @return el respaldo (.db) elegido para restaurar, o null si se canceló */
        default Path respaldo(Window ventana, String titulo, Path carpetaInicial) {
            return null;
        }

        /** @return la imagen elegida, o null si se canceló */
        default Path imagen(Window ventana, String titulo) {
            return null;
        }
    }

    private static Elector elector = new DelSistema();

    private Archivos() {
    }

    /** Solo pruebas. */
    public static void usar(Elector nuevo) {
        elector = nuevo == null ? new DelSistema() : nuevo;
    }

    /**
     * Dónde guardar un .xlsx. null si se canceló. <b>OKZO nunca sobrescribe un archivo</b>: si al guardar el nombre
     * ya existe (aunque el diálogo del sistema haya preguntado), queda «nombre (2).xlsx» y el aviso dice cuál. Así
     * ningún libro del jefe se pierde por una confirmación que no se puede comprobar.
     */
    public static Destino guardarExcel(Node desde, String titulo, String nombreSugerido) {
        Path p = elector.guardar(ventana(desde), titulo, nombreSugerido);
        if (p == null) {
            return null;
        }
        if (p.getFileName().toString().toLowerCase().endsWith(".xlsx")) {
            return new Destino(p, false);
        }
        return new Destino(p.resolveSibling(p.getFileName() + ".xlsx"), false);
    }

    /** En qué carpeta guardar (p. ej. un respaldo en una memoria USB). null si se canceló. */
    public static Path elegirCarpeta(Node desde, String titulo) {
        return elector.carpeta(ventana(desde), titulo);
    }

    /** Qué respaldo (.db) restaurar, empezando en la carpeta indicada si existe. null si se canceló. */
    public static Path abrirRespaldo(Node desde, String titulo, Path carpetaInicial) {
        return elector.respaldo(ventana(desde), titulo, carpetaInicial);
    }

    /** De dónde importar productos: un .xlsx o la base de otro punto de venta (.fdb). null si se canceló. */
    public static Path abrirInventario(Node desde, String titulo) {
        return elector.abrir(ventana(desde), titulo);
    }

    /** Qué imagen usar (PNG o JPG). null si se canceló. */
    public static Path abrirImagen(Node desde, String titulo) {
        return elector.imagen(ventana(desde), titulo);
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
            FileChooser f = new FileChooser();
            f.setTitle(titulo);
            f.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel o Abarrotes Punto de Venta (*.xlsx, *.fdb)",
                    "*.xlsx", "*.fdb", "*.XLSX", "*.FDB"));
            f.setInitialDirectory(carpetaInicial());
            return recordar(f.showOpenDialog(ventana));
        }

        @Override
        public Path respaldo(Window ventana, String titulo, Path inicial) {
            FileChooser f = new FileChooser();
            f.setTitle(titulo);
            f.getExtensionFilters().add(new FileChooser.ExtensionFilter("Respaldo de OKZO (*.db)", "*.db"));
            f.setInitialDirectory(inicial != null && Files.isDirectory(inicial) ? inicial.toFile() : carpetaInicial());
            return recordar(f.showOpenDialog(ventana));
        }

        @Override
        public Path imagen(Window ventana, String titulo) {
            FileChooser f = new FileChooser();
            f.setTitle(titulo);
            // En Linux las mayúsculas cuentan: sin repetirlas, «LOGO.PNG» no aparecería
            f.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagen (PNG o JPG)", "*.png", "*.jpg", "*.jpeg",
                    "*.PNG", "*.JPG", "*.JPEG"));
            f.setInitialDirectory(carpetaInicial());
            return recordar(f.showOpenDialog(ventana));
        }

        @Override
        public Path carpeta(Window ventana, String titulo) {
            javafx.stage.DirectoryChooser d = new javafx.stage.DirectoryChooser();
            d.setTitle(titulo);
            d.setInitialDirectory(carpetaInicial());
            File elegida = d.showDialog(ventana);
            return elegida == null ? null : elegida.toPath();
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
