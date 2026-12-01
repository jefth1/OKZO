VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `ProductoDialogo.java:292` — Al quedar únicamente el precio por confirmar, el aviso todavía dice «Confirma que estos valores son por kilo» y «corrígelos». En `9b2-alta-unidad.png` solo aparece «precio $12.00» y solo ese campo tiene borde rojo.
   Por qué importa: El plural invita a revisar también la existencia inicial, aunque el aviso ya dejó de marcarla.
   Sugerencia: Para ese caso, mostrar «Confirma el precio de $12.00 por kilo. Si es correcto, presiona Guardar otra vez».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `9c5-conflicto-nombre-y-unidad.png`, el aviso ya usa el singular para el precio de $16.00, identifica el nombre y el precio como campos en conflicto y deja «Después guarda otra vez» al final. El mensaje se lee completo y los botones «Cancelar» y «Guardar» siguen visibles.