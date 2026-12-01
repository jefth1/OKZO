VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:102` — Si el jefe cambia de «Kilo» a «Pieza» justo después del aviso de conflicto y antes de pulsar «Guardar» por primera vez, el rótulo cambia a «Precio de venta por pieza», pero el aviso sigue pidiendo revisar el precio «por kilo». El diálogo genera ese aviso con `revisionMostrada` en `false` (`ProductoDialogo.java:282`), y el cambio de unidad solo lo limpia cuando esa marca está en `true`.
   Por qué importa: Al corregir el precio, el jefe ve dos indicaciones incompatibles sobre la unidad de los $17.00.
   Sugerencia: Actualizar el aviso al cambiar de unidad siempre que queden campos por revisar. Conservar el resaltado de esos campos y comprobar también el cambio a «Pieza» antes del primer «Guardar».

## Choques con el resto del proyecto

El aviso conserva la unidad anterior mientras el campo ya muestra la nueva, en conflicto con la regla de revisar los valores en la unidad que se guardará (`contexto/05-modulos.md:132`).

## Lo que está bien

`9c4-producto-conflicto-jefe-unidad.png` muestra corregido el cambio de unidad **después** de la primera confirmación. El selector, el rótulo y el aviso de $17.00 coinciden en «Pieza». En `9c2-producto-conflicto.png` y `9c3-producto-conflicto-unidad.png` ya se ven completos los renglones seleccionados, incluidos los precios de $19.00 y $16.00/kg.