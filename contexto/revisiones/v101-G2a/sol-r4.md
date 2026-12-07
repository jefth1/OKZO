VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [CajaController.java:605](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:605) · [CajaController.java:92](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:92) · [Navegador.java:191](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/Navegador.java:191) — Si falla la pausa al salir desde el panel y también falla el refresco al volver a Caja, el aviso «No se pudo actualizar la caja» reemplaza en la misma etiqueta el aviso de que la venta no se pudo guardar.  
   Por qué importa: La sesión y el ticket se conservan, pero el jefe pierde la explicación de por qué se rechazó el cierre y qué puede hacer.  
   Sugerencia: Dar prioridad al aviso del cierre rechazado y conservar la recuperación del foco aunque falle el refresco.

2. [MEDIA] [AutorizacionDialogo.java:63](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/AutorizacionDialogo.java:63) · [Dialogo.java:208](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/comun/Dialogo.java:208) · [CajaController.java:538](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:538) — Al confirmar la cancelación en curso, `aceptar()` retira el diálogo y ejecuta `refrescar()` antes de entregar la autorización. Si falla esa consulta, la cancelación no se ejecuta, el mensaje se escribe en el diálogo ya retirado y la barra superior queda deshabilitada.  
   Por qué importa: El jefe ve desaparecer la confirmación, conserva la venta en pantalla y queda sin explicación ni foco de escaneo.  
   Sugerencia: Limitar la captura de errores de autorización a su emisión. Al cerrar el diálogo, restaurar el foco y la barra aunque falle el refresco, y mostrar cualquier fallo posterior en la pantalla que siga visible.

## Choques con el resto del proyecto

- G1.2 exige explicar cómo continuar cuando se rechaza el cierre. Las reglas de Caja también exigen mostrar un mensaje al usuario ante un fallo técnico y devolver el foco al escaneo. [05-modulos.md:382](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:382) · [04-ux-seguridad.md:12](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/04-ux-seguridad.md:12) · [04-ux-seguridad.md:36](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/04-ux-seguridad.md:36)

## Lo que está bien

- Si falla la emisión de la autorización, el diálogo permanece abierto con un mensaje y permite reintentar. En la ruta con contraseña, el campo se borra antes de validarla y recupera el foco tras el fallo. [AutorizacionDialogo.java:63](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/AutorizacionDialogo.java:63)
- Al volver del panel, Caja solicita el foco para el escaneo o para el diálogo activo incluso si falla el refresco. [CajaController.java:92](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:92)

Verificación estática de v101-G2a, ronda 4. Suite sin ejecutar en esta revisión.