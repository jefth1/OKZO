VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `12d-jefe-importar-1000x640.png` — Con letra grande, la vista previa anuncia «1 con error», pero la única fila visible es una entrada válida. El aviso pide corregir el Excel sin identificar la fila ni explicar qué dato falta. `ImportarDialogo.java:189` selecciona el primer error en la tabla, pero `ImportarDialogo.java:199` desplaza el cuerpo del diálogo hasta el resumen.  
   Por qué importa: El jefe tiene que desplazarse para descubrir qué corregir, aun cuando la aplicación ya identificó y seleccionó la fila. En `12-jefe-importar-vista-previa.png`, el detalle sí permite actuar de inmediato porque muestra la fila, el producto y la unidad que falta.  
   Sugerencia: Cuando haya errores, incluir en el aviso visible el número de la primera fila con error y su motivo. Conservar el detalle bajo la tabla para consultar las demás filas.

2. [BAJA] `InicioSeccion.java:272` — En Inicio, un producto agotado con mínimo configurado muestra «0 / mín …». La palabra «agotado» solo aparece si el producto carece de mínimo.  
   Por qué importa: El mismo producto lleva la marca «Agotado» en Productos e Inventario. En Inicio, el jefe tiene que deducir ese estado al comparar las cantidades.  
   Sugerencia: Mostrar la marca de `marcaResurtir()` junto a la existencia y conservar el mínimo cuando esté configurado.

## Choques con el resto del proyecto

`CeldasProducto.java:70` y `ExcelService.java:127` usan la misma marca de resurtido. Inicio construye su propia etiqueta, lo que produce la diferencia del segundo hallazgo.

## Lo que está bien

«Mostrar» se entiende junto a «Activos» y cabe con la categoría en un solo renglón a 1000 × 640. La búsqueda y la categoría siguen disponibles en las cuatro vistas. Se pierde el cruce de desactivados con «Por resurtir» o «Por aprobar», pero los desactivados siguen localizables y los pendientes de aprobación están excluidos del resurtido. `9h-jefe-productos-1000x640.png`, `ProductosSeccion.java:206` y `Producto.java:49`.

En Inicio, las tarjetas se leen bien lado a lado. Los títulos arrancan a la misma altura y la lista de stock conserva las cifras alineadas a la derecha. El `FlowPane` permite apilarlas en el mismo orden y el ancho de `30em` escala con la letra. Las tres capturas de Inicio muestran la disposición horizontal en tema claro. La disposición apilada y el contraste en oscuro quedan sin comprobación visual. `11-jefe-inicio.png`, `5b-jefe-inicio-otra-base.png`, `9-jefe-inicio-menu.png`, `InicioSeccion.java:171` y `base.css:706`.