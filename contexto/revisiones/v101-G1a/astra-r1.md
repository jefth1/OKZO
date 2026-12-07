VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `InicioSeccion.java:64` — El aviso «Cierra y borra esa copia anterior» aparece bajo el título «Hay otra base de una versión anterior en esta computadora». «Esa copia» puede referirse tanto al programa como al archivo que contiene las ventas registradas aparte.
   Por qué importa: En `5b-jefe-inicio-otra-base`, el jefe recibe una instrucción de borrado sin una distinción clara entre el programa y los datos que debe conservar.
   Sugerencia: Usar «Se registraron ventas en la versión anterior de OKZO. Conserva esos datos. Para las próximas ventas, usa solo la versión actual».

2. [MEDIA] `PuestaEnMarcha.java:115` — Los avisos de arranque, incluido el de una base de versión más nueva, abren un `Alert` estándar sin aplicar el tema de la tienda ni definir el texto del botón que cierra OKZO.
   Por qué importa: Cuando el arranque se detiene, ese diálogo es toda la interfaz visible. Su apariencia queda fuera del tema Invierno claro y su acción de salida depende de la etiqueta predeterminada de JavaFX.
   Sugerencia: Aplicar al diálogo la apariencia predeterminada de la tienda y rotular su única acción «Salir de OKZO», como en Recuperación.

## Choques con el resto del proyecto

Los avisos de `PuestaEnMarcha.java:115` quedan fuera del mecanismo de tema, letra y densidad que aplica `GestorTema.java:31` al resto de las pantallas.

## Lo que está bien

`0-recuperacion` conserva el paisaje de Invierno y reserva el único botón primario para «Salir de OKZO». En `0b-recuperacion-confirmacion-1000x640`, el error aparece completo debajo del campo, indica exactamente qué escribir y deja visibles ambos botones. En `5b-jefe-inicio-otra-base`, el aviso queda a la vista entre el saludo y las ventas. Las tres capturas corresponden a la apariencia predeterminada.