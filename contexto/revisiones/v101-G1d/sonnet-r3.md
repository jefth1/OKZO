# Revisión de código · 1.0.1 · G1d · ronda 3 (Claude Sonnet, verificación)

Revisé `Permisos.REVOCACIONES/revocando/siElJefeSigueVigente`, `UsuarioService` (tres revocaciones), `ExcelService.publicarConSesion`,
`RespaldoService.respaldarAhora/crear` y la prueba de concurrencia de `JefeAdministracionTest`. Solo lectura.

## Candados y orden
- Orden único: `REVOCACIONES` (lectura) → `Sesion` (monitor). Verifiqué que nada toma `Sesion` y luego `REVOCACIONES`:
  `Sesion.iniciar/cerrar/siSigueVigente` no llaman a `Permisos` ni a SQLite, y el paso dentro de `siSigueVigente` es solo la
  escritura del archivo. La consulta `exigirJefe()` ocurre antes, dentro de la lectura pero fuera del monitor de `Sesion`:
  «Cerrar sesión» ya no espera consultas.
- Escritura: `revocando` toma el candado de escritura y luego abre su transacción (SQLite). Una publicación en curso solo lee
  (WAL) y escribe un archivo: no necesita el candado de escritura de SQLite, así que no hay ciclo
  «escritor con REVOCACIONES esperando a SQLite» ↔ «publicador con SQLite esperando a REVOCACIONES». Comprobé que en los dos
  llamadores el paso de publicar corre fuera de toda transacción: Excel hace su `enTransaccion` de «Iniciada» antes y la anotación
  después; el respaldo manual copia con `bd.usar` (VACUUM INTO, lectura) y publica después, con `respaldarDesdeLaBase`
  `synchronized` por instancia, que ningún revocador toma.
- Equidad: al ser justo, un lector nuevo espera detrás de un escritor en cola y la revocación espera solo a las publicaciones ya
  en curso. Sin inanición.
- Reentrada: los únicos llamadores de `cambiarPin/cambiarContrasena/cambiarActivo` de usuarios son los diálogos y `UsuariosSeccion`,
  ninguno dentro de una transacción ni de `siElJefeSigueVigente`. Los `cambiarActivo` de Productos/Directorio no son
  revocaciones y no usan el candado. El paso de publicar no invoca revocaciones, así que no hay intento de «subir» de lectura a
  escritura (que en `ReentrantReadWriteLock` sería un bloqueo permanente).
- Si `exigirJefe()` lanza `ValidacionException` (incluida «se cerró la sesión que pidió esto») devuelve false y el llamador cancela y
  anota igual que antes; otros errores (`DatosException`) suben y se anotan como fallidos.

## Hallazgos (todos bajos, no bloquean)
1. `Permisos.revocando`: el Javadoc dice «llamar fuera de toda transacción» pero no se hace cumplir. Si un día alguien lo llama
   dentro de `bd.enTransaccion`, el candado de escritura se tomaría con el candado de SQLite ya tomado y un publicador
   (lector) puede esperar al escritor mientras este espera a SQLite. Sugerencia: en `UsuarioService`, un
   `if (bd.enTransaccionActiva()) throw new IllegalStateException(...)` antes de `revocando`, o un comentario en el
   `UsuarioService` explicando el orden.
2. Si un cambio de contraseña/desactivación se pide desde el hilo de JavaFX mientras una publicación escribe un archivo grande en
   una memoria USB lenta, la interfaz espera lo que tarde esa escritura (antes esperaba «Cerrar sesión»). Es acotado y es el
   precio de la garantía de orden; si molesta, correr `UsuarioService.cambiar…` en `SegundoPlano` desde el diálogo.
3. `JefeAdministracionTest.unCambioDeContrasenaEspera…`: la aserción de espera usa `join(300)` y `isAlive()`, que es verdadera
   también si el hilo se retrasa por otra causa; la prueba no puede fallar en falso, pero tampoco demuestra el bloqueo con total
   rigor. Podría comprobarse además con `getState()` en `WAITING` (el hilo bloqueado en el candado de escritura).

Veredicto: APROBADO
