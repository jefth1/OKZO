VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `base.css:69` — Con el nombre largo de `14e-jefe-barra-nombre-largo-1000x640.png`, «Panel del jefe» queda sobre el extremo derecho del degradado. En Verano oscuro, a la altura del centro del rótulo (90 % del ancho), el contraste calculado es de **2.28:1**, por debajo del mínimo de **4.5:1**. El cálculo usa la posición de la captura, el degradado de `base.css:53` y la paleta de `Estacion.java:30`. Las cinco capturas muestran Invierno claro.
   
   Por qué importa: La sección cabe completa, pero cuesta leerla en una apariencia admitida. `ContrasteTest.java:39` solo comprueba el texto de la barra contra los dos primeros colores del degradado.
   
   Sugerencia: Dar a la marca y a la sección un fondo de superficie con su color de texto cuando la identidad ocupe la fila completa. Verificar esa combinación con el mismo nombre largo en Verano oscuro.

## Choques con el resto del proyecto

`contexto/03-ui.md` reserva el texto directo de la barra para el lado izquierdo. En `14e-jefe-barra-nombre-largo-1000x640.png`, el título de sección llega hasta el margen derecho sin fondo propio.

## Lo que está bien

La barra conserva una sola fila a 1200 × 760. A 1000 × 640, las acciones quedan completas tanto con «OKZO» como con el nombre largo. En la apertura se leen los tres botones y «Abrir caja» conserva la prioridad visual. `14a-jefe-caja.png`, `14c-jefe-barra-panel-1000x640.png`, `14d-jefe-apertura-1000x640.png`, `14e-jefe-barra-nombre-largo-1000x640.png`.

La confirmación identifica la venta por su importe de $29.50 y distingue «Volver» de «Confirmar». En devoluciones, la ayuda y el campo ya se dirigen al jefe en segunda persona. `14b-jefe-confirma-cancelar.png`, `AutorizacionDialogo.java:42`, `AutorizacionDialogo.java:45`.