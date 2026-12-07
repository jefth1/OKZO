## Ronda 6 · verificación (G1c)

Ronda de verificación: revisa **solo** si los cambios resuelven los hallazgos de Sol de la ronda 5 (respuesta en
`contexto/revisiones/v101-G1c/respuesta-r5.md`) y si crean un riesgo nuevo.

Archivos tocados:
- `core/datos/Restauracion.java`:
  - `privadaSegura`, usado en `nuevoTemporal`, `fijarPendiente` e `instalarSiHay`;
  - `destinoDe`, con la ruta real en la marca;
  - las sincronizaciones en `nuevaCarpeta` y `guardarAparte`.
- `RestauracionServiceTest`: 28 pruebas.

No repitas temas resueltos ni abras temas ajenos. Formato obligatorio.
