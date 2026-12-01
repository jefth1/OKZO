VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `7b-caja-cobro.png`, `CobroDialogo.java:77` y `CobroDialogo.java:144` — En el estado inicial, «Agregar pago» finaliza la venta si el monto está vacío y el método es efectivo. En ese mismo momento, «Finalizar venta» aparece deshabilitado.  
   Por qué importa: El cajero que toca «Agregar pago» para incorporar el efectivo y revisar el cambio registra la venta antes de lo que indica la pantalla.  
   Sugerencia: Conservar el cobro exacto con un solo Enter desde el campo de monto e indicarlo junto al campo. Hacer que «Agregar pago» agregue el importe a la lista para revisarlo y que el botón de cierre sea «Finalizar venta».

2. [MEDIA] `8c-caja-peso-invalido.png`, `Dialogo.java:68` y `Dialogo.java:100` — El diálogo de peso ocupa casi toda la altura disponible. Con `0` en el campo, el aviso aparece unos 445 píxeles por debajo y omite la condición que falló: el peso debe ser mayor que cero.  
   Por qué importa: El cajero conserva el valor para corregirlo, pero tiene que recorrer visualmente casi toda la ventana para encontrar una indicación que solo describe el formato.  
   Sugerencia: Ajustar los diálogos cortos a su contenido y reservar el desplazamiento para cuando se alcance la altura máxima. Mostrar junto al campo «Escribe un peso mayor que cero, por ejemplo 0.350 kg».

3. [BAJA] `7-caja-venta.png`, `base.css:425` y `base.css:482` — Al seleccionar la cerveza, la regla de selección sustituye el acento de la etiqueta «Alcohol» por el color del texto del producto.  
   Por qué importa: La marca pierde su distinción cromática precisamente en el renglón que el cajero acaba de escanear.  
   Sugerencia: Conservar el acento de «Alcohol» en el renglón seleccionado y comprobar su contraste sobre el fondo de selección de cada paleta.

## Choques con el resto del proyecto

El aviso de peso queda separado del campo y la marca «Alcohol» pierde su acento al seleccionar la fila. Ambos casos afectan reglas explícitas de `contexto/03-ui.md`, puntos 7 y 9.

## Lo que está bien

En `8d-devolucion-larga-1000x640.png`, la devolución conserva visibles «Cancelar» y «Devolver» con letra de 20 px y densidad táctil, y la lista tiene desplazamiento propio. En `8-caja-seleccion.png` se distingue el refresco seleccionado y «Quitar Supr» está disponible como botón. En `7c-caja-corte-verano.png`, los importes comparten borde derecho y «Efectivo esperado» destaca sobre el desglose. La captura `4-caja-ana-otono-oscuro.png` permite revisar la Caja oscura en reposo, pero no muestra el diálogo de apertura.