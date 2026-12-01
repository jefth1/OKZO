VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:382` — Al resolver un conflicto, el formulario compara el importe por cifra y omite la unidad en la que el jefe lo confirmó. Si un producto sin movimientos cuesta $15 por pieza, el jefe puede elegir Kilo y confirmar $15 por kilo. Si otra ventana acaba de guardarlo a $90 por kilo, el formulario sustituye los $15 confirmados por $90 y omite el precio de la lista de campos que requieren revisión. [ProductoDialogo.java:297](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:297), [ProductoDialogo.java:382](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:382), [ProductoDialogo.java:448](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ProductoDialogo.java:448).  
   Por qué importa: El primer intento deja intacto el catálogo, pero el jefe pierde del formulario el precio que eligió. El siguiente Guardar puede cerrar la edición con $90 por kilo, porque el importe que vino de la otra ventana ya está en la unidad seleccionada.  
   Sugerencia: Comparar cifra y unidad al decidir si cada ventana cambió el precio, el costo o el mínimo. Agregar un caso a `VistasTest` en el que ambas ventanas pasen a Kilo y el jefe conserve la cifra original. El aviso debe pedir revisar el precio y mantener el valor confirmado en el formulario.

## Choques con el resto del proyecto

La edición concurrente debe conservar los valores capturados por el jefe y señalar los campos que cambiaron en ambas ventanas. La unidad forma parte del significado de esos valores. [05-modulos.md:132](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:132), [05-modulos.md:137](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:137).

## Lo que está bien

El paso 3c comprueba que, tras un segundo conflicto, cambiar a Pieza vuelve a pedir confirmación y deja intacto el catálogo. El paso 2b comprueba que cambiar a Kilo también exige confirmar la existencia inicial antes del alta, como muestra la captura `9b2`. El mensaje de historial fallido indica volver a abrir Inventario, acción que repite la consulta. [VistasTest.java:690](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:690), [VistasTest.java:565](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:565), [InventarioSeccion.java:127](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/InventarioSeccion.java:127), [InventarioSeccion.java:197](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/InventarioSeccion.java:197).

Verificación estática de la ronda 7. Maven quedó sin ejecutar.