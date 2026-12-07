## Ronda 5 · verificación (G1d)

Revisa **solo** si los cambios resuelven el hallazgo de Sol de la ronda 4 (respuesta en
`contexto/revisiones/v101-G1d/respuesta-r4.md`) y si crean un riesgo nuevo.

Archivos tocados en esta ronda:
- `modulos/administrador/dialogos/UsuarioDialogo.java`: el cambio de secreto en segundo plano, `ocupar` y
  `cerrablePorEsc`.
- `modulos/administrador/secciones/UsuariosSeccion.java`: `cambiarActivo` en segundo plano y `ocupar`.
- `core/service/Permisos.java`: el mensaje de interrupción.
- Pruebas: `VistasTest.elJefeCambiaSuContrasenaYVuelveAlLoginConUnAviso` y `JefeAdministracionTest`.

Captura nueva: `13d-contrasena-guardando`, el diálogo mientras guarda. No repitas temas resueltos ni abras temas
ajenos. Formato obligatorio.
