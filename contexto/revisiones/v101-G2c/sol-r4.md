VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:376` — La instrucción de dejar toda la cantidad en el renglón del precio nuevo puede duplicar peso en productos a granel. Si el ticket tiene 0.350 kg al precio anterior y 0.200 kg al vigente, escanear el producto abre un tercer renglón. Si el cajero pone 0.550 kg en ese renglón con F3 y quita el anterior, quedan 0.750 kg. El renglón de 0.200 kg sigue en el ticket. [CajaController.java:213](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:213) · [CajaController.java:295](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:295) · [Ticket.java:94](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Ticket.java:94)  
   Por qué importa: Si el cliente lleva 0.550 kg, Caja cobra y descuenta del inventario 0.200 kg de más. [VentaService.java:385](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:385)  
   Sugerencia: Dar una instrucción específica para granel. Al volver a escanear, captura el peso del renglón al precio anterior y luego quita ese renglón. Conserva los que ya tienen el precio vigente.

## Choques con el resto del proyecto

El aviso de G2c aplica a granel la instrucción para productos por pieza. En granel, cada escaneo pide el peso y F3 modifica únicamente el renglón seleccionado. [05-modulos.md:47](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:47)

## Lo que está bien

- La corrección resuelve el ejemplo de la ronda 3 para leche por pieza. El escaneo suma una al renglón de $31.00, F3 lo deja en cinco y, al quitar el renglón de $29.50, quedan cinco piezas por $155.00. Las capturas 16a2 y 16a3 muestran el aviso actualizado, y la prueba comprueba su texto. [Ticket.java:94](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Ticket.java:94) · [Ticket.java:120](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Ticket.java:120) · [VistasTest.java:575](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:575)
- Revisión estática del commit `7b19657` con las capturas adjuntas. Sin ejecución de Maven.