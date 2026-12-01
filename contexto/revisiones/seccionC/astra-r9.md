VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `ProductoDialogo.java:293` — Cuando solo queda el precio por revisar, el aviso dice «Revisa precio $16.00: se escribieron en otra unidad y se guardarían por kilo». Se ve en `9c5-conflicto-nombre-y-unidad.png`.
   Por qué importa: El plural sugiere que hay varios valores pendientes, aunque el formulario marca un solo campo.
   Sugerencia: Para un solo importe, usar «Revisa el precio de $16.00. Lo escribiste por pieza y se guardará por kilo».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El hallazgo de la ronda 8 quedó corregido. Al volver a «Pieza», el aviso sigue pidiendo revisar el nombre y el precio. Al elegir «Kilo» otra vez, reaparece la advertencia sobre los $16.00. El controlador conserva el mensaje del conflicto y la prueba comprueba ambas transiciones (`ProductoDialogo.java:356`, `VistasTest.java:770`, `VistasTest.java:775`). En `9c5-conflicto-nombre-y-unidad.png` se leen el aviso completo y las acciones «Cancelar» y «Guardar».