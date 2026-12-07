VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:376` — La instrucción para aplicar el precio nuevo omite conservar la cantidad. Si el renglón anterior tiene tres piezas de leche, escanear una vez agrega una sola pieza al precio vigente y quitar el renglón anterior elimina las tres piezas originales. [CajaController.java:376](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:376) · [CajaController.java:229](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:229) · [Ticket.java:98](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Ticket.java:98)  
   Por qué importa: Si el cajero sigue el aviso, puede entregar tres piezas y cobrar y descontar del inventario solo una.  
   Sugerencia: Indicar que copie la cantidad con F3 o capture el mismo peso antes de quitar el renglón anterior.

2. [MEDIA] `CajaController.java:508` — En el caso de la captura 16a, si el cajero elige «Corregir» o pulsa Esc, vuelve con F12 y confirma «Quitar del ticket», el aviso del precio de la leche se pierde. F12 vuelve a revisar el catálogo, pero pasa una lista de cambios de precio vacía. La confirmación reemplaza el aviso anterior con el resultado del retiro. [CajaController.java:434](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:434) · [CajaController.java:443](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:443) · [CajaController.java:508](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:508)  
   Por qué importa: La leche sigue a $29.50 y desaparece la comparación con el precio vigente de $31.00 justo antes de cobrar.  
   Sugerencia: Conservar el resultado completo de la revisión en F12 y mostrar los cambios de precio de los renglones restantes junto con la confirmación del retiro.

3. [MEDIA] `CajaController.java:502` — Si falla la consulta del catálogo al pulsar F12, Caja registra el error en consola, sustituye el resultado por una lista vacía y abre la captura de pagos. [CajaController.java:502](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:502) · [VentaService.java:265](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:265)  
   Por qué importa: El cajero puede pedir el pago sobre un total que incluye un producto que la validación final rechazará.  
   Sugerencia: Mantener el ticket en Caja, avisar que no se pudo verificar el catálogo y devolver el foco al escaneo para reintentar con F12.

## Choques con el resto del proyecto

Abrir la captura de pagos tras fallar la consulta deja sin verificar el aviso previo al cobro previsto por G2.5. [05-modulos.md:512](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:512)

## Lo que está bien

- La confirmación directa conserva el aviso de precio, como muestra 16a2. Si ningún renglón está disponible, F12 vuelve a ofrecer la pausa y la cancelación, que exige autorización en el servicio. [VistasTest.java:544](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:544) · [VistasTest.java:565](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:565) · [VentaService.java:308](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:308)
- `quitarVarios` verifica la toma, protege el último renglón reanudado, registra las bajas en una transacción y modifica el ticket después de confirmarla. El cobro final vuelve a validar disponibilidad, unidad y alcohol antes de registrar la venta y descontar existencias. [VentaService.java:234](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:234) · [VentaService.java:366](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:366)
- Revisión estática del commit `b2d1c6d` con las capturas adjuntas. Sin ejecución de Maven.