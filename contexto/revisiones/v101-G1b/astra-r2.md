VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `7d-caja-respaldo-fallido.png` — La franja dice «Corte cerrado» mientras el panel lateral indica «Caja abierta con fondo de $500.00». El aviso persiste al abrir otro turno, pero su texto no identifica a qué corte se refiere.  
   Por qué importa: El cajero que inicia turno puede interpretar que el aviso describe su caja actual.  
   Sugerencia: Empezar la franja con «El respaldo del último corte quedó pendiente». Mantener la indicación de revisar el espacio libre y el botón «Reintentar respaldo».

2. [BAJA] `VistasTest.java:1150` y `VistasTest.java:1170` — La prueba comprueba que el botón admite foco y lo activa con `fire()`. Queda sin verificar el recorrido real con teclado.  
   Por qué importa: Un cambio en el orden de Tab podría dejar el reintento fuera del recorrido esperado sin que falle la prueba.  
   Sugerencia: Partir del campo de escaneo, pulsar Tab, comprobar que el foco llega a «Reintentar respaldo», activarlo con Espacio y verificar que el foco vuelve al escaneo al terminar.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `7f-caja-respaldo-fallido-1000x640.png` se leen completos el aviso y el botón bajo el escaneo, sin desplazarse, con letra de 20 px y densidad táctil. El guardado usa `texto-suave` y el fallo usa `mensaje-error` (`CajaController.java:425`). En `7e-caja-respaldo-reintentado.png`, la franja desaparece tras el éxito y la tabla recupera su espacio.