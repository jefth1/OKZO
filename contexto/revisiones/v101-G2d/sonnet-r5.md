# G2d · Revisión de código · Sonnet · ronda 5 (verificación)

Alcance: `respuesta-r3.md`, commit `7b19657` (`BusquedaDialogo` y `VistasTest`). Solo lectura.

## Verificación

- **`selectFirst` al volver a la misma consulta**: en la rama `consulta.equals(buscado)` de `asegurarVigente`, si la
  lista tiene filas y no hay ninguna elegida, se elige la primera. Se ejecuta tanto al cumplirse la pausa como al
  pulsar «Agregar» (que pasa por `elegirDeLaLista` → `asegurarVigente`), y luego agrega esa fila. Con la lista vacía
  o con una elegida no hace nada. Cierra mi hallazgo 1 de r4 y los de Astra y Sol.
- **Doble clic por celda**: el manejador vive en la `ListCell` y exige botón principal, dos clics y
  `!isEmpty() && getItem() != null`; elige esa fila y llama a `elegirDeLaLista`, que renueva sin agregar si la lista no
  es del texto actual. El espacio vacío bajo la lista ya no cuenta. La lambda usa `resultados` y `elegirDeLaLista`
  del diálogo, que ya existen cuando la fábrica de celdas crea las celdas; no se consumen eventos, así que la
  selección con un clic sigue funcionando. Se quitó el manejador general de la lista (queda una línea en blanco).
- **Prueba**: escribe y borra una letra antes de la pausa y comprueba que «Agregar» toma el café (la selección se
  recuperó); en una segunda búsqueda, `DOWN` sobre «cafe», luego texto «yogur griego» y Enter en el campo antes de la
  pausa agrega del texto actual, con el ticket final `[Café de olla 250 g, Yogur griego 500 g]`. Conserva el caso de
  Enter en la lista vieja que no agrega.

## Hallazgos

Ninguno.

Veredicto: APROBADO
