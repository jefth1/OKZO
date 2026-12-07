VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] Si una pieza se agrega al ticket y luego falla la consulta de ventas en pausa durante el refresco, Caja muestra «No se pudo completar» y pide reintentar. La pieza ya está en el ticket, pero el código sigue seleccionado porque el fallo interrumpe el escaneo antes de vaciar el campo. [VentaService.java:87](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:87) · [CajaController.java:173](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:173) · [CajaController.java:187](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:187) · [CajaController.java:218](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:218) · [CajaController.java:577](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:577)  
   Por qué importa: Si el cajero sigue el aviso y pulsa Enter, puede sumar otra pieza y cobrarla de más.  
   Sugerencia: Vaciar el código en cuanto el servicio agregue el producto. Si después falla el refresco, indicar que el producto quedó en el ticket y que falló la actualización de la pantalla.

## Choques con el resto del proyecto

- El flujo de escaneo exige vaciar el campo cuando el producto ya quedó en el ticket y conservar el código cuando corresponde reintentar. [05-modulos.md:89](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:89)

## Lo que está bien

- El hallazgo de la ronda 5 quedó corregido. Si la cancelación falla después de la confirmación que muestra la captura 14b, Caja presenta un aviso genérico, devuelve el foco al escaneo y conserva el aviso aunque también falle el refresco. El servicio limpia el ticket solo después de que termina la transacción. [CajaController.java:343](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:343) · [CajaController.java:577](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:577) · [CajaController.java:593](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:593) · [VentaService.java:238](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:238)

Verificación estática de v101-G2a, ronda 6. Suite sin ejecutar en esta revisión.