VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `9b-jefe-productos` y `9-jefe-inicio-menu` — La leche entera figura con existencia de −1, sin marca de aviso, y tampoco aparece en «Stock por acabarse». Tanto la marca como la consulta de Inicio exigen un mínimo mayor que cero (`CeldasProducto.java:20`, `ProductoDAOSQLite.java:272`).  
   Por qué importa: El jefe puede pasar por alto una existencia negativa al revisar qué necesita resurtir. El proyecto indica expresamente que el stock negativo aparece en las alertas (`05-modulos.md:53`).  
   Sugerencia: Incluir las existencias negativas en Inicio y en el filtro «Solo stock bajo», aunque el producto carezca de mínimo. Usar la misma condición para mostrar el aviso en Productos e Inventario.

2. [MEDIA] `9e-jefe-inventario-historial` — Tras guardar la merma, el aviso y el historial identifican «Papas sal 45 g», pero su renglón queda fuera de la parte visible de la tabla. Al recargar, Inventario recupera la selección sin desplazar la lista hasta ella (`InventarioSeccion.java:143`).  
   Por qué importa: «Registrar entrada» y «Ajustar existencia» siguen disponibles para ese producto mientras la lista muestra otros. El jefe pierde la referencia visual para comprobar la nueva existencia o hacer el siguiente movimiento.  
   Sugerencia: Al recuperar la selección, llevar el renglón a la vista con `scrollTo`, como ya hace Productos (`ProductosSeccion.java:173`). En el caso de la captura deberían quedar visibles «Papas sal 45 g» y su existencia de 38.

3. [MEDIA] `9h-jefe-productos-1000x640` — Con letra de 20 y densidad táctil, «Nuevo producto» tiene unos 70 px de alto, el selector de categoría unos 42 y las casillas unos 28. Las reglas de densidad táctil amplían botones y campos de texto, pero omiten `ComboBox` y `CheckBox` (`base.css:370`).  
   Por qué importa: Elegir la densidad táctil apenas facilita tocar los filtros que el jefe usa para localizar productos.  
   Sugerencia: Ampliar en `em` la altura pulsable del selector y de cada casilla, incluido su rótulo. El contenedor de filtros ya admite pasar controles a una segunda fila (`ProductosSeccion.java:79`).

4. [BAJA] `9-jefe-inicio-menu` y `9h-jefe-productos-1000x640` — El borde de la opción seleccionada del menú lateral queda cortado por la derecha, tanto a tamaño normal como con letra grande.  
   Por qué importa: El resaltado de «Inicio» o «Productos» pierde dos esquinas y parece prolongarse detrás del contenido o de la barra de desplazamiento.  
   Sugerencia: Ajustar el ancho del menú al espacio visible, reservando dentro de él el margen derecho del botón y el espacio de la barra vertical (`base.css:584`).

5. [BAJA] `ProductosSeccion.java:159` y `CategoriasSeccion.java:26` — Si todos los registros están desactivados, la vista inicial indica que todavía no hay productos o categorías e invita a crear el primero.  
   Por qué importa: El mensaje orienta al alta cuando el jefe puede encontrar el registro existente mediante «Ver desactivados» o «Ver desactivadas».  
   Sugerencia: En la vista de activos, usar «No hay productos activos» o «No hay categorías activas» y mencionar el filtro que permite ver los registros desactivados.

## Choques con el resto del proyecto

Los hallazgos 1 y 3 afectan decisiones documentadas sobre las alertas de stock negativo y la personalización táctil (`05-modulos.md:53`, `03-ui.md`, apartado «Personalización por trabajador»).

## Lo que está bien

El ajuste de inventario muestra la existencia actual y anticipa «Quedará en 38» junto al campo de merma. La pantalla posterior confirma el cambio de 40 a 38 y registra −2 en el historial (`9d-jefe-pestanas-ajuste`, `9e-jefe-inventario-historial`). En Productos, la tabla ofrece desplazamiento horizontal a 1000 × 640 y mantiene visibles las acciones inferiores (`9h-jefe-productos-1000x640`). Las capturas de Verano claro e Invierno oscuro conservan la identidad estacional y distinguen el stock bajo con texto o cifras además del color (`9e-jefe-inventario-historial`, `9f-jefe-tarjetas`).