VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `restaurar-respaldo.fxml:82` — El paso final empieza con «OKZO se cerrará», aunque la ventana espera a que el jefe pulse «Cerrar OKZO» (`10i-restaurar-listo.png`).  
   Por qué importa: El jefe puede quedarse esperando el cierre automático antes de volver a abrir la aplicación.  
   Sugerencia: Abrir el mensaje con «Cierra OKZO y vuelve a abrirlo para instalar el respaldo». Conservar la frase sobre los datos que se guardarán aparte.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

Los dos hallazgos de la ronda 2 quedaron resueltos. Al entrar desde recuperación, el asistente aclara que OKZO guardará los datos aparte **si los hay** (`RestaurarRespaldoController.java:136`). Si falla la instalación, el aviso distingue entre una copia ausente y una copia que falló la verificación, e indica qué respaldo elegir en cada caso (`PuestaEnMarcha.java:123`).

En `10g-restaurar-eleccion.png`, los segundos y «(copia 2)» distinguen los respaldos hechos casi al mismo tiempo. En `10h-restaurar-confirmacion-1000x640.png`, la advertencia se lee completa antes del campo de contraseña, el error aparece junto al campo y ambos botones caben sin recorte. La comprobación visual corresponde a Invierno claro.