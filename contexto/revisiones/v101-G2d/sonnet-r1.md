# G2d · Revisión de código · Sonnet · ronda 1

Alcance: commit `070af7d` (`git show`), sin el árbol de trabajo. Solo lectura.

## Lo que se comprobó

- **Escape de LIKE**: `escaparLike` duplica `\` y antepone `\` a `%` y `_`, en ese orden (primero la barra, así que no
  se re-escapa lo agregado). En el SQL, `ESCAPE '\\'` de Java es `ESCAPE '\'` (un solo carácter; SQLite no usa la
  barra como escape dentro de literales). El patrón se arma con el texto ya normalizado y se usa tanto para
  `nombre_busqueda` como para `lower(codigo_barras)`. Las pruebas cubren `100%`, `n_b` y `%` solo. Sin hallazgos.
- **Consulta SQL frente a filas sin `nombre_busqueda`**: las dos consultas son disjuntas (`IS NOT NULL` / `IS NULL`),
  así que no hay duplicados; ninguna fila activa queda fuera. El `LIMIT` de la primera es seguro porque el resultado
  se une con las filas NULL y se reordena y recorta de nuevo. Texto vacío: `%%` equivale a «todo», igual que
  `filtrarPorTexto`. El código se compara con `lower()` (ASCII), suficiente para códigos de barras.
- **Orden frente al anterior**: antes, `ordenar` por `Textos.normalizar(nombre)` y `id`; ahora la columna guarda
  exactamente `Textos.normalizar(nombre)` y se ordena `ORDER BY nombre_busqueda, id` (BINARY), y el resultado final
  vuelve a pasar por el mismo `ordenar`. La única diferencia teórica es BINARY (bytes UTF-8) frente a `compareTo`
  (UTF-16) para caracteres fuera del plano básico: irrelevante en nombres de abarrotes.
- **Quién escribe `nombre`**: solo `insertar` y `actualizar` del DAO (el resto de `UPDATE productos` toca `existencia`,
  `activo` y `costo`), y los dos fijan `nombre_busqueda`. La importación de Excel pasa por esos métodos. Sin riesgo de
  columna desfasada dentro de la app.
- **`rellenarNombresDeBusqueda` y `aplicarHasta`**: corre dentro de `bd.enTransaccion`, después de aplicar los
  scripts y de actualizar `version_esquema`. La condición `max(actual, objetivo) >= 10` evita ejecutarlo cuando la
  columna aún no existe (bases a V<10 con objetivo <10, que solo usan las pruebas) y lo ejecuta tanto al llegar a V10
  como en cada arranque posterior. El `UPDATE` por lote es seguro dentro de la transacción manual (verificado en la
  ronda G2b: el `begin;` de autocommit del driver falla y se ignora). Una actualización de 20,000 filas es una sola
  transacción corta; sin filas pendientes es una consulta vacía. `nombre` nulo da `""`, no NULL, así que no queda
  pendiente para siempre.
- **V10.sql**: el comentario con `;` está en una línea completa que `leerRecurso` descarta antes de separar por `;`.
  `ADD COLUMN ... NOT NULL DEFAULT 0 CHECK (...)` es válido en SQLite; el único `INSERT INTO regla_alcohol` del código
  usa lista de columnas, así que la columna nueva no lo rompe.
- **`InspectorBase`, `Traslado`, restauración**: `InspectorBase` solo compara la versión con `versionMasReciente()`
  (ahora 10: una base V10 de otra tienda se acepta, una V11 se rechaza) y revisa tablas, no columnas, así que una base
  V9 sigue pasando como «completa». `RestauracionService.preparar` copia el respaldo a un temporal y llama
  `Migraciones.aplicar`, que agrega V10 y rellena los nombres antes de instalar: un respaldo de la 1.0.0 llega con la
  búsqueda al día. `RespaldoService.antesDeActualizar` se dispara para bases V<10 como esperaba. `Traslado` no mira
  el esquema. Sin hallazgos.
- **Debounce y «Agregar»**: `PauseTransition.playFromStart()` reinicia con cada tecla; `asegurarVigente` detiene la
  espera, compara con `buscado`, vacía la lista y busca en el acto. Enter en el campo, flecha abajo y «Agregar»
  llaman a `asegurarVigente` antes de leer la lista; si la lista se renovó, «Agregar» toma el primero del texto actual
  (la selección anterior ya no existe) y, si no, el seleccionado. Enter dentro de la lista y doble clic usan la
  selección, que con el foco en la lista siempre viene de una búsqueda ya vigente (la flecha abajo la renovó). La
  prueba de vistas es determinista (todo en un mismo turno de JavaFX, sin depender del reloj).
- **Prueba de rendimiento**: ver hallazgo 3.

## Hallazgos

1. **[BAJA, recomendado] `buscado` se actualiza antes de saber si la búsqueda funcionó** (`BusquedaDialogo.asegurarVigente`).
   Si la lectura falla (base ocupada, error técnico), `intentar` muestra el error, la lista queda vacía y `buscado`
   ya es el texto actual; el siguiente Enter o «Agregar» ve «vigente», no vuelve a buscar y `elegir(null)` pisa el
   error real con «Elige un producto de la lista.». El cajero tendría que editar el texto para reintentar.
   Corrección: asignar `buscado = consulta` solo dentro del `intentar`, después del `setAll`.
2. **[BAJA] La espera sigue corriendo si el diálogo se cierra** (Esc, o cierre por otra vía): a los 150 ms
   `asegurarVigente` hace una consulta y llena una lista de un diálogo ya cerrado (puede incluso mostrar un error ahí).
   Inocuo, pero conviene `espera.stop()` en `alCerrarPropio()`.
3. **[BAJA] La prueba de rendimiento mide tiempo de reloj** (p95 < 100 ms con 20,000 productos y ~210 muestras, con
   calentamiento de solo 5 consultas y abriendo una conexión por búsqueda). En una máquina de CI compartida y lenta
   puede dar un falso rojo, aunque el p95 tolera ~10 muestras atípicas y lo normal son pocos milisegundos. Si molesta:
   subir el umbral (p. ej. 250 ms, que aún distingue del catálogo completo en Java), usar el p90, o asumir
   (`assumeTrue`) fuera de CI.
4. **[INFO]** La segunda consulta (`nombre_busqueda IS NULL`) escanea la tabla en cada búsqueda aunque casi nunca haya
   filas; con 20,000 productos es barato. Un índice parcial `ON productos(id) WHERE nombre_busqueda IS NULL` lo
   volvería trivial; opcional.

Ninguno bloquea.

Veredicto: APROBADO
