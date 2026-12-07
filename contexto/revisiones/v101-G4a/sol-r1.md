VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [ImportarDialogo.java:199](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/dialogos/ImportarDialogo.java:199) — A 1000 × 640 con letra de 20 y densidad táctil, la vista previa deja fuera el primer error y su explicación. El diálogo selecciona la fila dentro de la tabla, pero desplaza el cuerpo hasta el inicio del bloque, con el detalle debajo de la tabla. En `12d-jefe-importar-1000x640` solo se alcanza a ver una entrada válida y el aviso general.
   Por qué importa: Para corregir el Excel, el jefe tiene que averiguar qué fila falló y qué dato debe cambiar.
   Sugerencia: Mostrar el número de fila y el motivo del primer error junto al aviso fijo. En la prueba a 1000 × 640, comprobar que ambos quedan visibles al cargar la vista previa.

2. [BAJA] [InicioSeccion.java:271](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/InicioSeccion.java:271) — Inicio omite «Agotado» y «Negativo» cuando el producto tiene un mínimo configurado. Con cero piezas y mínimo de cinco, muestra «0 / mín 5», mientras Productos y Excel muestran «Agotado».
   Por qué importa: El jefe tiene que interpretar las cifras para distinguir un agotado de un producto que aún tiene unidades.
   Sugerencia: Usar `marcaResurtir()` en Inicio y mostrar el mínimo como dato adicional.

3. [BAJA] [ExcelService.java:127](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ExcelService.java:127) — La hoja «Existencias» asigna el estado «Bien» a las propuestas activas pendientes de aprobación.
   Por qué importa: Al revisar el Excel, el jefe pierde la señal de que todavía tiene que aprobar ese producto para que Caja pueda venderlo.
   Sugerencia: Exportar «Por aprobar» en la columna «Estado» para esas propuestas.

## Choques con el resto del proyecto

- La vista previa vuelve a perder la visibilidad inicial del primer error a 1000 × 640, un comportamiento que ya se había corregido en E2. [respuesta-r1.md:6](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/revisiones/seccionE2/respuesta-r1.md:6)

## Lo que está bien

- «Mostrar» es claro como selector de un solo modo. La búsqueda y la categoría siguen combinándose con cada opción. Las casillas permitían cruzar desactivados con resurtido o aprobación, pero las propuestas rechazadas siguen localizables en «Activos y desactivados» y conservan sus marcas. [ProductosSeccion.java:207](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/ProductosSeccion.java:207) · [CeldasProducto.java:38](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/CeldasProducto.java:38)
- Inicio se lee bien con las tarjetas lado a lado. El `FlowPane` conserva el orden semana → stock y pasa el stock debajo al faltar ancho. Las tres capturas de Inicio son de 1280 × 800, así que el apilado se verificó en el código. [InicioSeccion.java:168](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/administrador/secciones/InicioSeccion.java:168)
- El filtro de resurtido incluye los agotados sin mínimo, excluye las propuestas pendientes y ordena los negativos antes de los agotados y los bajos. La prueba nueva cubre el agotado sin mínimo y su prioridad frente al stock bajo. La importación sigue exigiendo al jefe en el servicio y revierte el lote completo ante un error. [ProductoDAOSQLite.java:29](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:29) · [ProductoDAOSQLite.java:339](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:339) · [JefeCatalogoTest.java:446](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/service/JefeCatalogoTest.java:446) · [ImportacionService.java:185](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ImportacionService.java:185)

Revisión de `312587f` por lectura de código y capturas. Pruebas revisadas en el código, sin ejecutarlas.