VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ConfiguracionSeccion.java:227`, `ConfiguracionSeccion.java:230`, `TiendaService.java:89` — El primer Guardar detecta el conflicto de horario. Al mostrar el aviso, la pantalla actualiza `horarioVisto` y deja ambos campos tal como estaban. Si otro jefe adelantó el cierre de 22:00 a 20:00 y aquí solo se cambió la apertura a 11:00, el siguiente Guardar aplica 11:00–22:00.  
   Por qué importa: El reintento vuelve a permitir la venta de alcohol entre las 20:00 y las 22:00, aunque el jefe nunca editó el cierre.  
   Sugerencia: Actualizar con el valor vigente cada límite que el jefe dejó intacto, conservar los límites que sí editó y señalar cuáles cambiaron en ambas ventanas antes de volver a guardar.

2. [ALTA] `AuthService.java:65`, `AuthService.java:77`, `LoginController.java:194`, `UsuarioDAOSQLite.java:190` — El login comprueba la credencial dentro de la transacción, pero obtiene `version_sesion` después. Si otra ventana desactiva y reactiva la cuenta entre ambas lecturas, el login abre una sesión con la versión nueva a partir de una autenticación anterior a la baja.  
   Por qué importa: La sesión pasa la comprobación de vigencia y puede operar aunque el jefe también haya cambiado el PIN o la contraseña durante la baja (`Permisos.java:80`).  
   Sugerencia: Devolver la versión de sesión junto con el usuario desde la misma transacción que valida la credencial. Probar la baja y reactivación entre la autenticación y la apertura de la sesión. `JefeAdministracionTest.java:116` cubre una sesión que ya tenía guardada la versión anterior.

3. [MEDIA] `UsuariosSeccion.java:110`, `UsuariosSeccion.java:130` — La pantalla deshabilita «Cambiar PIN» y «Cambiar contraseña» para cuentas desactivadas. El atajo Enter también queda bloqueado por la misma condición.  
   Por qué importa: El jefe debe reactivar la cuenta para cambiar su credencial desde el panel. Durante ese intervalo, la credencial anterior puede volver a usarse.  
   Sugerencia: Habilitar el cambio de PIN o contraseña para cualquier cuenta seleccionada y mantener la reactivación como acción independiente.

4. [MEDIA] `ConfiguracionSeccion.java:247`, `TiendaService.java:81`, `TiendaService.java:86` — El formulario acepta horas con segundos. El servicio comprueba que sean distintas antes de quitarles los segundos. Por ejemplo, guarda `10:00:10` y `10:00:50` como `10:00` y `10:00` y confirma el cambio.  
   Por qué importa: Caja interpreta ese horario como bloqueo de venta de alcohol durante todo el día (`ReglaAlcoholService.java:74`).  
   Sugerencia: Rechazar segundos y fracciones en la captura y validar que los límites sean distintos con la misma precisión que se guardará.

## Choques con el resto del proyecto

- El reintento del horario conserva un límite obsoleto que el jefe dejó intacto, en contra de `contexto/05-modulos.md:205`.
- Leer la versión después de autenticar rompe la garantía de invalidación tras una baja (`contexto/05-modulos.md:199`).
- El panel impide preparar la credencial de una cuenta desactivada, flujo permitido en `contexto/05-modulos.md:213`.
- La validación del horario permite persistir límites iguales, en contra de `contexto/05-modulos.md:196`.

## Lo que está bien

La salida de Caja conserva la venta en pausa aunque el cajero haya sido desactivado (`VentaService.java:158`). El diálogo de contactos incorpora los valores vigentes en los campos que el jefe dejó intactos (`ContactoDialogo.java:61`). Configuración valida las fechas con resolución estricta y muestra el aviso en la tarjeta (`ConfiguracionSeccion.java:41`, `ConfiguracionSeccion.java:283`). Las cinco capturas muestran los avisos de alta o guardado y el comportamiento de Configuración a 1000 × 640. La revisión fue estática, con lectura de las pruebas y sin ejecutar Maven.