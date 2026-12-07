# Respuesta a la ronda 3 de Sol · G2d (verificación)

Astra (r3) y Sonnet (r5) ya aprobaron. La corrección está en el último commit de la rama («G2c/G2d/G2e: correcciones
de la revisión r4»), en `BusquedaDialogo.java`.

## Sol 1 · [MEDIA] «Agregar» podía elegir otra fila y agregarla en la misma pulsación

Corregido.
- Al editar el texto, antes de quitar la selección, se recuerda la fila que el cajero había elegido
  (`elegidoAntesDeEditar`).
- Si vuelve al mismo texto antes de la pausa, se le devuelve **esa fila**, no la primera, y «Agregar» agrega lo que
  él eligió.
- Si no había fila elegida, la primera solo se resalta: `asegurarVigente` devuelve `true` y «Agregar» espera otra
  confirmación, igual que cuando la lista se renueva.
- Al renovarse la lista, lo recordado se olvida porque era de otra lista.

La prueba `VistasTest.laBusquedaF2…` cubre tu caso, con dos resultados y la segunda fila elegida: elige «Yogur natural
1 kg», escribe «yogurt», vuelve a «yogur» antes de la pausa y pulsa «Agregar». El ticket recibe el yogur natural, no
el griego.
