VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:354` — El aviso pierde la indicación de revisar el precio cuando coinciden dos cambios sobre ese campo. En `9c5-conflicto-nombre-y-unidad.png`, el formulario conserva los $16.00 que escribió el jefe y la otra ventana guardó $90.00 por kilo. Al volver a «Pieza», desaparecen el borde y la advertencia de unidad. El mensaje aún menciona el cambio a $90.00, pero solo pide revisar el nombre. La prueba recoge ese estado en `VistasTest.java:770`.
   Por qué importa: Volver a «Pieza» aclara en qué unidad se escribieron los $16.00. Todavía queda por decidir si ese precio debe sustituir los $90.00 del catálogo, y el aviso dirige la atención únicamente al nombre.
   Sugerencia: Conservar «Revisa el nombre y el precio» en la parte del aviso que describe los campos editados en ambas ventanas. Al alternar «Pieza» y «Kilo», actualizar solo el borde y la frase que pide confirmar el importe en otra unidad.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `9b2-alta-unidad.png`, corregir la existencia inicial a 8 deja únicamente el precio de $12.00 marcado y mencionado en la confirmación. La cifra del aviso coincide con la del campo y «Guardar» sigue visible. En `VistasTest.java:770` también se verifica que la indicación de revisar el nombre permanece al alternar la unidad, como se pidió en la ronda anterior.