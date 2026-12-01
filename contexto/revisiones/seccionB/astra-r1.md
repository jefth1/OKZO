VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CobroDialogo.java:62`, `CobroDialogo.java:70`, `CobroDialogo.java:97` y `7b-caja-cobro.png` — El cobro tiene dos pasos inaccesibles según cómo se opere la caja. Con ratón o pantalla táctil se puede elegir el método y escribir el monto, pero falta un botón para agregar el pago. Con teclado se puede agregar con Enter, pero Tab omite los tres métodos. Además, el efectivo exacto requiere dos pulsaciones de Enter.  
   Por qué importa: Para cobrar con tarjeta usando teclado o registrar un pago combinado usando solo el puntero, el cajero tiene que cambiar de dispositivo a mitad del cobro.  
   Sugerencia: Hacer enfocable el selector de método, incorporar «Agregar pago» junto al monto y deshabilitar «Quitar último pago» mientras la lista esté vacía. Conservar un solo Enter para finalizar desde el monto vacío cuando se cobre todo en efectivo.

2. [MEDIA] `Dialogo.java:54`, `DevolucionDialogo.java:42` y `DevolucionDialogo.java:86` — La devolución crea una fila editable por producto dentro de una tarjeta sin desplazamiento. El número de filas puede superar el alto de la ventana y los botones quedan después de la última fila.  
   Por qué importa: Un ticket largo deja cantidades y acciones fuera del área visible. La letra de 20 px y la densidad táctil reducen aún más el número de filas que caben. La captura a 1000 × 640 corresponde al asistente de apariencia.  
   Sugerencia: Dar desplazamiento al cuerpo del diálogo y conservar visibles el título y las acciones. Verificar devolución con un ticket largo y cobro con referencia y mensaje de error a 1000 × 640, con letra de 20 px y densidad táctil.

3. [MEDIA] `CajaController.java:90`, `CajaController.java:185` y `panel-trabajador.fxml:58` — La tabla del ticket queda fuera del recorrido con Tab y los atajos de Caja no permiten mover la selección entre renglones. «Ventas del día» y «Corte de caja» también quedan fuera de Tab y carecen de atajo. «Quitar» solo está disponible con Supr.  
   Por qué importa: Con teclado, el cajero no puede elegir una línea anterior para corregirla con F3 ni llegar al corte. Con pantalla táctil puede seleccionar la línea, pero carece de una acción para quitarla.  
   Sugerencia: Permitir seleccionar renglones con las flechas desde el escaneo o al entrar a la tabla con Tab. Incluir ventas y corte en el recorrido de foco y añadir «Quitar línea» para el renglón seleccionado.

4. [MEDIA] `VentasDelDiaDialogo.java:23` y `VentasDelDiaDialogo.java:29` — «Ventas del día» muestra el resumen por folio y solo ofrece «Cerrar». Falta «Ver detalle», previsto en el Módulo 2.  
   Por qué importa: El cajero puede localizar una venta por hora y total, pero no comprobar qué productos se cobraron desde esa consulta.  
   Sugerencia: Incorporar «Ver detalle» para la venta seleccionada, permitir abrirla con Enter y devolver el foco al mismo folio al regresar.

5. [BAJA] `CorteDialogo.java:64`, `CobroDialogo.java:80` y `7c-caja-corte-verano.png` — Los importes del corte comparten el borde izquierdo. En la lista de pagos, cada monto se concatena al nombre del método, por lo que su posición también depende de la longitud del texto.  
   Por qué importa: Cuesta comparar pesos y centavos entre filas, especialmente al revisar un corte o un pago combinado. La tabla del ticket ya muestra la alineación esperada en `7-caja-venta.png`.  
   Sugerencia: Reservar una columna para importes, alinearla a la derecha y conservar el énfasis de «Efectivo esperado».

## Choques con el resto del proyecto

En `base.css:489`, la capa modal usa el color de texto al 45 % de opacidad. En `4-caja-ana-otono-oscuro.png` esto aclara toda la caja detrás de «Abrir caja» y produce un velo gris, mientras que en `7b-caja-cobro.png` el fondo se oscurece. Conviene definir en `Estacion.java` un color de sombreado que oscurezca el fondo en ambos modos.

## Lo que está bien

En `7-caja-venta.png`, el total, las cuatro piezas y «Cobrar F12» se leen juntos de un vistazo. La etiqueta «Alcohol» identifica el producto con texto además del color. En `7c-caja-corte-verano.png`, el tamaño de «Efectivo esperado» distingue la cifra que el cajero debe comparar con el efectivo contado.