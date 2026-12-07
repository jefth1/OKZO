VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `16a-reanudar-precios-y-quitar.png` y `CajaController.java:433` — El cambio de precio de la leche, de $29.50 a $31.00, aparece en el panel atenuado detrás del diálogo. Al confirmar «Quitar del ticket», el mensaje de retiro reemplaza el aviso de precio.
   Por qué importa: El cajero puede llegar al cobro sin haber visto con claridad que la leche conserva el precio de $29.50 ni cómo aplicar el nuevo.
   Sugerencia: Al cerrar el diálogo, mostrar juntos el resultado del retiro y los cambios de precio de los productos que siguen en el ticket.

2. [MEDIA] `16c-reanudar-sin-productos-volver.png` — Tras «Volver», el mensaje indica que la venta no se puede cobrar, pero «Cobrar F12» sigue siendo el botón más destacado. Las dos salidas indicadas, «Pausar F6» y «Cancelar F8», quedan como acciones secundarias.
   Por qué importa: La jerarquía visual dirige al cajero hacia una acción que el propio aviso identifica como bloqueada.
   Sugerencia: Mientras ningún renglón sea cobrable, mostrar «Cobrar» deshabilitado y destacar «Pausar F6», en consonancia con la acción primaria del diálogo.

3. [BAJA] `CajaController.java:419` — Cuando hay varios productos afectados, el mensaje pasa de «ya no están a la venta» a «el jefe lo desactivó o le cambió la unidad».
   Por qué importa: El singular hace ambiguo a qué producto se refiere la explicación.
   Sugerencia: Después de los nombres, usar «Para cobrar, quita estos productos del ticket. Los demás se quedan».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `16b-reanudar-sin-productos.png`, «Dejar en pausa» es la única acción primaria. Los tres botones se leen completos y el texto aclara que cancelar requiere autorización del jefe. El diálogo reutiliza las clases del tema y sus textos admiten varias líneas (`VentaSinProductosDialogo.java:23–29`). Las capturas permiten verificar la presentación en claro a 1280 × 800. El modo oscuro y el tamaño mínimo de 1000 × 640 quedaron sin comprobación visual directa.