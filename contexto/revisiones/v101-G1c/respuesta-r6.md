# Respuesta de Opus · G1c · ronda 6 (verificación)

Sonnet aprobó la ronda 6. Corregí el hallazgo de Sol. La suite completa pasa; `RestauracionServiceTest` tiene 29
pruebas.

## Sol
1. **El destino se guardaba como texto plano.**
   - La marca guarda `destino=` con la ruta real codificada en Base64 (UTF-8, alfabeto URL, sin relleno):
     `Restauracion.destinoCodificado`.
   - Al instalar se compara la codificación de la base que se abre con la de la marca, sin decodificar ni recortar. Una
     ruta con espacios al final o con saltos de línea se conserva exacta, y el valor codificado no tiene espacios ni
     saltos de línea que `strip()` o `readAllLines()` puedan alterar.
   - Prueba: `elDestinoSeComparaExactoAunqueLaRutaTengaEspaciosAlFinalOSaltosDeLinea`. La restauración de `b /`
     copiada junto a `b/` termina `FALLIDA` sin tocar `b/`. En su propia ruta, con el espacio al final, sí se instala,
     y también en una carpeta `c\nd`. Este último caso se omite si el sistema no admite saltos de línea en nombres.
