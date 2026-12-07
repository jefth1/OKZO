VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:507` y `CajaController.java:443` — Si el cajero elige «Corregir Esc», vuelve a pulsar F12 y entonces confirma «Quitar del ticket», se pierde el aviso de cambio de precio. Al reabrir el diálogo desde «Cobrar», el controlador pasa una lista de precios vacía. Al confirmar, el aviso lateral queda solo con el nombre del producto retirado.
   Por qué importa: En el ejemplo de la leche, el ticket conserva los $29.50, pero desaparece la explicación de que el precio vigente es $31.00 y de cómo aplicarlo.
   Sugerencia: Para una venta reanudada, pasar al diálogo los cambios de precio de la revisión que ya hace F12. Comprobar la secuencia «Corregir Esc → F12 → Quitar del ticket» y verificar que el aviso final mencione el refresco retirado y ambos precios de la leche.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

`16a2-reanudar-quitado.png` confirma que, al aceptar el primer diálogo, se leen juntos el retiro del refresco, ambos precios de la leche y la instrucción para aplicar el nuevo. El texto para varios productos también concuerda en plural (`CajaController.java:431`).

Cuando ningún producto se puede cobrar, «Dejar en pausa» es la única acción primaria del diálogo (`16b-reanudar-sin-productos.png`). La prueba comprueba que, después de «Volver», pulsar «Cobrar» vuelve a mostrar ese diálogo (`VistasTest.java:565–577`). Las cuatro capturas corresponden al modo claro a 1280 × 800. El modo oscuro y la ventana de 1000 × 640 quedaron sin comprobación visual directa.