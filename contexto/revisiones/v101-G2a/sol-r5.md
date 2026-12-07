VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [CajaController.java:343](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:343) · [CajaController.java:560](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:560) · [ConexionBD.java:75](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/ConexionBD.java:75) — Si el jefe confirma y luego falla la apertura de la transacción de cancelación, `intentar()` ya limpió el aviso de Caja y deja escapar `DatosException`. El diálogo ya está cerrado y el ticket sigue en curso.  
   Por qué importa: El jefe pulsa «Confirmar», vuelve a ver la venta y no recibe una explicación ni una indicación para reintentar.  
   Sugerencia: Capturar el fallo técnico de la cancelación en Caja y mostrar allí un mensaje genérico con el siguiente paso. Proteger también el refresco posterior para conservar el aviso de la operación.

## Choques con el resto del proyecto

- Las reglas de Caja exigen explicar qué pasó y qué hacer ante un fallo técnico. [04-ux-seguridad.md:20](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/04-ux-seguridad.md:20) · [04-ux-seguridad.md:36](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/04-ux-seguridad.md:36)

## Lo que está bien

- Al volver del panel, un fallo de refresco conserva el aviso que explica por qué se rechazó la salida. Caja recupera el foco del escaneo o del diálogo activo. [CajaController.java:93](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:93)
- Ambas rutas de autorización entregan el resultado fuera del bloque que captura errores de emisión. Si falla el refresco al cerrar la confirmación que se ve en la captura 14b, Caja reactiva la barra, solicita el foco de escaneo y continúa con la cancelación. [AutorizacionDialogo.java:63](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/AutorizacionDialogo.java:63) · [CajaController.java:541](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:541) · [Dialogo.java:209](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/comun/Dialogo.java:209)

Verificación estática de v101-G2a, ronda 5. Suite sin ejecutar en esta revisión.