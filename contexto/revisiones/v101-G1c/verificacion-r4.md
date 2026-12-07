## Ronda 4 · verificación (G1c)

Ronda de verificación: revisa **solo** si los cambios resuelven los hallazgos de la ronda 3 (respuesta en
`contexto/revisiones/v101-G1c/respuesta-r3.md`) y si crean un riesgo nuevo.

Archivos tocados:
- `core/datos/Restauracion.java`:
  - `reemplazarTomada`, que lee por un canal que se cierra después del reemplazo, con `cerrarSinDetener`;
  - una sola inspección en `instalarSiHay`;
  - `DIARIOS` con `-journal`, usado en `guardarAparte` y `apartarSueltos`;
  - nombres por base: `archivoPendiente`, `archivoMarca` y `prefijoTemporal`.
- `core/service/RestauracionService.java`: el nombre del temporal.
- `configuracion-inicial.fxml` y `ConfiguracionInicialController`: el aviso.
- `restaurar-respaldo.fxml`: el texto del paso 3.
- Pruebas: `RestauracionServiceTest` (24) y `VistasTest` (nombres de archivo).

No repitas temas resueltos ni abras temas ajenos. Formato obligatorio.
