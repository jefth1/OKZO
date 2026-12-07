VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `13d-contrasena-guardando.png` — «Guardando…» es el único indicador de progreso del diálogo. Al deshabilitar el botón, el texto blanco queda sobre un fondo azul claro con un contraste de 1,79:1, por debajo del mínimo de 4,5:1 del proyecto (`UsuarioDialogo.java:134`, `contexto/03-ui.md`, regla 1).  
   Por qué importa: Durante la espera, al jefe con baja visión le cuesta distinguir si la aplicación recibió la orden de guardar.  
   Sugerencia: Mostrar «Guardando…» en una etiqueta de estado que conserve el contraste del tema mientras los campos y botones siguen deshabilitados.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El cambio de PIN o contraseña y la activación o desactivación se ejecutan en segundo plano. El diálogo impide reenviar con Enter o cerrar con Esc durante la espera y, si hay un error, vuelve a habilitar los controles y muestra el motivo en el mismo lugar (`UsuarioDialogo.java:88`, `UsuarioDialogo.java:110`, `UsuarioDialogo.java:121`, `UsuarioDialogo.java:142`, `UsuariosSeccion.java:174`).

El cierre de la sesión propia ocurre después de confirmar el cambio. La prueba comprueba que la sesión sigue abierta mientras se guarda y que el login muestra «Tu contraseña cambió. Entra con la nueva.» al terminar (`UsuariosSeccion.java:141`, `VistasTest.java:1708`, `VistasTest.java:1740`).