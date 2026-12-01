VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CobroDialogo.java:78`, `CobroDialogo.java:152` y `CobroDialogo.java:161` — La ayuda «Enter con el monto vacío cobra todo en efectivo exacto» permanece visible al elegir Tarjeta o Transferencia y después de agregar un pago. En esos estados, Enter puede agregar el saldo con el método elegido o finalizar una venta ya cubierta.  
   Por qué importa: Durante un cobro combinado, el texto junto al monto anuncia un método y un resultado distintos de los que obtendrá el cajero.  
   Sugerencia: Mostrar la ayuda de efectivo exacto solo con Efectivo seleccionado, monto vacío y sin pagos previos. Para los demás estados, indicar la acción concreta, por ejemplo «Enter agrega el saldo a Tarjeta» o «Enter finaliza la venta».

2. [BAJA] `panel-trabajador.fxml:73`, `base.css:440` y `8d-devolucion-larga-1000x640.png` — A 1000 × 640 con letra de 20 px, la barra inferior abrevia varios atajos con puntos suspensivos. Las once etiquetas comparten una sola fila.  
   Por qué importa: Se pierde parte del nombre de las acciones justo con la preferencia de letra que el cajero eligió para leerlas mejor.  
   Sugerencia: Permitir que los atajos pasen a una segunda fila cuando falte ancho. Verificar el resultado con Caja en primer plano a esa misma resolución y densidad.

3. [BAJA] `base.css:482`, `base.css:489` y `7-caja-venta.png` — «Alcohol» sigue dibujándose con el color del nombre del producto en la fila seleccionada. La regla nueva asigna el acento al `Label`, pero la regla de selección aplica `-fx-fill` directamente a su nodo `.text`.  
   Por qué importa: La cerveza recién escaneada conserva la identificación escrita, pero pierde la señal cromática prevista para reconocerla de un vistazo.  
   Sugerencia: Aplicar `-okzo-acento` también al relleno de `.etiqueta-alcohol .text` en la fila seleccionada y comprobar el resultado en la captura de venta.

## Choques con el resto del proyecto

La barra de atajos truncada y el color de «Alcohol» en selección siguen pendientes frente a `contexto/03-ui.md`, reglas 8 y 9.

## Lo que está bien

`CobroDialogo.java:81` y `CobroDialogo.java:200` confirman que «Agregar pago» solo agrega y se deshabilita al cubrir el total. En `8c-caja-peso-invalido.png`, el aviso queda junto al valor `0` y ofrece un ejemplo válido. En `8d-devolucion-larga-1000x640.png`, «Cancelar» y «Devolver» permanecen visibles mientras se recorren los productos. En `7c-caja-corte-verano.png`, los importes comparten borde derecho y **$793.10** destaca como efectivo esperado. `4-caja-ana-otono-oscuro.png` muestra la Caja oscura en reposo, por lo que la apertura en ese tema queda sin verificación visual.