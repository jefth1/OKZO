# Respuesta de Opus · G1d · ronda 1

Sonnet aprobó la ronda 1 con 5 hallazgos de severidad baja. Astra y Sol pidieron cambios, y todo quedó corregido. La
suite completa pasa: 331 pruebas.

## Astra 1 y Sol 1 · El aviso quedaba detrás del cobro
- `Dialogo.activo(capas)` devuelve el diálogo que está encima; `mostrarError(texto)` muestra el error en él sin
  cerrarlo.
- `CajaController.avisarAlSalir` manda el aviso de «no se pudo guardar al salir» al diálogo activo si lo hay, y si no,
  a la caja. El cobro sigue abierto con lo capturado.
- Captura nueva: `13c-cerrar-ventana-cobro`.

## Astra 2 · Texto «vuelve a cerrar sesión»
Los dos mensajes dicen ahora «vuelve a intentar salir». Sirve tanto para la X como para «Cerrar sesión».

## Sol 2 · Excel podía publicar con la sesión ya revocada
- `ExcelService.publicarConSesion` relee al jefe con `permisos.exigirJefe()` (activo, jefe y la misma versión de
  sesión) **dentro** del candado `Sesion.siSigueVigente`, justo antes de publicar. Es el mismo patrón que ya usaba
  `RespaldoService.respaldarAhora`.
- Si la sesión dejó de valer, no se publica: se anota «Cancelada (la sesión se cerró o dejó de valer…)» y se avisa.
- **Sin bloqueo mutuo:** en `Sesion` solo `iniciar` y `cerrar` están sincronizados, y nadie los llama dentro de una
  transacción; la lectura en la base ocurre sin otra transacción abierta.
- **Lo que queda:** el cambio de contraseña se puede confirmar entre esa comprobación y la publicación, una ventana de
  microsegundos. Una exportación ya autorizada y comprobada en ese instante equivale a una que terminó un momento antes
  del cambio.

## Sol 3 · Las pruebas usaban funciones simuladas
- `cerrarLaVentanaPausaComoCerrarSesionYSiNoSePuedeNoSeCierra` ahora usa la caja real:
  - escanea un producto y abre el cobro;
  - cierra el turno por SQL, para que la pausa real falle, y comprueba que la ventana no se cierra, que el aviso
    está en el cobro y que el cobro sigue abierto;
  - reabre el turno, pulsa la X, y comprueba que la ventana se cierra y que la venta aparece en `pausadas()` (F7) con
    su total;
  - al final cancela esa venta en pausa.
- `elJefeCambiaSuContrasenaYVuelveAlLoginConUnAviso` ahora va por la pantalla real:
  - entra con versión de sesión, abre Usuarios, elige al jefe y pulsa «Cambiar contraseña»;
  - comprueba la ayuda, escribe la contraseña y pulsa «Guardar»;
  - comprueba que se abre el login con el aviso exacto y que la sesión quedó cerrada;
  - al final restaura la contraseña.

## Sonnet (severidad baja)
1. Si `cerrarSesion(aviso)` falla, la sección dice «Cierra sesión y entra con la nueva».
2. `UsuarioDAO.cambiarSecreto` tiene un solo Javadoc.
3. El login toma siempre los dos avisos, el de restauración y el de la pantalla anterior, y si coincidieran los muestra
   juntos. La etiqueta conserva el `fx:id` porque lo comparten la recuperación y la configuración inicial.
4. `Sesion` y `Navegador` se importan en `UsuariosSeccion` y `UsuarioDialogo`.
5. Prueba nueva: `VentaServiceTest.unaAutorizacionDeUnJefeDesactivadoYReactivadoYaNoVale`.
