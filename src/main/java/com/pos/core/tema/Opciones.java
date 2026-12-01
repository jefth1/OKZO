package com.pos.core.tema;

/**
 * Enumeraciones de las opciones de apariencia que elige cada trabajador.
 * Se agrupan aquí porque son pequeñas y siempre se usan juntas.
 */
public final class Opciones {

    private Opciones() {
    }

    /** Variante de color de la estación. */
    public enum ModoColor implements Opcion {
        CLARO("Claro"),
        OSCURO("Oscuro");

        private final String etiqueta;

        ModoColor(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String etiqueta() {
            return etiqueta;
        }
    }

    /** Tamaño base de letra; toda la interfaz escala a partir de él (medidas en em). */
    public enum TamanoLetra implements Opcion {
        PEQUENA("Pequeña", 13),
        NORMAL("Normal", 15),
        GRANDE("Grande", 17),
        MUY_GRANDE("Muy grande", 20);

        private final String etiqueta;
        private final int px;

        TamanoLetra(String etiqueta, int px) {
            this.etiqueta = etiqueta;
            this.px = px;
        }

        @Override
        public String etiqueta() {
            return etiqueta;
        }

        public int px() {
            return px;
        }
    }

    /** Espaciado de botones y campos: compacta para monitores chicos, táctil para dedos. */
    public enum Densidad implements Opcion {
        COMPACTA("Compacta", "densidad-compacta"),
        COMODA("Cómoda", "densidad-comoda"),
        TACTIL("Táctil", "densidad-tactil");

        private final String etiqueta;
        private final String claseCss;

        Densidad(String etiqueta, String claseCss) {
            this.etiqueta = etiqueta;
            this.claseCss = claseCss;
        }

        @Override
        public String etiqueta() {
            return etiqueta;
        }

        /** Clase CSS que se pone en la raíz de la pantalla (ver base.css). */
        public String claseCss() {
            return claseCss;
        }
    }

    /** Cómo se navega el panel del jefe. */
    public enum Navegacion implements Opcion {
        MENU_LATERAL("Menú lateral"),
        PESTANAS("Pestañas"),
        TARJETAS("Tarjetas");

        private final String etiqueta;

        Navegacion(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String etiqueta() {
            return etiqueta;
        }
    }

    /** Cómo ocupa la ventana el monitor. */
    public enum ModoPantalla implements Opcion {
        VENTANA("Ventana"),
        MAXIMIZADA("Maximizada"),
        PANTALLA_COMPLETA("Pantalla completa");

        private final String etiqueta;

        ModoPantalla(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String etiqueta() {
            return etiqueta;
        }
    }
}
