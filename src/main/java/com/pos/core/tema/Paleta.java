package com.pos.core.tema;

/**
 * Colores de una estación en un modo (claro u oscuro), en formato hexadecimal.
 *
 * <p>Los primeros nueve colores pintan la interfaz y los demás dibujan la escena del ocaso.
 * Los contrastes de texto/fondo y texto/botón se verificaron (≥ 4.5:1, WCAG AA).
 *
 * @param fondo         fondo general de las pantallas
 * @param superficie    tarjetas, campos y botones normales
 * @param superficie2   superficie teñida: paneles laterales, selección
 * @param texto         texto principal
 * @param textoSuave    texto secundario y etiquetas
 * @param linea         bordes y separadores
 * @param primario      color de acción (Cobrar, Entrar, Guardar)
 * @param textoPrimario texto sobre el color primario
 * @param acento        etiquetas especiales (p. ej. "Alcohol")
 * @param cielo1        cielo arriba
 * @param cielo2        cielo a media altura
 * @param cielo3        cielo en el horizonte (lo más cálido del ocaso)
 * @param sol           sol que se oculta
 * @param colina1       colinas lejanas
 * @param colina2       colinas medias
 * @param colina3       colinas cercanas (o el mar en verano)
 * @param textoCielo    texto encima del cielo (barras superiores, lado izquierdo)
 * @param detalle       detalle del paisaje: pétalos (primavera) o pinos (invierno)
 * @param brillo        nieve y destellos del paisaje
 * @param contorno      bordes que indican estado (opción seleccionada, campo enfocado): ≥ 3:1 con la
 *                      superficie. Suele ser el primario; en Verano claro es un naranja más oscuro
 */
public record Paleta(
        String fondo, String superficie, String superficie2,
        String texto, String textoSuave, String linea,
        String primario, String textoPrimario, String acento,
        String cielo1, String cielo2, String cielo3,
        String sol, String colina1, String colina2, String colina3,
        String textoCielo, String detalle, String brillo, String contorno) {
}
