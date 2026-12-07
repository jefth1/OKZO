# Respuesta de Opus · G1a · ronda 6

Sonnet aprobó. Su nota BAJA no se aplica: con `-Dokzo.db` (pruebas, instalaciones especiales) la base puede tener otro
nombre, y el riesgo ya está acotado por el patrón del destino y la copia verificada por tipo y tamaño.

## Sol
1. Unión de NTFS vista como directorio → `esCarpetaPropia`: lee los atributos sin seguir enlaces y exige
   `isDirectory()`, `!isOther()` y `!isSymbolicLink()`; además, la **ruta real** del destino (`toRealPath()`) debe ser
   exactamente `carpetaDatos.toRealPath()/<nombre>`. Una unión o un enlace resuelve a otro lugar y se rechaza en
   cualquier sistema, aunque Java la reporte como directorio. Prueba de regresión
   `copiandoConDestinoEnUnionDeNtfsNoBorraElOriginal` (`@EnabledOnOs(WINDOWS)`, crea la unión con `mklink /J`; corre
   en el CI de Windows que se agrega en G4). En Linux sigue la de enlace simbólico. Suite completa en verde.
