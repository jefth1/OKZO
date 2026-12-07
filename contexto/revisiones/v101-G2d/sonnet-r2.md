# G2d · Revisión de código · Sonnet · ronda 2 (verificación)

Alcance: commit `4d87088` (correcciones de mis notas de r1, según `respuesta-r1.md`). Solo lectura.

## Verificación

- **`buscado` solo si la búsqueda funcionó**: ahora se asigna dentro del `intentar`, después del `setAll`. Enter y
  «Agregar» llaman `asegurarVigente()` y, si `texto.getText()` no es igual a `buscado`, salen sin llamar a `elegir`: el
  error de la búsqueda fallida queda a la vista y la siguiente pulsación vuelve a intentar (la consulta sigue siendo
  distinta de `buscado`). Con búsqueda correcta, `buscado` iguala al texto y el flujo sigue como antes; con el campo
  vacío y la lista vacía (`""` igual a `""`) llega a `elegir(null)` y muestra «Elige un producto de la lista.», como
  debe. Cierra mi hallazgo 1.
- **`espera.stop()` en `alCerrarPropio`**: `Dialogo.cerrar()` lo llama una vez, tanto al aceptar como con Esc, de modo
  que ya no corre una búsqueda con el diálogo cerrado. Cierra el hallazgo 2.
- **Índice parcial**: `CREATE INDEX productos_sin_nombre_busqueda ON productos (id) WHERE nombre_busqueda IS NULL`
  coincide textualmente con el término `nombre_busqueda IS NULL` de la consulta de respaldo, así que SQLite puede
  usarlo. Los scripts siguen sin `;` dentro de comentarios (y las líneas de comentario se descartan de todos modos).
  Aunque rellenar escribe esa columna, las filas salen del índice al quedar con valor: sin efecto. Cierra el hallazgo 4.
- **Prueba de rendimiento**: umbral de 100 ms, o 250 ms si la variable `CI` está definida (GitHub Actions la define).
  Cierra el hallazgo 3.

## Hallazgos

1. **[BAJA, sin acción requerida] Tras una búsqueda fallida, volver al texto anterior deja la lista vacía.**
   `asegurarVigente` vacía la lista antes de buscar, y si la búsqueda falla `buscado` conserva el texto de la última
   búsqueda buena. Si el cajero regresa a ese texto (borra el último carácter), `consulta.equals(buscado)` da `true`,
   no vuelve a buscar y la lista sigue vacía aunque `buscado` diga que es vigente; Enter ve «vigente» con lista vacía
   y responde «Elige un producto». Requiere un fallo real de lectura antes, y editar el texto de nuevo lo arregla. Si
   se quiere cerrar: al vaciar la lista, poner `buscado = null` (comparación con `equals` ya tolera `null`; el estado
   inicial puede quedar en `""` porque la lista inicial vacía sí corresponde a «»).

Ninguno bloquea.

Veredicto: APROBADO
