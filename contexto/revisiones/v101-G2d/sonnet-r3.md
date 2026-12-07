# G2d · Revisión de código · Sonnet · ronda 3 (verificación)

Alcance: `buscado = null` en `BusquedaDialogo.asegurarVigente` (commit `b2d1c6d`). Solo lectura.

## Verificación

- **El cambio**: al vaciar la lista se pone `buscado = null`, antes del `intentar`. La comparación
  `consulta.equals(buscado)` tolera `null` (siempre falsa), así que, tras un fallo, cualquier texto, incluido el último
  que sí funcionó, vuelve a buscar; con la búsqueda correcta, `buscado = consulta` se reasigna dentro del `intentar`.
  El caso que anoté (buenas «le» → falla «lex» → de vuelta a «le») ahora repuebla la lista.
- **Los guardas de Enter y «Agregar»** (`!texto.getText().equals(buscado)` → salir) funcionan igual con `null`: tras
  un fallo salen sin tapar el error; tras un éxito `buscado` es el texto actual y siguen.
- **Estados límite**: el estado inicial sigue siendo `""` con lista vacía (consistente: no hay nada que buscar); borrar
  todo el texto tras una búsqueda buena pasa por `null` y termina en `""` porque la búsqueda de menos de dos letras
  devuelve vacío con éxito; la espera detenida al cerrar no se ve afectada.
- No se agregó prueba nueva para este camino (requiere forzar un fallo de lectura); la lógica es de dos líneas y se
  comprobó por lectura.

## Hallazgos

Ninguno.

Veredicto: APROBADO
