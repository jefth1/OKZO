VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:99` — Desde el estado de `9c4-producto-conflicto-jefe-unidad.png`, si el jefe vuelve a elegir «Pieza», el campo pasa a decir «Precio de venta por pieza», pero el aviso sigue pidiendo confirmar $17.00 por kilo. El cambio de unidad actualiza los rótulos y deja vigente la confirmación anterior (`ProductoDialogo.java:195`, `ProductoDialogo.java:235`).  
   Por qué importa: El siguiente «Guardar» puede aceptar el precio por pieza cuando el mensaje que el jefe está confirmando dice «por kilo».  
   Sugerencia: Al cambiar de unidad con valores pendientes de revisión, invalidar la confirmación anterior y actualizar el aviso. Antes de guardar, el rótulo y la confirmación deben mostrar la misma unidad.

2. [BAJA] `9c3-producto-conflicto-unidad.png` — Después de guardar «Semilla de girasol tostada», del renglón seleccionado solo se ve una franja azul al pie de la tabla. El aviso superior confirma el nombre, pero el precio y la categoría quedan fuera de vista.  
   Por qué importa: El jefe tiene que desplazarse para comprobar los valores que acaba de revisar.  
   Sugerencia: Ajustar el desplazamiento una vez que el aviso ocupe su altura definitiva y comprobar ambos extremos del área visible. El criterio es que el renglón completo quede a la vista tanto en `9c2` como en `9c3` (`ProductosSeccion.java:185`, `ProductosSeccion.java:228`).

## Choques con el resto del proyecto

La confirmación desactualizada contradice la regla de la sección C de revisar los valores en la unidad que se va a guardar (`contexto/05-modulos.md:132`).

## Lo que está bien

En `9c2-producto-conflicto.png` quedó corregido el recorte superior de la ronda 4. Se leen completos «Papas con sal 45 g», la etiqueta «Alcohol» y el precio del renglón elegido. En `9c4-producto-conflicto-jefe-unidad.png`, el aviso identifica el campo, el importe y la unidad con texto, además del borde rojo. «Cancelar» y «Guardar» permanecen visibles.