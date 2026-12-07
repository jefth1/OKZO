VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `BusquedaDialogo.java:102` — «Agregar» puede seleccionar y confirmar otra fila en la misma pulsación. Con los dos resultados de la captura, si el cajero elige «Yogur natural 1 kg», edita la búsqueda, vuelve a `yogu` antes de que se renueve la lista y pulsa «Agregar» mientras la selección sigue vacía, el botón selecciona y agrega «Yogur griego 500 g». La edición borra la selección y `asegurarVigente()` elige la primera fila, pero devuelve `false`, por lo que la confirmación sigue de inmediato. [BusquedaDialogo.java:63](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:63), [BusquedaDialogo.java:102](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:102), [BusquedaDialogo.java:117](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:117)  
   Por qué importa: El ticket puede quedar con un producto de $39.00 cuando el cajero había elegido uno de $49.50.  
   Sugerencia: Si «Agregar» tiene que elegir una fila automáticamente, dejarla resaltada y esperar otra confirmación. Cubrir el caso con dos resultados y la segunda fila elegida. La prueba actual solo comprueba la recuperación con un resultado. [VistasTest.java:473](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:473)

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- El doble clic exige el botón principal y una celda con producto. Enter desde el campo consulta el texto vigente, y Esc cierra F2, detiene la búsqueda pendiente y devuelve el foco al escaneo. [BusquedaDialogo.java:44](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:44), [BusquedaDialogo.java:79](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:79), [Dialogo.java:110](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/comun/Dialogo.java:110), [BusquedaDialogo.java:145](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:145), [CajaController.java:679](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:679)
- La consulta parametriza el patrón y el límite, y excluye productos inactivos. Al agregar, el servicio verifica la sesión y el turno, relee el producto y valida su unidad y la regla de alcohol. [ProductoDAOSQLite.java:72](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:72), [VentaService.java:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:73)

Revisión estática del commit `7b19657` y de la captura adjunta. Consulté el código de las pruebas sin ejecutarlas.