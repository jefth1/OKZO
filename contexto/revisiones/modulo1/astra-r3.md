VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ConfiguracionInicialController.java:100` y `ConfiguracionInicialController.java:151` — Si el jefe y un cajero tienen el mismo nombre, «Terminar configuración» deja al usuario en el formulario sin mostrar el motivo. Al validar las tarjetas se oculta la etiqueta `mensaje`. Cuando el servicio rechaza el duplicado, el controlador cambia el texto de esa etiqueta, que sigue invisible (`Controles.java:25`, `ConfiguracionService.java:75`).  
   Por qué importa: El jefe puede repetir la acción sin saber qué nombre debe corregir para terminar el alta.  
   Sugerencia: Mostrar el aviso de nombre repetido en la tarjeta de cajeros, junto a la lista. Para los errores generales del servicio, usar `Controles.mostrarMensaje(mensaje, e.getMessage())` y comprobar que el aviso quede visible al enviar el formulario.

2. [BAJA] `panel-trabajador.fxml:14` y `panel-administrador.fxml:14` — Ambos paneles fijan en `spacing="10"` la separación entre título y descripción.  
   Por qué importa: Al aumentar la letra, el texto crece y la separación permanece en 10 px.  
   Sugerencia: Aplicar la clase compartida `grupo`, que ya define esa separación en `em` (`base.css:114`).

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `3-asistente-jefe.png`, el borde de Invierno rodea toda la miniatura y la selección se distingue con claridad. En `6-asistente-1000x640-letra-20-tactil.png`, las estaciones pasan a dos columnas y los tres botones inferiores conservan sus etiquetas completas. El foco de los campos y el borde de selección usan los colores del tema, con comprobaciones de contraste para las ocho paletas (`base.css:186`, `base.css:238`, `ContrasteTest.java:42`).

La barra compartida mantiene legibles el nombre y el rol tanto en Caja con Otoño oscuro como en el panel del jefe con Invierno claro (`4-caja-ana-otono-oscuro.png`, `5-panel-jefe.png`).