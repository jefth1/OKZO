## Ronda 3 · verificación (G1d)

Revisa **solo** si los cambios resuelven los hallazgos de Sol de la ronda 2 (respuesta en
`contexto/revisiones/v101-G1d/respuesta-r2.md`) y si crean un riesgo nuevo, sobre todo de bloqueo mutuo o de orden de
candados.

Archivos tocados en esta ronda:
- `core/service/Permisos.java`: `REVOCACIONES`, `revocando` y `siElJefeSigueVigente`.
- `UsuarioService`: `cambiarPin`, `cambiarContrasena` y `cambiarActivo`.
- `ExcelService.publicarConSesion`.
- `RespaldoService.respaldarAhora`.
- `LoginController`.
- Pruebas: `JefeAdministracionTest` (prueba nueva de concurrencia) y `VistasTest`.

La interfaz no cambió. No repitas temas resueltos ni abras temas ajenos. Formato obligatorio.
