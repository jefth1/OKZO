# Revisión de código · 1.0.1 · G1c · ronda 1 (Claude Sonnet)

Alcance leído: `RestauracionService`, `Restauracion`, `Arranque`, `PuestaEnMarcha`, V9, `siguienteFolio`, `RespaldoService.antesDeRestaurar`,
`RestaurarRespaldoController`, `RestauracionServiceTest`. No encontré bugs que pierdan datos ni repitan folios; la lógica de
folios, la autenticación (jefe en sesión vs. jefe de la copia) y la secuencia de instalación son correctas. Hallazgos:

## 1. (media) Doble envío de «Restaurar» con Enter en la contraseña
`RestaurarRespaldoController.java:137` (`contrasena.setOnAction(e -> restaurar())`) y `:284-289` (`ocupado` no deshabilita
`contrasena`, `nombreJefe` ni `nombreTienda`).
Escenario: el jefe escribe la contraseña y pulsa Enter dos veces (o Enter y clic antes de que responda). `restaurar()` no revisa
si ya hay un trabajo en curso, así que corren dos `confirmarComoJefe` a la vez: dos autenticaciones, dos respaldos
`antes-de-restaurar` y dos `ajustar`/`fijarPendiente` sobre el mismo temporal. El segundo `Files.move(temporal, ...)` falla
(el temporal ya se movió) y su callback de error muestra «No se pudo dejar listo el respaldo… La base actual no cambió» y
limpia la contraseña, aunque el primero sí dejó la restauración pendiente. Mensaje falso y estado confuso.
Corrección: al inicio de `restaurar()` salir si `restaurar.isDisable()` (o un booleano `trabajando`), y/o deshabilitar también
los campos en `ocupado`.

## 2. (media) Temporales de una preparación no confirmada nunca se limpian
`RestauracionService.java:156` (`.okzo-restauracion-<uuid>.tmp`) y `Restauracion.java:55` (`.restauracion-pendiente.tmp`);
`Restauracion.instalarSiHay` (`:74-80`) solo borra `restauracion-pendiente.db` sin marca.
Escenario: el jefe llega al paso 2 (copia ya preparada, copia completa de la base con hashes) y cierra la ventana con la X, se
va la luz, o la sesión expira y el login reemplaza la pantalla sin llamar a `descartar` (`preparada` queda sin descartar). El
archivo `.okzo-restauracion-*.tmp` queda para siempre junto a la base (nada lo busca; está oculto, así que «se puede borrar a
mano» no es realista). Cada intento deja uno; además un corte dentro de `fijarPendiente` deja `.restauracion-pendiente.tmp`.
Son datos de la tienda (con hashes) acumulándose.
Corrección: en `instalarSiHay` (corre con el candado tomado, así que ningún otro OKZO prepara en ese momento) borrar
`.okzo-restauracion-*.tmp` y `.restauracion-pendiente.tmp` de la carpeta de la base (`Files.newDirectoryStream(carpeta,
".okzo-restauracion-*.tmp")`), y agregar una prueba («un temporal de una preparación no confirmada se borra al arrancar»).

## 3. (media) Un fallo al instalar impide arrancar para siempre
`Restauracion.java:84-87` (verificación → `IOException`) y `:97-98` (`anotar` / `Files.delete(marca)` tras mover);
`PuestaEnMarcha.java:61-66`.
Escenario A: la copia pendiente existe con marca pero no pasa la verificación (disco dañado, archivo tocado). Cada arranque
lanza `IOException` y muestra «No se pudieron preparar los datos de OKZO… espacio libre», que no es la causa y no tiene salida:
OKZO no vuelve a abrir aunque la base vigente esté sana.
Escenario B: la copia ya se movió a su lugar pero `restauraciones.log` no se puede escribir (sin permiso, disco lleno): `anotar`
lanza, la marca queda, y en cada arranque pasa lo mismo aunque la restauración ya está instalada.
Corrección: A) si la copia no pasa la verificación, apartarla (renombrar a `restauracion-pendiente.descartada-<fecha>.db`),
quitar la marca, anotar y seguir con la base vigente, avisando en el login (la base vigente no se tocó). B) tras mover la
copia, un fallo de `anotar` no debe bloquear: quitar la marca primero o capturar la excepción de `anotar`. Ajustar la prueba
`unaCopiaPendienteDanadaNoSeInstalaYNoTocaLaBase` (hoy exige la excepción).

## 4. (baja) La bitácora de la base actual dice «OKZO se cierra» antes de saber que quedó pendiente
`RestauracionService.java:238-240` (`confirmarComoJefe`): `bitacora.registrar(... "Preparada: ...")` va antes de `fijar(p, detalle)`.
Si `fijar` falla (disco lleno al mover), el jefe ve el error y la base actual ya dice «Preparada… OKZO se cierra para
instalarla». Además un reintento repite `ajustar` sobre el temporal (segunda línea `RESTAURACION` en la copia).
Corrección: registrar después de `fijar`, y hacer `ajustar` idempotente o descartar el temporal si `fijar` falla.

## 5. (baja) `fijarPendiente` deja una ventana donde una marca vieja apunta a una copia nueva
`Restauracion.java:50-59`. Si ya hubiera una marca previa y se confirma otra, un corte entre mover la copia nueva y publicar la
marca nueva instala la copia correcta con el detalle del registro equivocado (solo afecta el texto de `restauraciones.log`).
Opcional: borrar la marca vieja antes de mover la copia (sin marca la copia se trata como «cortada» y se borra: es seguro).

## 6. (baja) Número mágico y duplicación
`RestauracionService.java:176` (`info.version() < 9`): usar una constante con nombre (`VERSION_CON_IDENTIFICADOR = 9`) con
comentario del porqué. `numero(c, "SELECT COALESCE(MAX(folio), 0) FROM ventas")` aparece dos veces (`:222` y `:371`): extraer.

## 7. (baja) Pruebas faltantes
`RestauracionServiceTest` cubre bien el camino feliz, otra tienda, versión anterior, jefe de la copia, marca/copia cortada y
dañada. Falta: (a) `fijar` fallando / doble confirmación (hallazgos 1 y 4); (b) temporal huérfano (2); (c) arranque con copia
pendiente dañada que no bloquea (3); (d) `folioMinimo` como unidad con `folio_minimo` de la copia mayor que su último folio
(el `Math.max` de `ultimoCopia`) y vigente con folios mayores; (e) instalar sin base y con un `-wal` suelto (`apartarSueltos`
no tiene prueba); (f) nombre del jefe de la copia con mayúsculas/espacios distintos.

## Verificado sin hallazgo
- Folios: `siguienteFolio` toma el mayor entre `MAX(folio)+1` y `folio_minimo`; `folioMinimo()` cubre vigente y serie nueva;
  V9 con CHECK >= 1; `ajustar` escribe identificador, mínimo y constancia en una sola transacción.
- Conexiones: `ConexionBD.usar/enTransaccion/enLectura` cierran con try-with-resources; `dejarSinDiario` corre con todas las
  conexiones cerradas (válido también en Windows). `copiar` usa `VACUUM INTO` en conexión de solo lectura con destino ya 600.
- Autenticación: `confirmarComoJefe` usa `AuthService.autenticar` (cuenta intentos) con el jefe de la sesión; `Secretos.coincide`
  tolera hash nulo; `usuarios.nombre` es `UNIQUE COLLATE NOCASE`, sin colisión de claves en `jefes`.
- Hilos: preparar y confirmar corren en `SegundoPlano`; la UI solo se toca en los callbacks; `Permisos.enSesion` liga el hilo.
- Instalación: apartar (copia, sincroniza, borra) → mover → sincronizar → anotar → quitar marca es reanudable en cada punto.

Veredicto: CAMBIOS REQUERIDOS
