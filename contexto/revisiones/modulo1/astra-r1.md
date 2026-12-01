VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `base.css:59` — La barra superior usa el mismo color de texto en todo el degradado. En el extremo `cielo-3`, el contraste de `texto-cielo` es de 2.30:1 en Primavera oscura, 1.91:1 en Verano oscuro, 2.93:1 en Otoño oscuro y 2.52:1 en Invierno oscuro (`Estacion.java:19`, `:27`, `:35`, `:43`).  
   Por qué importa: El nombre y el rol se alinean a la derecha, sobre la parte más clara de la barra. Su posición cambia con el ancho de ventana y la longitud del nombre. El proyecto exige 4.5:1.  
   Sugerencia: Conservar el ocaso y oscurecer el fondo bajo las etiquetas, o dar al nombre y al rol una superficie temática con contraste comprobado.

2. [MEDIA] `base.css:111` — Los controles de elección enfocados y los seleccionados usan el mismo borde primario de 2 px (`base.css:127`). Una opción ya seleccionada conserva el mismo fondo y borde cuando recibe el foco. En los botones primarios, el borde de foco también coincide con el relleno (`base.css:117`).  
   Por qué importa: Al recorrer el asistente con Tab, cuesta distinguir dónde actuará el teclado de qué opciones están guardadas en pantalla. Hay hasta seis grupos con una selección simultánea en `3-asistente-jefe.png`.  
   Sugerencia: Añadir un anillo de foco independiente del borde de selección, visible también sobre «Guardar y entrar», sin cambiar el tamaño del control.

3. [MEDIA] `configuracion-inicial.fxml:70` — Los errores de «Agregar» aparecen después de la lista de cajeros y del botón «Quitar seleccionado». En `1-configuracion-inicial.png` se ven el PIN y «Agregar», pero el mensaje queda fuera del área visible incluso a 1280 × 800. `ConfiguracionInicialController.java:73` solo actualiza el texto.  
   Por qué importa: Si el PIN está incompleto, el usuario puede pulsar «Agregar» y seguir viendo el mismo formulario sin saber qué corregir.  
   Sugerencia: Mostrar el error de alta junto a la fila del cajero. Al terminar la configuración, llevar el foco y el desplazamiento al primer campo que requiera corrección.

4. [MEDIA] `AsistenteAparienciaController.java:33` — Las miniaturas tienen medidas fijas de 210 × 110 px. Los márgenes y las separaciones del asistente también son fijos (`asistente-apariencia.fxml:32`), al igual que los del acceso (`login.fxml:44`). La prueba de capturas fija la escena en 1280 × 800 (`VistasTest.java:113`).  
   Por qué importa: Al cambiar la letra, el texto y los botones escalan, pero las imágenes y los espacios que organizan esos controles conservan su tamaño. Las capturas disponibles tampoco verifican el requisito de 1000 × 640.  
   Sugerencia: Expresar las medidas del contenido en `em`, conservar la proporción del paisaje y verificar el asistente a 1000 × 640 con letra de 20 px y densidad táctil. Comprobar que todas las opciones sean alcanzables y que «Guardar y entrar» siga visible.

5. [MEDIA] `GestorTema.java:83` — Los colores de éxito, aviso y error están definidos como hexadecimales fuera de `Estacion`. El paisaje también define colores propios para pinos, nieve y pétalos (`EscenaOcaso.java:138`, `:148`, `:164`).  
   Por qué importa: Una revisión de la paleta en `Estacion` deja fuera tanto partes visibles del ocaso como el color que usará Caja para avisar de existencias bajas.  
   Sugerencia: Incorporar esos valores a las paletas o a constantes compartidas de `Estacion`. Hacer que el generador de CSS y el paisaje consuman esa misma fuente.

6. [BAJA] `2b-login-pin-cajero.png` — Antes de escribir, el PIN se presenta como un rectángulo vacío. El prototipo aprobado muestra cuatro posiciones desde el inicio (`docs/prototipo/okzo-diseno.html:287`).  
   Por qué importa: Las cuatro posiciones comunican de un vistazo cuántos dígitos se esperan y cuánto falta para entrar.  
   Sugerencia: Mantener la entrada enmascarada y representar sus cuatro posiciones, rellenando una por cada dígito capturado.

## Choques con el resto del proyecto

La barra con contraste insuficiente se comparte entre Caja y Panel del jefe (`barra-superior.fxml:12`). El aviso de existencias bajas del Módulo 2 también heredará el color definido fuera de la paleta (`GestorTema.java:84`). Ambas correcciones corresponden a la base compartida.

## Lo que está bien

Los cuatro paisajes se distinguen por sus motivos, incluso en miniatura (`3-asistente-jefe.png`). El teclado del cajero mantiene columnas parejas y «Entrar» destaca como acción principal (`2b-login-pin-cajero.png`). Los paneles conservan la misma jerarquía de tienda, sección y usuario al pasar de Invierno claro a Otoño oscuro (`5-panel-jefe.png`, `4-caja-ana-otono-oscuro.png`).