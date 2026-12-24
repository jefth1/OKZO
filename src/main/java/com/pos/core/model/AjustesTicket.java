package com.pos.core.model;

/**
 * Cómo se imprime el ticket en esta tienda.
 *
 * @param impresora  nombre de la impresora en esta computadora, o null si no se imprime
 * @param automatico imprimir al cobrar; si no, solo cuando el cajero lo pide
 * @param abreCajon  el cajón de dinero está conectado a la impresora y se abre al cobrar en efectivo
 * @param sinAcentos la impresora no imprime bien los acentos: se imprimen las letras sin ellos
 * @param logo       imagen que va hasta arriba, o null
 * @param conNombre  imprimir también el nombre de la tienda en letras (sin logo, siempre va)
 * @param encabezado dirección, teléfono, RFC… (hasta 4 renglones)
 * @param pie        mensaje al final del ticket
 */
public record AjustesTicket(String impresora, Papel papel, boolean automatico, boolean abreCajon, boolean sinAcentos,
                            LogoTicket logo, boolean conNombre, String encabezado, String pie) {

    /** Se guarda por su nombre de enum: no renombrar las constantes. */
    public enum Papel {
        MM80("Térmica de 80 mm", 48),
        MM58("Térmica de 58 mm", 32),
        /** Con el controlador de la impresora, como cualquier documento: tinta, láser o una térmica que no entiende ESC/POS. */
        HOJA("Impresora normal", 48);

        private final String etiqueta;
        private final int letras;

        Papel(String etiqueta, int letras) {
            this.etiqueta = etiqueta;
            this.letras = letras;
        }

        public String etiqueta() {
            return etiqueta;
        }

        /** Letras que caben en un renglón. */
        public int letras() {
            return letras;
        }
    }

    public boolean hayImpresora() {
        return impresora != null;
    }
}
