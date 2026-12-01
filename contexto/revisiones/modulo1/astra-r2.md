VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `base.css:235` y `base.css:188` — En Verano claro, el borde que indica el foco de un campo tiene un contraste de 2.23:1 con su superficie. El borde de una opción seleccionada tiene 1.98:1 con su relleno. Ambos usan el naranja primario de `Estacion.java:25`.  
   Por qué importa: Al recorrer el formulario con Tab o elegir una opción del asistente, el contorno que identifica el estado queda por debajo de 3:1. La prueba de contraste actual comprueba pares de texto y fondo, pero estos dos indicadores quedan sin cubrir (`ContrasteTest.java:28`).  
   Sugerencia: Conservar el naranja para las acciones principales y usar un color de contorno más oscuro para la selección en Verano claro. Aplicar a los campos el anillo exterior que ya usan los botones y comprobar ambos indicadores contra sus fondos.

2. [MEDIA] `ConfiguracionInicialController.java:110` y `configuracion-inicial.fxml:70` — Al terminar la configuración, los errores del nombre de la tienda, del jefe o de su contraseña se muestran al pie del formulario, después de toda la sección de cajeros. El controlador solo cambia el texto del mensaje.  
   Por qué importa: Si las contraseñas no coinciden, el aviso y los campos que hay que corregir quedan separados por una sección completa. En `1-configuracion-inicial.png` el pie ya queda fuera de la vista mientras se editan las contraseñas.  
   Sugerencia: Mostrar el error en la tarjeta correspondiente y llevar el foco al primer campo que requiere corrección. El alta de cajeros ya tiene un mensaje local que sirve de patrón (`configuracion-inicial.fxml:64`).

3. [BAJA] `configuracion-inicial.fxml:50` — La indicación «de 8 a 72 caracteres» promete un máximo distinto del que se valida. Por ejemplo, 37 letras «á» ocupan 74 bytes y se rechazan (`Secretos.java:42`).  
   Por qué importa: El jefe puede seguir la indicación visible y recibir un error de longitud. Además, esa indicación desaparece al empezar a escribir.  
   Sugerencia: Dejar «Contraseña» como etiqueta permanente e indicar junto al campo «Usa al menos 8 caracteres». Si se supera el máximo, pedir una contraseña más corta y explicar que los caracteres acentuados ocupan más espacio.

4. [BAJA] `3-asistente-jefe.png` — El paisaje de cada tarjeta tiene esquinas superiores rectas que sobresalen del contorno redondeado. Se aprecia especialmente en Invierno, donde la ilustración interrumpe el borde azul de selección en las esquinas.  
   Por qué importa: En la opción elegida, la imagen tapa parte de la señal que la distingue de las otras tres.  
   Sugerencia: Recortar las esquinas superiores de la miniatura al radio interior de la tarjeta y dejar el borde de selección visible por fuera.

## Choques con el resto del proyecto

Los estilos de foco y selección de `base.css:186` y `base.css:233` son compartidos. La corrección de contraste también beneficiará al campo de escaneo de Caja y a los formularios del Panel del jefe.

## Lo que está bien

Las cuatro posiciones del PIN y el nombre de la cuenta elegida se leen de un vistazo (`2b-login-pin-cajero.png`). La pastilla de usuario mantiene nombre y rol legibles sobre el degradado tanto en Otoño oscuro como en Invierno claro (`4-caja-ana-otono-oscuro.png`, `5-panel-jefe.png`). A 1000 × 640, con letra de 20 px y densidad táctil, las estaciones pasan a dos columnas y «Cancelar», «Usar la de la tienda» y «Guardar» permanecen completos y visibles (`6-asistente-1000x640-letra-20-tactil.png`).