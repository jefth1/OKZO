VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ImportarDialogo.java:202` — Si la importación termina con una falla técnica, el resumen sigue diciendo «Importando…». El manejador vuelve a habilitar «Importar» y muestra el error, pero conserva el texto de progreso (`ImportarDialogo.java:110`, `ImportarDialogo.java:207`, `ImportarDialogo.java:212`).

   Por qué importa: El jefe ve que la operación sigue en curso al mismo tiempo que el aviso le pide reintentar. Además, pierde el conteo del lote que va a confirmar otra vez.

   Sugerencia: Al terminar con una falla técnica, restaurar el resumen de la vista previa y conservar debajo el aviso de reintento.

2. [BAJA] `12d-jefe-importar-1000x640.png` — Con letra de 20 px y densidad táctil ya se leen «Fila 4» y la unidad que falta. Sin embargo, el desplazamiento deja arriba los bordes inferiores de dos botones sin sus etiquetas y abajo solo los encabezados de la tabla.

   Por qué importa: Para identificar por nombre el producto de la fila 4, el jefe todavía tiene que desplazarse.

   Sugerencia: Incluir el nombre del producto en el detalle seleccionado cuando esté disponible, por ejemplo «Fila 4 · Atún en agua 140 g». Así, el nombre y la corrección se leen juntos incluso cuando la fila queda fuera de vista (`ImportarDialogo.java:67`).

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El aviso de descarga de la plantilla ya tiene su propia etiqueta, las cuatro acciones de Inventario pueden repartirse en varias filas y la altura preferida de la tabla escala con la letra (`ImportarDialogo.java:130`, `InventarioSeccion.java:116`, `base.css:754`).

La vista previa indica qué corregir en Excel y mantiene «Importar» deshabilitado. Al terminar, Inventario distingue el producto nuevo de la entrada, y Productos confirma tanto la cantidad exportada como el destino (`12-jefe-importar-vista-previa.png`, `12b-jefe-importar-listo.png`, `12c-jefe-exportar-productos.png`).