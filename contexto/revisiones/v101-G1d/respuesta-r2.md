# Respuesta de Opus · G1d · ronda 2

Astra y Sonnet aprobaron; Sonnet dejó 3 hallazgos de severidad baja. Corregí lo de Sol y lo de Sonnet. La suite
completa pasa: 332 pruebas.

## Sol 1 · Ordenar la revocación con la publicación
- Nuevo `Permisos.REVOCACIONES`, un `ReentrantReadWriteLock` justo, es decir, en orden de llegada.
- `UsuarioService.cambiarPin`, `cambiarContrasena` y `cambiarActivo`, las tres operaciones que suben
  `version_sesion`, confirman su transacción dentro de `Permisos.revocando(...)`, del lado de escritura. El candado se
  toma antes de abrir la transacción.
- `Permisos.siElJefeSigueVigente(paso)`, del lado de lectura, relee al jefe con `exigirJefe()` (activo, jefe y misma
  versión) y, si sigue vigente, corre el paso de publicar.
- Resultado: o el archivo aparece antes de que la revocación se confirme, o la publicación ve la revocación ya
  confirmada y no publica. Ya no hay ventana.
- Lo usan `ExcelService.publicarConSesion` y `RespaldoService.respaldarAhora`. Este último tenía el mismo patrón desde
  G1b y se alinea aquí.
- **Prueba nueva:** `JefeAdministracionTest.unCambioDeContrasenaEsperaALaPublicacionEnCursoYDespuesYaNoSePublica`.
  Comprueba tres cosas:
  - con una publicación en curso, el cambio de contraseña lanzado en otro hilo sigue esperando y la versión no ha
    cambiado;
  - al terminar la publicación, el cambio se confirma;
  - la siguiente publicación de esa sesión devuelve false sin correr el paso.

## Sol 2 · «Cerrar sesión» esperaba consultas a SQLite
- Las consultas (`exigirJefe`) se hacen en `siElJefeSigueVigente`, **fuera** del candado de `Sesion`.
- `Sesion.siSigueVigente`, el candado que toma «Cerrar sesión» desde el hilo de la interfaz, vuelve a envolver solo la
  escritura del archivo. Es una sola operación en disco, como pide E2.
- **Orden de los candados:** siempre `REVOCACIONES` (lectura) primero y `Sesion` después. Nadie toma `Sesion` y luego
  `REVOCACIONES`.
- **Sin bloqueo mutuo:**
  - una revocación toma el candado de escritura antes de su transacción;
  - la lectura de la publicación no espera al escritor en WAL;
  - el hilo de la interfaz que cambia la contraseña espera, como mucho, a la publicación que ya estaba en curso.

## Sol 3 · El futuro de la captura se completaba antes de tiempo
La prueba de la X guarda la imagen en una variable local y completa el futuro **después** de verificar el segundo
intento de cierre. Las ventas en pausa se consultan después de recibir ese resultado.

## Sonnet (severidad baja)
1. La limpieza de la prueba de la X va en el `finally`: reabre el turno, cancela cualquier venta «Pausada al salir» y
   cierra la sesión, aunque una aserción falle.
2. La prueba de contraseña solo restaura la contraseña si de verdad se guardó (`cambiada`, cuando la sesión se cerró).
   Así no tapa el fallo original ni suma intentos fallidos.
3. `LoginController` usa `import` para `PuestaEnMarcha`, `Navegador`, `List` y `ArrayList`.
