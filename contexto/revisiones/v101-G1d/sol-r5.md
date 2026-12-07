VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `Navegador.java:59` — La X y Alt+F4 pueden cerrar OKZO durante «Guardando…». El diálogo deshabilita Cancelar y Esc, pero el cierre de la ventana no consulta ese estado. El trabajo corre en un hilo daemon (`UsuarioDialogo.java:131`, `UsuarioDialogo.java:142`, `Navegador.java:72`, `SegundoPlano.java:53`).  
   Por qué importa: OKZO puede salir antes de confirmar el cambio o después de confirmarlo sin mostrar el resultado. Al volver, el jefe puede desconocer qué contraseña o PIN quedó vigente.  
   Sugerencia: Mantener abierta la ventana mientras se resuelve la revocación, mostrar el estado y permitir el cierre cuando se conozca el resultado.

2. [MEDIA] `UsuariosSeccion.java:177` — Durante una baja o reactivación sigue disponible «Cerrar sesión». Si el servicio ya pasó `exigirJefe()`, puede confirmar el cambio después de que se cierre la sesión. `enSesion` comprueba el identificador al validar permisos y la transacción confirma sin volver a comprobarlo (`Permisos.java:134`, `Permisos.java:178`, `UsuarioService.java:76`, `ConexionBD.java:80`, `Navegador.java:130`).  
   Por qué importa: El jefe puede volver al login mientras el cambio de acceso todavía puede guardarse. La respuesta de Opus indica que en ese caso la transacción falla sin cambios.  
   Sugerencia: Impedir el cierre de sesión durante la baja o reactivación hasta conocer el resultado, manteniendo la espera y la escritura fuera del hilo de JavaFX.

3. [BAJA] `UsuariosSeccion.java:180` — Si el jefe cambia de sección durante una baja o reactivación, al volver se borra el aviso de progreso o el resultado que llegó mientras estaba fuera. `alMostrar()` llama a `recargar()`, e `intentar()` limpia el mensaje antes de leer la lista (`UsuariosSeccion.java:75`, `UsuariosSeccion.java:94`, `VistaSeccion.java:173`).  
   Por qué importa: Si vence el plazo, el jefe puede volver a Usuarios sin la explicación de por qué el acceso sigue igual ni cómo reintentar.  
   Sugerencia: Restaurar el aviso de progreso al volver y conservar el resultado hasta mostrarlo después de la recarga.

## Choques con el resto del proyecto

Ninguno adicional.

## Lo que está bien

La espera del candado y la transacción completa salen del hilo de JavaFX en las tres operaciones. La captura `13d-contrasena-guardando` muestra el estado de guardado, el diálogo bloquea los reenvíos y, al fallar, vuelve a habilitar los controles y muestra el error. Por la ruta normal, la contraseña propia lleva al login con el aviso después de que se confirma el cambio (`UsuarioDialogo.java:87`, `UsuarioDialogo.java:110`, `UsuarioDialogo.java:120`, `UsuariosSeccion.java:141`, `UsuariosSeccion.java:177`, `VistasTest.java:1740`). Revisión de código y captura, sin ejecutar pruebas.