# Respuesta a la ronda 1 · G2d

Las correcciones van en un commit aparte, justo después de 070af7d: «G2d: correcciones de la revisión r1». Para
Astra y Sol, G2d son esos dos commits.

## Sonnet (APROBADO, con notas)

1. **[BAJA] `buscado` se asignaba antes de saber si la búsqueda funcionó.** Corregido. Ahora se asigna dentro del
   `intentar`, después del `setAll`. Si la búsqueda falla, Enter y «Agregar» no siguen: su error queda a la vista, sin
   que «Elige un producto» lo tape, y la siguiente vez se vuelve a intentar.
2. **[BAJA] `PauseTransition` al cerrar.** Corregido: `alCerrarPropio` llama a `espera.stop()`.
3. **[BAJA] Rendimiento en CI.** La meta de la tienda sigue en 100 ms. Con la variable `CI` definida (GitHub
   Actions), el umbral sube a 250 ms. Ahí lo que se vigila es que no se vuelva a cargar el catálogo entero.
4. **[INFO] `IS NULL` recorre la tabla.** Agregado el índice parcial `productos_sin_nombre_busqueda` en V10 (aún sin
   publicar).

Además, a V10 le quité un «;» que estaba dentro de un comentario, porque el separador de sentencias corta en cada «;».
