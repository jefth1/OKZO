VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [AutorizacionDialogo.java:32](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/AutorizacionDialogo.java:32) · [AuthService.java:175](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/AuthService.java:175) · [DevolucionService.java:133](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/DevolucionService.java:133) — La confirmación sin contraseña también autoriza devoluciones. El diálogo la ofrece para cualquier operación si la sesión es de jefe, el servicio emite la autorización propia para `DEVOLUCION` y el reembolso la acepta.
   Por qué importa: G2.1 aprueba la excepción al cancelar. El código también elimina la comprobación de contraseña para una salida de efectivo.
   Sugerencia: Limitar la autorización propia a las operaciones de cancelación en `AuthService` y conservar el diálogo con contraseña para devoluciones. Cubrir ambas rutas con pruebas de servicio.

2. [MEDIA] [PanelAdministradorController.java:65](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/PanelAdministradorController.java:65) · [ConfiguracionSeccion.java:198](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/ConfiguracionSeccion.java:198) — Volver de Caja a Configuración sobrescribe el nombre de la tienda y el horario de alcohol que el jefe dejó escritos sin guardar. El gancho de regreso llama a `alMostrar()`, que repone los valores guardados y limpia los avisos.
   Por qué importa: El jefe que interrumpe una edición para atender una venta pierde lo capturado sin aviso.
   Sugerencia: Refrescar al volver los datos que cambian durante la venta y conservar los campos editados junto con su referencia de validación.

3. [MEDIA] [Navegador.java:81](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/Navegador.java:81) · [Navegador.java:162](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/Navegador.java:162) · [CajaController.java:149](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:149) — Si falla la pausa al salir desde el panel, el regreso a Caja vuelve a consultar la base mediante `refrescar()`. Si esa lectura también falla, la excepción interrumpe la ruta antes de que el manejador de la X llegue a `e.consume()`.
   Por qué importa: El rechazo del cierre y la recuperación dependen de otra consulta justo cuando el guardado ya falló.
   Sugerencia: Hacer que el cierre se rechace aunque falle el refresco. Mostrar la Caja conservada con su ticket y el aviso de guardado, y tratar la actualización de datos como un paso independiente.

## Choques con el resto del proyecto

- [contexto/04-ux-seguridad.md:26](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/04-ux-seguridad.md:26) y [contexto/05-modulos.md:80](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:80) mantienen la contraseña para devoluciones. La excepción aprobada figura en [contexto/05-modulos.md:456](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:456).

## Lo que está bien

- La prueba de vistas comprueba que el ticket se conserva al alternar entre Caja y el panel y queda en pausa al cerrar con la X desde el panel. [VistasTest.java:1786](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:1786)
- La cancelación registra al jefe como operador y autorizante. El servicio comprueba su identidad y vigencia, y consume la autorización para la operación y la sesión correspondientes. [VentaService.java:238](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:238) · [Permisos.java:121](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Permisos.java:121) · [AuthService.java:254](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/AuthService.java:254)

Revisión estática. Los reportes existentes de Maven registran 336 pruebas aprobadas y una omitida.