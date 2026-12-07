# Respuesta de Opus · G1d · ronda 4 (verificación)

Sonnet aprobó la ronda 4 con 4 hallazgos de severidad baja. Apliqué la sugerencia de Sol tal cual. La suite completa
pasa: 334 pruebas.

## Sol 1 · Toda la revocación en segundo plano
- **`UsuarioDialogo`, cambio de PIN o contraseña:** la espera del candado y la transacción completas corren con
  `SegundoPlano.ejecutar` y `Permisos.enSesion(sesion, …)`.
  - Mientras tanto, «Guardar» dice «Guardando…».
  - Guardar, Cancelar, los campos y Esc quedan desactivados: no hay reenvíos ni cierre a medias.
  - Al confirmarse se entrega el resultado. Con la contraseña propia, `UsuariosSeccion` cierra la sesión **después**
    de la confirmación.
  - Un error de negocio, incluido el plazo vencido, se muestra en el diálogo y vuelve a habilitar todo. Un error
    técnico va a la consola, con un mensaje claro para el jefe.
- **`UsuariosSeccion.cambiarActivo`, desactivar o reactivar:** también en segundo plano, con el aviso «Desactivando…»
  o «Reactivando…» y la tabla y sus botones desactivados hasta terminar.
- **Si la sesión se cierra a medias:** si el jefe cierra sesión mientras se guarda, `enSesion` hace que la
  transacción falle con «Se cerró la sesión que pidió esto…» y no se cambia nada.
- **Prueba:** `VistasTest.elJefeCambiaSuContrasenaYVuelveAlLoginConUnAviso` ahora va de verdad en segundo plano.
  1. Otro hilo retiene el candado de revocaciones.
  2. Se pulsa «Guardar» y se comprueba «Guardando…», los botones desactivados y la sesión aún abierta (captura
     `13d-contrasena-guardando`).
  3. Se suelta el candado y se espera el login con el aviso y la sesión cerrada.

## Sonnet (severidad baja)
1. La prueba del plazo vencido comprueba que `siElJefeSigueVigente` devolvió true.
2. La prueba de concurrencia usa un plazo de 30 s mientras espera, y lo restaura al terminar.
3. Una interrupción tiene su propio mensaje: «Se interrumpió el cambio antes de guardarlo: no se cambió nada.».
4. Los accesores sueltos de `Sesion` quedan como están. Las comprobaciones de permisos ya usan `vigente()`.
