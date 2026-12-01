# Respuesta de Opus · modulo1 · ronda 2

Pruebas: 40 de 40 pasan (`mvn clean test`). Capturas actualizadas en `target/capturas/`.

**Dato importante:** existe una base real (`~/.okzo/okzo.db`, esquema V1) con un jefe y un cajero.
La actualización V1 → V2 se prueba ahora con datos (`MigracionesTest.unaTiendaEnV1SeActualizaAV2SinPerderSusUsuarios`).

## Astra
| # | Corrección |
|---|------------|
| 1 | Nuevo color `contorno` en `Paleta` (única fuente): igual al primario salvo Verano claro (`#B85A0F`, 4.66:1). Lo usan selección, hover, campo enfocado y puntos del PIN. Campos enfocados con el mismo anillo exterior que los botones. `ContrasteTest` verifica indicadores ≥ 3:1 (contorno vs superficie, superficie-2 y fondo; anillo vs fondo). |
| 2 | Errores por tarjeta (`mensajeTienda`, `mensajeJefe`, `mensajeCajero`): se valida cada tarjeta antes de enviar, se enfoca el campo y se desplaza la vista hasta él (`Controles.desplazarHasta`). |
| 3 | Indicación permanente "Usa al menos 8 caracteres." bajo los campos; el campo dice solo "Contraseña". El mensaje de exceso explica que los acentos cuentan doble. |
| 4 | Miniaturas recortadas con esquinas redondeadas (`EscenaOcaso.setRadioEsquinas`, sigue al tamaño de letra) y `tarjeta-estacion` con relleno de 0.25em: el borde de selección queda visible por fuera. |

## Sol
| # | Corrección |
|---|------------|
| 1 | `Permisos.exigirJefe()` ya no recibe actor: lo toma de `Sesion` y lo relee de la BD **dentro** de la transacción del alta. `UsuarioService.crearCajero/crearJefe` sin parámetro de actor. Prueba: sesión de cajera no puede dar altas aunque exista un jefe activo. |
| 2 | `AuthService` recibe `ConexionBD`: cada fallo (leer, sumar, bloquear y bitácora) va en una transacción IMMEDIATE (serializada entre ventanas). El rechazo se lanza después de confirmar. |
| 3 | **Corregido de otra forma:** el límite de 72 bytes se aplica solo al **crear** contraseñas; `Secretos.coincide` ya no rechaza secretos largos al verificar. Así una contraseña larga registrada antes nunca deja fuera al jefe (prueba `elLimiteDe72BytesSeAplicaAlCrearNoAlVerificar`). Rechazarlo al verificar no aportaba seguridad. |
| 4 | `Dinero.aCentavos`: la coma solo como separador de miles bien formado; "12,50", "1,2,3", "1,23" se rechazan; desbordamiento → `IllegalArgumentException`. Probado. |
| 5 | Igual que Astra 2. |
| Choque | Contrato documentado (`02-arquitectura.md` regla 7) y forzado: `autorizarJefe` lanza `IllegalStateException` si se llama dentro de una transacción (probado). La operación guarda en su bitácora el id del jefe autorizante. |

## Sonnet
| # | Corrección |
|---|------------|
| 1 | Igual que Sol 4. |
| 2 | Igual que Sol 2. |
| 3 | Documentado en el Javadoc de `autorizarJefe` como consecuencia aceptada; cada fallo se registra (`AUTORIZACION_FALLIDA`, con el usuario de la sesión). Probado. |
| 4 | `Migraciones.aplicarHasta` (de paquete, solo pruebas) + prueba V1 → V2 con usuarios. |
| 5 | Decidido y documentado (regla 8): fechas en hora local de la tienda. `bitacora.fecha` usa `datetime('now','localtime')` (V2 aún no se publica, por eso se ajustó en el mismo script). |
