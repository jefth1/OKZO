VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [VentaService.java:71](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:71), [VentaService.java:81](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:81) — Escanear y cambiar cantidad con F3 todavía consultan la toma y el turno por separado. Si otra ventana recupera y cobra la venta y hace el corte entre ambas consultas, `exigirAbierto()` lanza el aviso de caja cerrada. En F3, eso ocurre antes de la segunda comprobación de la toma.  
   Por qué importa: El cajero sigue viendo una venta que ya se cobró y recibe la indicación de abrir caja. El servicio solo vacía la copia al detectar `TomaPerdidaException`. [TurnoService.java:56](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/TurnoService.java:56), [VentaService.java:458](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:458).  
   Sugerencia: Para escaneo y F3, comprobar la toma y luego el turno dentro de la misma transacción `IMMEDIATE`. En F3, conservar ahí la escritura de la bitácora. La prueba existente completa el corte antes de invocar el escaneo. Agregar un caso que intercale el corte entre las consultas y compruebe el aviso y el descarte del ticket. [CajaReglasTest.java:368](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/service/CajaReglasTest.java:368).

## Choques con el resto del proyecto

Conservar la copia en pantalla en ese intervalo contradice la decisión de descartarla con aviso cuando pierde la toma. [contexto/05-modulos.md:18](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:18).

## Lo que está bien

- La corrección de la ronda 7 cubre pausa y cobro. Ambos vuelven a comprobar la toma dentro de la transacción `IMMEDIATE` antes de validar el turno. Cancelar también comprueba la toma antes de eliminar el registro de origen y consumir la autorización. [VentaService.java:144](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:144), [VentaService.java:275](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:275), [VentaService.java:223](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:223), [ConexionBD.java:115](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/ConexionBD.java:115).

Revisión estática del código y de las pruebas fuente. La suite de Maven quedó sin ejecutar.