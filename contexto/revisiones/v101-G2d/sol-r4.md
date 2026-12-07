VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] «Agregar» puede recuperar y confirmar una fila que el cajero ya desmarcó. Con los dos yogures de la captura, elige «Yogur natural 1 kg», escribe y borra una letra y espera a que se restaure la selección. Luego desmarca esa fila con Ctrl+clic, repite la edición y pulsa «Agregar» antes de los 150 ms. La segunda edición empieza sin selección, pero conserva el recuerdo de la primera y agrega el yogur natural en esa misma pulsación. [BusquedaDialogo.java:65](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:65), [BusquedaDialogo.java:109](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:109), [BusquedaDialogo.java:124](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java:124)  
   Por qué importa: El ticket puede recibir un producto que el cajero había desmarcado.  
   Sugerencia: Guardar la selección al empezar a editar una consulta vigente, incluido el caso en que esté vacía. Si la edición empezó sin selección, resaltar la primera fila al volver a la consulta y esperar otra confirmación.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- El caso de la ronda 3 queda corregido. Si la edición empieza con la segunda fila seleccionada, «Agregar» recupera esa fila. La prueba comprueba que «Yogur natural 1 kg» entra primero al ticket y conserva el caso de Enter sobre una lista desfasada. [VistasTest.java:463](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:463), [VistasTest.java:517](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:517)
- El servicio verifica la sesión y el turno, relee el producto y valida su unidad y la regla de alcohol antes de agregarlo. [VentaService.java:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:73)

Revisión estática de `e9ab03b` con la captura adjunta. Consulté el código de las pruebas sin ejecutarlas.