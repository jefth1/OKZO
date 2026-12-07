## Ronda 5 · verificación (G1c)

Ronda de verificación: revisa **solo** si los cambios resuelven los hallazgos de Sol de la ronda 4 (respuesta en
`contexto/revisiones/v101-G1c/respuesta-r4.md`) y si crean un riesgo nuevo.

Archivos tocados:
- `core/datos/Restauracion.java`:
  - la carpeta privada por base (`carpetaRestauracion`, `archivoPendiente`, `archivoMarca`, `nuevoTemporal`);
  - `destino` en la marca, comprobado en `instalarSiHay`;
  - la limpieza limitada a esa carpeta;
  - el nombre de la copia fallida y las sincronizaciones.
- `core/service/RestauracionService.java`: `preparar` usa `nuevoTemporal`.
- `RestauracionServiceTest`: 26 pruebas.

No repitas temas resueltos ni abras temas ajenos. Formato obligatorio.
