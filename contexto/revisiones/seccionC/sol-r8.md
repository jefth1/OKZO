VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [ProductoDialogo.java:353](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:353) — Volver a Pieza puede quitar la instrucción de revisar un precio que ambas ventanas cambiaron. Si el jefe captura $16 por pieza y la otra ventana guarda $90 por kilo, el diálogo adopta Kilo, conserva los $16 y pide revisarlos por unidad. Al volver a Pieza, desaparece esa parte del aviso porque los $16 ya están en la unidad elegida. El precio había quedado fuera de la instrucción de revisión del conflicto. [VistasTest.java:759](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:759).  
   Por qué importa: Si el precio era el único campo editado en ambas ventanas, el aviso dice «El formulario ya muestra esos cambios», aunque sigue mostrando $16. El siguiente Guardar puede reemplazar los $90 por kilo con $16 por pieza si el producto sigue sin movimientos ni ventas abiertas. [ProductoDialogo.java:305](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:305), [ProductoService.java:127](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ProductoService.java:127).  
   Sugerencia: Mantener «Revisa el precio» en la parte del aviso dedicada al conflicto hasta el siguiente Guardar. En el paso 3e, comprobar que volver a Pieza retira la advertencia sobre la unidad y conserva la instrucción de revisar el precio. [VistasTest.java:765](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:765).

## Choques con el resto del proyecto

La edición concurrente debe pedir revisar los campos que cambiaron en ambas ventanas. Elegir la unidad en que se capturó el precio resuelve la duda sobre cómo interpretarlo, pero sigue pendiente decidir qué precio conservar. [05-modulos.md:132](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:132).

## Lo que está bien

La corrección de la ronda 7 conserva los $15 que el jefe confirmó por kilo cuando la otra ventana guarda $90 por kilo. La comparación toma en cuenta la cifra y la unidad, y el paso 3f comprueba que el diálogo sigue abierto y pide revisar el precio. La escritura sigue verificando que el jefe esté activo dentro de la transacción. [ProductoDialogo.java:483](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:483), [VistasTest.java:777](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:777), [ProductoService.java:124](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ProductoService.java:124).

Revisión estática del código y las pruebas fuente, con las capturas adjuntas como referencia. Maven quedó sin ejecutar.