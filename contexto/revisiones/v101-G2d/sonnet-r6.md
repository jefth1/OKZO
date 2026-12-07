# Sonnet · G2d · ronda 6 (verificación del commit e9ab03b)

Alcance: `BusquedaDialogo.java` (`elegidoAntesDeEditar`, `asegurarVigente`) y la prueba de `VistasTest`.

## Recorrido de los estados
- Elige B, edita (se recuerda B, la selección se limpia) y vuelve al mismo texto antes de la pausa: `asegurarVigente`
  ve `consulta == buscado`, selección vacía y B aún en la lista; hace `select(B)` y devuelve false. «Agregar» agrega
  B, lo que el cajero eligió y ve resaltado.
- Sin fila elegida (o la recordada ya no está en la lista): `selectFirst()` y devuelve true; «Agregar» no agrega en
  esa pulsación y pide otra confirmación con la fila a la vista.
- Texto distinto: se busca, `elegidoAntesDeEditar = null` (era de otra lista) y devuelve true.
- Falla la búsqueda: la lista se vacía y `buscado = null`; lo recordado queda, pero con `buscado` nulo no se entra a la
  rama de «lista vigente», y tras una búsqueda exitosa se olvida. Además `contains` lo protege. No hay camino que
  devuelva una fila sobre otra lista.
- Ediciones sucesivas: si hay selección se recuerda la más reciente; si no, se conserva la anterior. Correcto.
- Doble clic y Enter en la lista pasan por `elegirDeLaLista`; el doble clic selecciona la fila pulsada antes, sin
  cambiar nada.
- La prueba ejecuta el caso (segunda fila, «yogurt» y vuelta a «yogur», «Agregar» agrega el yogur natural) y el de
  Enter en el texto con la lista renovada.

## Hallazgos
1. [INFO] `BusquedaDialogo.java` (`texto.setOnAction`): Enter en el campo de texto agrega siempre la primera fila,
   aunque el cajero hubiera elegido otra antes de editar y volver al mismo texto. Es el comportamiento documentado de
   Enter en el texto (toma el primero) y esa fila queda resaltada, así que no agrega nada oculto.

Sin hallazgos bloqueantes; el hallazgo de Sol de esta ronda queda corregido.

Veredicto: APROBADO
