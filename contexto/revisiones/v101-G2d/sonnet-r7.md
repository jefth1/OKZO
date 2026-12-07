# Sonnet · G2d · ronda 7 (verificación del commit 177fb7d)

Alcance: el listener de texto de `BusquedaDialogo` y la prueba nueva de `VistasTest`.

## Verificado
- El listener recuerda `elegidoAntesDeEditar = selectedItem` (puede ser null) solo si `Objects.equals(antes, buscado)`,
  es decir, en la primera edición desde la consulta vigente. Las ediciones siguientes ("yogurt" -> "yo" ...) tienen
  `antes != buscado` y no lo tocan.
- Secuencia de Sol: elige B, edita y vuelve (B se devuelve); desmarca B con la lista vigente; edita de nuevo:
  `antes == buscado`, se recuerda null (se sobrescribe B); al volver, `asegurarVigente` no tiene qué devolver, hace
  `selectFirst()` y retorna true, así que «Agregar» solo resalta. Lo desmarcado no se recupera.
- Cada nueva edición desde la consulta vigente vuelve a capturar la selección de ese momento, también tras una
  renovación (`buscado` cambia y lo recordado se pone en null).
- Tras un fallo de búsqueda `buscado = null`: nunca coincide con `antes` (cadena no nula), no se entra a la rama de
  «lista vigente» y lo recordado no puede devolverse; la siguiente búsqueda exitosa lo pone en null.
- Estado inicial (`buscado = ""`, texto vacío, lista vacía): se recuerda null, sin efecto.
- La prueba reproduce la secuencia y comprueba que el ticket queda en 0 y la fila resaltada es el yogur griego; el
  resto del flujo (partes 0 a 3) no cambió.

## Hallazgos
Ninguno.

Veredicto: APROBADO
