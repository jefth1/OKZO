# Revisión de código · 1.0.1 · G1d · ronda 5 (Claude Sonnet, verificación)

Revisé `UsuarioDialogo.guardar/ocupar/cerrablePorEsc`, `UsuariosSeccion.cambiarSecreto/cambiarEstado/cambiarActivo/ocupar`,
`SegundoPlano`, `Permisos.revocando` (mensaje de interrupción) y la prueba nueva de `VistasTest`. Solo lectura.

## Resuelto
- **Todo el cambio fuera del hilo de JavaFX.** El diálogo (PIN/contraseña) y `cambiarActivo` llaman al servicio dentro de
  `SegundoPlano.ejecutar(() -> Permisos.enSesion(sesion, …))`: la espera del candado (hasta 3 s) y la transacción ya no congelan la
  ventana. El alta de usuario nuevo sigue síncrona (no revoca nada, no usa el candado).
- **Reentrada.** Diálogo: `ocupado` hace que `guardar()` (Enter en cualquier campo o botón) salga de inmediato, `ocupar(true)`
  deshabilita campos y botones y `cerrablePorEsc` devuelve false, así que no hay doble envío ni cierre a la mitad. Sección: `ocupado`
  corta `cambiarSecreto`/`cambiarEstado` (incluido el atajo Enter) y `ocupar` desactiva tabla y botones; se reactivan en ambos
  callbacks (éxito y error), incluso ante `Throwable` porque `SegundoPlano` lo envuelve y lo manda a `alFallar`.
- **La contraseña propia cierra la sesión solo tras confirmar.** `aceptar(...)` (y con él `Navegador.cerrarSesion`) solo corre en el
  callback de éxito; el error deja el diálogo abierto con el mensaje. Durante «Guardando…» la sesión sigue activa (la prueba lo
  comprueba). Si el cierre es impedido, se avisa en la sección.
- **Callbacks tardíos.** Si la sesión terminó mientras tanto (p. ej. X de la ventana), el callback evalúa `Sesion.activa()` y, si ya no
  hay sesión, cae a `confirmar(recargar(), …)`: `recargar` usa `intentar`, que absorbe la `ValidacionException` («Inicia sesión como
  jefe…») y la muestra en la sección ya fuera de pantalla; no sube una excepción a `Platform.runLater`. Si el jefe se movió a otra
  sección, el callback actualiza los controles de la sección anterior, que siguen siendo válidos (no hay nodos liberados). La
  ventana que se cierra deja morir el hilo (es demonio) y la transacción es atómica: se confirma o no se confirma.
- **Trabajo ligado a la sesión.** `Sesion.id()` se captura en el hilo de la interfaz antes de lanzar el trabajo; si cambiara la
  sesión, `exigirSesionVigente` rechaza («Se cerró la sesión que pidió esto…»).

## Hallazgos (bajos, no bloquean)
1. `VistasTest.elJefeCambiaSuContrasena…`: el cambio en segundo plano espera el candado como máximo 3 s (`esperaRevocacion`), y el
   hilo `retiene` solo se suelta en el `finally` después de generar dos PNG (`13a`, `13d`) en el hilo de la prueba. En un equipo muy
   cargado, escribir las capturas podría pasar de 3 s y el cambio fallaría por plazo («no se cambió nada»), con lo que la prueba
   terminaría en «No se abrió el login con el aviso». Sugerencia: soltar el candado (`soltar.countDown()`) justo después de que
   `guardando` se complete y antes de escribir los PNG, o volver público para pruebas un ajuste de `esperaRevocacion`.
2. `UsuarioDialogo`: tras un error en el segundo plano, `ocupar(false)` reactiva los campos pero no devuelve el foco (se perdió al
   deshabilitarlos); conviene `secreto.requestFocus()` para poder corregir y reenviar con el teclado.
3. `Permisos.enSesion(sesion, …)` con `sesion == null` (sin sesión al lanzar) equivale a «sin ligadura»; no es un riesgo porque
   `exigirJefe` falla sin sesión, pero un `Objects.requireNonNull` o un aviso temprano haría el flujo más claro.

Veredicto: APROBADO
