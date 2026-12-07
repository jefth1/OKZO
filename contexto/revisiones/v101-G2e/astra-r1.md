VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `16g-configuracion-alcohol-confirmado.png` — Después de guardar, la tarjeta dice «Caja ya vende alcohol de 10:00 a 22:00» y, dos líneas más abajo, todavía pide «Confirma el horario». Además, la primera frase da por habilitada la venta aunque la tarjeta siguiente indica que los días de ley seca también la bloquean.  
   Por qué importa: El jefe acaba de confirmar el horario y recibe mensajes distintos sobre qué quedó guardado, si falta otro paso y cuándo puede vender.  
   Sugerencia: Dejar un solo estado visible, «Horario confirmado de 10:00 a 22:00». Mostrar la indicación de revisar el reglamento mientras esté pendiente la confirmación y conservar la ayuda sobre el cruce de medianoche.

2. [BAJA] `configuracion-inicial.fxml:94` y `ConfiguracionSeccion.java:98` — La configuración inicial explica el cruce de medianoche con «Si “a” es antes que “de”». En el panel, la ayuda habla de «hasta» y «desde», pero con ambos campos llenos solo se ve «a» entre las horas.  
   Por qué importa: Tanto para corregir una hora inválida como para capturar un horario nocturno, el jefe tiene que deducir a qué campo se refiere el mensaje.  
   Sugerencia: Usar «Inicio» y «Fin» como etiquetas visibles en ambas pantallas y repetir esos nombres en la validación. La ayuda puede decir «Si la hora de fin es anterior a la de inicio, la venta termina al día siguiente».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `16f0-inicio-alcohol-sin-confirmar.png`, el aviso aparece antes de las ventas, aclara que los demás productos se pueden vender y ofrece una sola acción, «Revisar horario». En `16f-configuracion-alcohol-sin-confirmar.png`, «Sin confirmar» comunica el estado aun sin distinguir el rojo e identifica el botón que lo resuelve. En `16e-configuracion-inicial-alcohol.png`, el error queda dentro de la tarjeta y da ejemplos válidos. Las cuatro capturas muestran Invierno claro a 1280 × 800.