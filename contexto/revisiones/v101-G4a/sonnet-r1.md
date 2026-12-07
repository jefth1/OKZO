# Sonnet · G4a · ronda 1 (código, commit 312587f)

Revisé de solo lectura todo el diff de `312587f`.

## La regla de resurtir
- `Producto.requiereResurtir()` es `!porAprobar && (existencia <= 0 || (stockMinimo > 0 && existencia <= stockMinimo))` y
  `REQUIERE_RESURTIR` es `por_aprobar = 0 AND (existencia <= 0 OR (stock_minimo > 0 AND existencia <= stock_minimo))`:
  son la misma regla. La usan `listar` (filtro «solo por resurtir») y `stockBajo`; no hay otra copia en el código
  (grep). `stockBajo` agrega `activo = 1`, que el modelo no mira, pero los productos desactivados nunca llegan a esas
  pantallas.
- Un producto por aprobar queda fuera por las dos vías. `sinCosto` conserva `porAprobar`, así que un cajero ve lo mismo.
- Orden: negativos, luego agotados, luego por proporción contra el mínimo. Dentro de los agotados con mínimo, la
  proporción vale 0 y se desempata por nombre; sin mínimo, la proporción es NULL y se desempata por nombre. Los
  negativos sin mínimo (NULL) van antes que los negativos con mínimo, dentro de su grupo. Es estable y razonable.
- Marcas: `marcaResurtir` da «Negativo», «Agotado» o «Bajo» y la usan `CeldasProducto` y `ExcelService`. En
  `InicioSeccion`, el texto «(agotado)» o «(negativo)» sale solo con mínimo 0, y con mínimo muestra «0 / mín N». Cambio de
  comportamiento a tener presente: un producto en 0 con mínimo, antes «Bajo», ahora es «Agotado» (también en la hoja
  Existencias del Excel).
- La prueba nueva cubre agotado sin mínimo, el orden entre agotado y bajo, las dos marcas y el filtro de `listar`.

## «Mostrar» en Productos
- `FiltroProductos` recibe `desactivados = (CON_DESACTIVADOS)` y `soloStockBajo = (POR_RESURTIR)`; «Por aprobar» filtra en
  memoria sobre la lista de activos. Se pierden combinaciones que antes se podían marcar (por resurtir o por aprobar
  junto con desactivados). No encuentro un uso real: un desactivado no se resurte, y un producto rechazado (desactivado
  y por aprobar) sigue visible en «Activos y desactivados», con su marca.
- Se creó el selector con `ACTIVOS` antes de instalar `setOnAction`, así que no recarga al construirse. Etiqueta
  asociada con `setLabelFor`.
- `mostrarPorAprobar()` usa `select(...)` y el `ComboBox` sí dispara su acción cuando cambia el valor (la casilla
  anterior no lo hacía): se llama `recargar()` una vez al preparar la sección y otra en `alMostrar`. Es inocuo, pero la
  primera carga corre con `nombresCategoria` aún vacío si la sección es nueva.

## ImportarDialogo e Inicio
- La ayuda se oculta al ver la vista previa (visible y managed) y no vuelve si luego falla otra lectura; con un fallo
  quedan la tabla vacía y el error. El nuevo orden (resumen, tabla y detalle de la fila elegida) mantiene el detalle junto
  a la tabla. El texto del error de filas es más corto y conserva lo necesario.
- `FlowPane` de Inicio: cada panel con `-fx-pref-width: 30em` y el máximo de 34em de `panel-stock`; lado a lado si caben,
  uno bajo el otro si no. Sigue el mismo patrón que la rejilla de indicadores.

## Hallazgos
1. [BAJA] `ProductosSeccion.recargar` (mensaje vacío): con «Por resurtir» y sin resultados dice «Ningún producto coincide.
   Prueba con otra búsqueda o quita los filtros.» y ya no hay casillas que quitar. Mejor: «Ningún producto por resurtir.
   Todo en orden.» cuando el modo es «Por resurtir» y no hay búsqueda ni categoría.
2. [BAJA] `InventarioSeccion` sigue con «Ningún producto está en su mínimo ni en negativo. Todo en orden.» para «Solo por
   resurtir»: el texto no menciona lo agotado y quedó desactualizado frente a la nueva regla.
3. [INFO] `ImportarDialogo`: el nombre del archivo ya no envuelve (`setWrapText(false)`) y comparte renglón con los
   botones. Con un nombre muy largo y letra grande podría desbordar el ancho del `FlowPane`; confirmar con una captura de
   ese caso (pasa lo mismo con la ruta completa si algún día se muestra).
4. [INFO] Nueva regla: un producto activo recién dado de alta sin existencia, o uno de temporada en 0, aparece en el stock de
   Inicio y en «Por resurtir» aunque no tenga mínimo. Es lo pedido, pero aumenta el ruido; desactivar el producto lo saca.
5. [INFO] `mostrarPorAprobar` dispara una carga extra (ver arriba). Para evitarlo, bastaría asignar el valor con una
   bandera `llenando`, como ya hace la categoría.

Sobre las preguntas: el selector «Mostrar» es claro (una elección única y nombrada) y las combinaciones perdidas no tienen un
uso real. Inicio se lee bien en ambos modos.

Veredicto: APROBADO
