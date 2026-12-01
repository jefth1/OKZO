VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:123` — Al corregir un campo marcado, el diálogo actualiza su borde, pero conserva el aviso con el valor anterior. Por ejemplo, en el estado de `9b2-alta-unidad.png`, cambiar la existencia inicial de 12 a 8 quita el borde rojo de ese campo, mientras el mensaje sigue pidiendo confirmar «existencia inicial 12».  
   Por qué importa: Antes de guardar, el jefe ve dos cantidades distintas y debe decidir cuál está confirmando.  
   Sugerencia: Al editar un campo, actualizar también el texto con los valores que aún requieren revisión. En este ejemplo debe quedar solo «precio $12.00». Al corregir el último campo pendiente, retirar el aviso de unidad.

2. [MEDIA] `ProductoDialogo.java:335` y `ProductoDialogo.java:265` — Si dos ventanas cambian el nombre del producto y además queda un precio por revisar, el diálogo reúne ambas advertencias en un solo mensaje. Al alternar «Pieza» y «Kilo», sustituye ese mensaje por el del precio o lo borra por completo. La indicación de revisar el nombre desaparece aunque el jefe solo haya tocado la unidad.  
   Por qué importa: El jefe pierde la referencia de qué otro dato cambió antes de volver a guardar.  
   Sugerencia: Conservar en el aviso los conflictos ajenos a la unidad. Al alternar «Pieza» y «Kilo», actualizar únicamente la parte que describe los valores numéricos pendientes.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El pendiente de la ronda 6 quedó corregido. Cambiar la unidad actualiza de inmediato los rótulos, los bordes y la indicación de «por pieza» o «por kilo», incluso antes del primer «Guardar» (`ProductoDialogo.java:103`, `ProductoDialogo.java:265`). En `9c4-producto-conflicto-jefe-unidad.png`, «Pieza» y «Precio de venta por pieza» coinciden, y los $17.00 aparecen sin una advertencia residual por kilo.

En el alta, `9b2-alta-unidad.png` distingue los dos campos pendientes con borde y texto. El aviso identifica el precio y la existencia inicial, y tanto la instrucción completa como el botón «Guardar» permanecen visibles.