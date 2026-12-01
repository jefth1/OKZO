VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:72`, `ProductoDialogo.java:249` y `ProductoDialogo.java:291` — Si otra ventana crea una categoría y se la asigna al producto mientras el jefe edita el nombre, el aviso dice que el formulario ya muestra los cambios. Sin embargo, el selector conserva la categoría anterior. Sus opciones se cargaron al abrir el diálogo y la actualización solo puede seleccionar una categoría que ya figure en esa lista.  
   Por qué importa: El jefe puede seguir la indicación de guardar otra vez y reponer la categoría anterior sin haber tocado ese campo. El segundo guardado toma la categoría del selector (`ProductoDialogo.java:205`).  
   Sugerencia: Actualizar las opciones de categoría antes de seleccionar la vigente. Verificar que, en este caso, el formulario muestre juntos el nombre capturado por el jefe y la categoría recién asignada antes de pedir el segundo guardado.

2. [BAJA] `9c2-producto-conflicto.png` — Tras guardar, el encabezado de la tabla tapa la parte superior del renglón seleccionado. El nombre «Papas con sal 45 g» y la marca «Alcohol» quedan parcialmente ocultos.  
   Por qué importa: El aviso confirma el nombre, pero el jefe tiene que desplazar la tabla para comprobar la clasificación que acaba de conservar.  
   Sugerencia: Al recuperar la selección, ajustar el desplazamiento para que el renglón completo quede debajo del encabezado (`ProductosSeccion.java:183`, `ProductosSeccion.java:225`).

## Choques con el resto del proyecto

En el primer hallazgo, el selector contradice el mensaje «El formulario ya muestra esos cambios». La decisión de la sección C exige que los campos que el jefe dejó intactos reflejen el valor vigente antes de volver a guardar (`ProductoDialogo.java:220`, `contexto/revisiones/seccionC/respuesta-r2.md`).

## Lo que está bien

Quedaron corregidos los dos hallazgos de UI de la ronda 2. En «Entrada de mercancía», cambiar de pieza a kilo o viceversa actualiza el rótulo del costo, vacía cantidad y costo y pide capturarlos de nuevo. La ayuda aclara que dejar el costo vacío o escribir cero conserva el anterior (`EntradaDialogo.java:62`, `EntradaDialogo.java:79`, `EntradaDialogo.java:102`, `EntradaDialogo.java:142`).

En Inventario, la confirmación de la merma, el renglón seleccionado con existencia 38 y el movimiento de −2 se leen juntos. A 1000 × 640 con letra 20 y densidad táctil, los filtros de Productos se distribuyen en dos filas y el borde de la opción seleccionada del menú se ve completo (`9e-jefe-inventario-historial.png`, `9h-jefe-productos-1000x640.png`).