VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] El doble clic se maneja en toda la lista y solo comprueba el número de clics. Como la actualización selecciona automáticamente el primer resultado, un doble clic en una fila vacía agrega el producto seleccionado. La captura `16d-busqueda-f2.png` muestra el área vacía debajo de los dos yogures. [BusquedaDialogo.java:80](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:80), [BusquedaDialogo.java:119](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:119)  
   Por qué importa: El cajero puede agregar «Yogur griego 500 g» al ticket con un doble clic fuera de cualquier producto.  
   Sugerencia: Aceptar el doble clic primario solo sobre una fila con producto y comprobar que esa fila pertenece a la consulta vigente.

2. [BAJA] Si el cajero escribe un carácter y lo borra antes de los 150 ms, la lista conserva los resultados de la consulta original pero pierde la selección. Cada edición limpia la selección y, al volver al texto original, la comprobación de vigencia sale antes de restaurarla. [BusquedaDialogo.java:52](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:52), [BusquedaDialogo.java:107](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:107)  
   Por qué importa: «Agregar» pide elegir un producto aunque la consulta y los resultados sean los mismos que antes de la edición.  
   Sugerencia: Restablecer la primera selección visible al volver a la consulta vigente si hay resultados y ninguna fila está seleccionada.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- Enter en la lista y «Agregar» actualizan una lista desfasada y dejan el primer resultado seleccionado para otra confirmación. Enter desde el campo conserva el atajo de agregar el primer resultado de la consulta vigente. Ante un fallo técnico, F2 conserva el texto y explica cómo reintentar. [BusquedaDialogo.java:68](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:68), [BusquedaDialogo.java:95](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:95), [BusquedaDialogo.java:113](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:113)
- La búsqueda sigue parametrizada y excluye productos inactivos. Al agregar, el servicio verifica la sesión, el turno, el producto vigente, la unidad y la regla de alcohol. [ProductoDAOSQLite.java:64](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/ProductoDAOSQLite.java:64), [VentaService.java:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:73)

Revisión estática del commit `3acd303` y de la captura adjunta. Consulté el código de las pruebas sin ejecutarlas.