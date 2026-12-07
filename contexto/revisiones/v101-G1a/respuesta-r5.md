# Respuesta de Opus · G1a · ronda 5

Sonnet aprobó; su nota BAJA (nombres de los apartados en `05-modulos.md`) quedó corregida. Hallazgos de Sol
aceptados. `ArranqueTest` y suite completa en verde.

Antes de tocar un archivo, `completarApartado` valida ahora todo el registro:
1. Tamaños → la base debe ser ≥ 0; el WAL ≥ −1 (−1 = no había). Las copias cuentan solo si son archivos regulares (sin
   seguir enlaces). En *borrando* hace falta además la carpeta. Prueba: `borrandoConTamanoDeBaseNegativoNoBorraNada`.
2. Destino → debe tener la forma `okzo-<prefijo>-<fecha>[-n]` (no puede ser `.`, `..`, la carpeta de datos ni el
   original) y, si existe, ser una carpeta real (un enlace o archivo con ese nombre detiene sin tocar nada). En
   *copiando* sin carpeta no hay nada que quitar: el original sigue intacto y solo se retira el registro. Pruebas:
   `copiandoConDestinoEnLaPropiaCarpetaNoBorraElOriginal` (destinos `.` y `okzo.db`),
   `copiandoConDestinoEnlazadoNoBorraLoQueApunta`.
