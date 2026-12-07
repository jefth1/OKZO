VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:557` — Si se pulsa la X con «Cobrar» abierto y falla el guardado, Caja muestra el error en el panel que queda detrás del diálogo. El diálogo sigue en primer plano y la capa oscurece el aviso (`CajaController.java:360`, `Dialogo.java:128`, `Dialogo.java:137`, `Navegador.java:80`).
   Por qué importa: El cajero sigue viendo el formulario de cobro, pero la explicación de por qué la ventana sigue abierta aparece fuera del diálogo activo.
   Sugerencia: Mostrar el fallo en el diálogo que está en primer plano y conservar los datos de cobro para que el cajero pueda continuar.

2. [BAJA] `CajaController.java:583` y `CajaController.java:588` — Los dos mensajes de fallo indican que se vuelva a «cerrar sesión», incluso cuando el cajero pulsó la X.
   Por qué importa: El texto dirige al cajero a otra acción para reintentar el cierre.
   Sugerencia: Usar «vuelve a intentar salir» en ambos mensajes. Sirve tanto para la X como para «Cerrar sesión».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `13a-contrasena-propia`, la ayuda se lee completa bajo «Confirmar contraseña», antes de «Guardar», la única acción primaria. En `13b-login-contrasena-cambio`, el aviso confirma el cambio e indica con qué contraseña entrar. Ambas capturas conservan la paleta de Invierno claro.