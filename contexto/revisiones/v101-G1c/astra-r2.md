VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `RestaurarRespaldoController.java:127` — Al entrar desde recuperación, el asistente afirma «El archivo actual no se borra: se guarda aparte». En `0-recuperacion.png`, la pantalla desde la que se llega indica que falta ese archivo.  
   Por qué importa: Antes de elegir el respaldo, el jefe recibe dos mensajes incompatibles sobre qué datos conserva la computadora.  
   Sugerencia: Usar la misma condición que en el paso final de `10i-restaurar-listo.png`: «Si hay datos en esta computadora, OKZO los guardará aparte».

2. [MEDIA] `PuestaEnMarcha.java:114` — Cuando una copia falla la verificación, el aviso afirma que «la tienda sigue con sus datos». `RecuperacionController.java:47` muestra ese mismo aviso cuando los datos faltan o están dañados.  
   Por qué importa: El jefe puede interpretar que la caja ya puede operar, aunque sigue en la pantalla de recuperación.  
   Sugerencia: Indicar qué pasó con la copia y cómo continuar: «No se pudo instalar el respaldo. OKZO guardó la copia que falló como «…». Elige otro respaldo». La pantalla de recuperación ya explica el estado de la tienda.

## Choques con el resto del proyecto

Ninguno adicional.

## Lo que está bien

En `10g-restaurar-eleccion.png`, los segundos y «(copia 2)» permiten distinguir los respaldos. Cuando la lista está vacía, «Buscar otro archivo…» queda como única acción primaria (`RestaurarRespaldoController.java:164`). La lista ya mide `14em` (`base.css:149`) y el paisaje toma la estación y el modo correspondientes a la entrada (`RestaurarRespaldoController.java:116`).

En `10h-restaurar-confirmacion-1000x640.png` se leen completos la advertencia, el error de contraseña y ambos botones. El login también conserva etiquetas independientes para el error de acceso y el aviso de restauración (`login.fxml:65`).