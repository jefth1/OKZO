VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [BusquedaDialogo.java:71](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:71) — Durante los 150 ms de espera, los resultados anteriores siguen visibles y se pueden agregar con doble clic o con Enter si el foco pasó a la lista con Tab. Ambos manejadores aceptan la selección sin comprobar la consulta vigente.  
   Por qué importa: Después de cambiar «yogu» por «cafe», todavía se puede agregar un yogur al ticket. La prueba conserva esa lista durante la espera y solo comprueba Enter desde el campo de búsqueda. [VistasTest.java:452](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:452)  
   Sugerencia: Invalidar la selección al editar y bloquear la activación de filas hasta que correspondan al texto vigente. Cubrir doble clic y Tab seguido de Enter en la prueba.

2. [MEDIA] [BusquedaDialogo.java:83](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:83) — Si se pulsa «Agregar» durante la espera, el botón ejecuta la consulta nueva y agrega su primer resultado en el mismo paso, antes de que el cajero pueda verlo.  
   Por qué importa: El botón confirma la fila elegida cuando la lista está vigente. Si se pulsa unos instantes antes, puede agregar otro producto con un precio distinto sin que el cajero lo haya elegido.  
   Sugerencia: Si «Agregar» tiene que renovar la lista, mostrar los resultados y dejar que el cajero confirme la fila. Conservar el atajo de Enter desde el campo, que toma el primer resultado de la consulta vigente.

3. [BAJA] [BusquedaDialogo.java:105](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:105) — Si falla SQLite, F2 vacía la lista y conserva el mensaje de estado de la consulta anterior. `Dialogo.intentar` captura `ValidacionException`, mientras que SQLite propaga `DatosException` y el manejador global muestra una alerta genérica. [Dialogo.java:279](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/comun/Dialogo.java:279), [ConexionBD.java:58](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/ConexionBD.java:58), [MainApp.java:20](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/MainApp.java:20)  
   Por qué importa: Al cerrar la alerta, el cajero puede quedar frente a un mensaje de «Sin resultados» para otro texto, aunque la consulta actual haya fallado.  
   Sugerencia: Mostrar «No se pudo buscar. Pulsa Enter para reintentar» dentro de F2, conservar el texto y registrar el detalle técnico en consola.

## Choques con el resto del proyecto

G2.6 exige que los resultados anteriores dejen de valer al cambiar el texto. Enter desde el campo respeta esa regla, pero la activación directa desde la lista todavía permite usar esos resultados. [05-modulos.md:528](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:528)

## Lo que está bien

- SQLite recibe el patrón y el límite como parámetros, trata los comodines como literales y excluye los inactivos. V10 rellena los nombres pendientes dentro de la transacción de migración. [ProductoDAOSQLite.java:64](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:64), [Migraciones.java:88](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/Migraciones.java:88)
- Esc cierra F2, detiene la espera y devuelve el foco al escaneo. Al agregar, el servicio relee el producto y valida el turno, la unidad y la regla de alcohol. [Dialogo.java:110](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/comun/Dialogo.java:110), [BusquedaDialogo.java:116](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:116), [CajaController.java:669](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/CajaController.java:669), [VentaService.java:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:73)
- Revisión estática con la captura adjunta. Las pruebas se consultaron en los informes existentes.