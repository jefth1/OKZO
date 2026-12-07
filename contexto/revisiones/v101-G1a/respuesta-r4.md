# Respuesta de Opus · G1a · ronda 4

Sonnet aprobó (su nota BAJA es deliberada: sin copia completa no se borra el original). Hallazgos de Sol aceptados.
`ArranqueTest` y suite completa en verde.

1. Borrando sin verificar el conjunto → el registro guarda los tamaños de la base y del WAL (−1 si no había). En
   *borrando* solo se borra el original si la copia tiene la base y el WAL con esos tamaños (y no tiene WAL si no
   había). Pruebas: `borrandoConLaCopiaSinSuWalNoBorraElOriginal`, `borrandoSinLaCopia…`, `…Borrando…`.
2. Temporal sin revisar → antes de apartarlo, el temporal pasa `detener` (bloqueo, acceso, versión) en la regla 1 y en
   la 3; si algo lo impide, se devuelve ese resultado sin tocar el temporal ni «en curso». Prueba:
   `unTemporalBloqueadoNoSeAparta`.
3. Copiando que borra un archivo ajeno → la copia va a una **carpeta propia** `<prefijo>-<fecha>/` creada en exclusiva
   (`createDirectory` falla si existe; se prueba otro sufijo). Al reanudar *copiando* se quitan solo `okzo.db` y su WAL
   de esa carpeta y la carpeta vacía; si tiene algo más, se detiene sin borrarlo. Pruebas:
   `copiandoNoBorraUnArchivoAjenoDentroDeLaCarpeta`, `…Copiando…`, `apartarCopiaBaseYWalAntesDeBorrar`.
