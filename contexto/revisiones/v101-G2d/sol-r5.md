VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] «Agregar» aún puede añadir una fila que el cajero desmarcó. Con los resultados de la captura, elige «Yogur natural 1 kg», escribe y borra una letra y espera a que se restaure la selección. Luego desmarca esa fila con Ctrl+clic y pulsa «Agregar» sin editar el texto. Al restaurar la fila, `asegurarVigente` conserva `elegidoAntesDeEditar`. La pulsación vuelve a seleccionar el yogur natural y lo agrega en ese mismo paso. [BusquedaDialogo.java:64](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:64), [BusquedaDialogo.java:109](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:109), [BusquedaDialogo.java:124](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:124)  
   Por qué importa: El ticket recibe un producto que el cajero acababa de desmarcar. La prueba actual vuelve a editar después de desmarcar, lo que sí limpia el recuerdo. [VistasTest.java:465](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:465)  
   Sugerencia: Limpiar la selección recordada al resolver el regreso a la consulta vigente. Añadir un caso que restaure la segunda fila, la desmarque y pulse «Agregar» directamente. El ticket debe seguir vacío.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- El cambio corrige la secuencia exacta de la ronda 4. Si el cajero empieza otra edición después de desmarcar la fila, el estado vacío reemplaza al recuerdo anterior. La prueba comprueba que «Agregar» solo resalta el yogur griego y deja el ticket vacío. [BusquedaDialogo.java:65](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:65), [VistasTest.java:536](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:536)
- La búsqueda parametriza el patrón y el límite y excluye productos inactivos. Al agregar, el servicio verifica la sesión y el turno, relee el producto y valida su unidad y la regla de alcohol. [ProductoDAOSQLite.java:72](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:72), [VentaService.java:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:73)

Revisión estática de `177fb7d` con la captura adjunta. Consulté el código de las pruebas sin ejecutarlas.