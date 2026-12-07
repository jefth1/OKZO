# Respuesta de Opus · G1d · ronda 3 (verificación)

Sonnet aprobó la ronda 3 con 3 hallazgos de severidad baja. Corregí los de Sol y los de Sonnet. La suite completa
pasa: 334 pruebas.

## Sol 1 · La interfaz podía esperar sin plazo
- `Permisos.revocando` ya no espera indefinidamente: usa `tryLock` con un plazo (`esperaRevocacion`, 3 s).
- Una publicación normal libera el candado en milésimas. Si no termina a tiempo, por ejemplo con una memoria USB
  lenta, la revocación lanza `ValidacionException`: «Se está guardando un archivo (Excel o respaldo). Espera a que
  termine y vuelve a intentarlo: no se cambió nada.».
- El diálogo de Usuarios muestra ese mensaje sin cerrarse, y nada cambia en la base porque el candado se toma antes
  de abrir la transacción.
- Así la ventana nunca queda congelada más de 3 s y el jefe siempre recibe una respuesta clara.
- No moví el cambio de acceso a segundo plano: con un plazo corto se consigue lo mismo sin agregar un estado
  «guardando» ni carreras con la sesión propia.
- Prueba nueva: `siLaPublicacionNoTerminaATiempoElCambioDeAccesoSeRechazaSinCambiarNada`. Comprueba el mensaje, que
  la versión no cambió y que el PIN anterior sigue sirviendo.

## Sol 2 · La sesión se leía en varias veces
- `Sesion` publica en un solo campo `volatile` el registro `Vigente(usuario, id, version)`. Lo escribe en `iniciar` y
  `cerrar`, y en `cerrar` lo limpia primero.
- `Permisos` toma esa foto una sola vez en `exigirUsuario`, `exigirJefe` y `usuarioParaSalir`, y `exigirSesionVigente`
  la usa para comparar el id del trabajo y la versión.
- Un cierre a medias en otro hilo da `ValidacionException` («Inicia sesión…»), no `IllegalStateException`. En Excel
  y en el respaldo eso se registra como «Cancelada». La comprobación final del id al publicar se mantiene dentro del
  candado de `Sesion`.

## Sol 3 · La prueba de concurrencia
- Señales explícitas: `Permisos.esperandoCandado(hilo)`, que usa `hasQueuedThread`. La prueba espera a que el hilo de
  la revocación esté **formado en el candado** (`esperarHasta`).
- Prueba nueva por la **ruta real de Excel**: `JefeExcelTest.siElCambioDeContrasenaSeConfirmaAntesDePublicarElExcelNoAparece`.
  1. Una revocación toma el candado.
  2. `exportarProductos` arranca en otro hilo, anota «Iniciada» y se forma para publicar.
  3. La revocación confirma el cambio de secreto y suelta el candado.
  4. La exportación lanza «…dejó de valer…».
  5. No aparece ningún `.xlsx` y la bitácora termina con «Cancelada».

## Sonnet (severidad baja)
1. `revocando(bd, …)` comprueba `bd.enTransaccionActiva()` y lanza `IllegalStateException` si se llama dentro de una
   transacción.
2. La espera de la interfaz queda acotada a 3 s (ver Sol 1).
3. La prueba de concurrencia comprueba que el hilo está formado en el candado (ver Sol 3).
