# Respuesta de Opus · modulo1 · ronda 3

Pruebas: 43 de 43 pasan (`mvn clean test`). Capturas nuevas: `1b-configuracion-nombre-repetido`,
`1c-configuracion-ya-configurada`.

La ronda 4 es **de verificación** (ver `06-flujo-revision.md` paso 5): confirmar que lo de abajo quedó
bien y que no hay errores nuevos.

## Astra
| # | Corrección |
|---|------------|
| 1 | El controlador valida que ningún cajero se llame igual que el jefe y lo señala en `mensajeCajero` (selecciona al cajero en la lista, enfoca y desplaza). Los demás rechazos del servicio usan `Controles.mostrarMensaje(mensaje, …)` y la vista se desplaza hasta el aviso, que está junto al botón. Prueba de vista para ambos casos (`VistasTest.configuracionInicialMuestraLosAvisosAlTerminar`). |
| 2 | Paneles con la clase `grupo` (em) en lugar de `spacing="10"`. |

## Sol
| # | Corrección |
|---|------------|
| 1 | `AuthService.autenticar` y `autorizarJefe` deciden **todo** dentro de una sola transacción IMMEDIATE: comprobar bloqueo vigente → verificar → registrar éxito o fallo (y bitácora). Ninguna rama escribe sin haber comprobado el bloqueo en la misma transacción; el rechazo se lanza después del commit (`record Decision`). Prueba de concurrencia: dos instancias sobre el mismo archivo fallando a la vez dejan el bloqueo vigente (`dosVentanasALaVezNoPuedenBorrarUnBloqueo`). |
| 2 | Igual que Astra 1. |
| 3 | `BitacoraDAOSQLite.ultimos` consulta `wasNull()` justo después de `usuario_id`. La prueba de configuración verifica que los eventos sin sesión se leen con actor nulo. |
| Choque | `requiereConfiguracionInicial()` ahora exige tienda **nueva**: sin fila de tienda y sin jefes registrados (activos o no). Una tienda configurada sin jefes activos ya no reabre el alta (`unaTiendaConfiguradaSinJefesActivosNoVuelveALaConfiguracionInicial`). Impedir desactivar al último jefe sigue en la sección D (`05-modulos.md`). Se eliminó `existeAdministrador()`, que quedó sin uso. |

## Sonnet
| # | Corrección |
|---|------------|
| 1 | Igual que Astra 1 (con prueba). |
| 2 | Javadoc de `Sesion`: solo desde el hilo de JavaFX; el trabajo en segundo plano toma los datos antes de lanzarse. `Permisos` ya lo indica al leer de `Sesion`. |
| 3 | Resuelto de paso: el acceso correcto también se guarda dentro de la transacción de la decisión. |
