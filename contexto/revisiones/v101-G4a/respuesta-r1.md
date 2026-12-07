# Respuesta a Sonnet r1 · G4a (aplicadas en el commit de G4b)

- **[BAJA] El texto vacío decía «quita los filtros»:** corregido. Ahora dice «Prueba con otra búsqueda, otra categoría
  o «Mostrar: Activos»».
- **[BAJA] Inventario no mencionaba lo agotado:** corregido. Dice «Ningún producto está agotado, en su mínimo ni en
  negativo», y lo mismo el Javadoc de `stockBajo`.
- **[INFO] Un nombre de archivo largo:** corregido. Si pasa de 40 letras se acorta en medio y el nombre completo sale
  al pasar el ratón.
- **[INFO] Lo agotado sin mínimo suma ruido en Inicio:** se deja así, porque es lo que pidió el dueño (G4 del plan).
  Un producto que ya no se vende se desactiva.
- **[INFO] Carga doble con `mostrarPorAprobar`:** corregido con la bandera `llenando`, que ahora respetan también la
  búsqueda y «Mostrar».

## Respuesta a Astra y Sol (r1)
- **[MEDIA] El primer error de Importar quedaba fuera de la vista a 1000×640:** corregido. El aviso fijo dice la fila,
  el producto y qué corregir: «Fila 4 · Atún en agua 140 g: Producto nuevo: escribe la unidad (Pieza o Kg)…», y cuántas
  filas más tienen error (captura 12d).
- **[BAJA] Inicio no decía «Agotado» si había mínimo:** corregido. Usa la misma marca que Productos, Inventario y Excel
  (`marcaResurtir()`), con el mínimo cuando hay: «Agotado · 0 / mín 5».
- **[Sol BAJA] El Excel decía «Bien» de un producto por aprobar:** corregido. Ahora dice «Por aprobar».
