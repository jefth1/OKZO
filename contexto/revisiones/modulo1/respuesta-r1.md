# Respuesta de Opus · modulo1 · ronda 1

Se corrigieron **todos** los hallazgos de los tres revisores. Pruebas: 37 de 37 pasan (`mvn clean test`),
antes eran 18. Capturas nuevas en `target/capturas/` (incluye `6-asistente-1000x640-letra-20-tactil`).

## Astra (UI)
| # | Corrección |
|---|------------|
| 1 | El nombre del usuario en la barra va en `.pastilla` (fondo superficie, texto `texto`). El texto directo solo queda a la izquierda (cielo-1/2), con contraste ≥ 4.5 verificado en `ContrasteTest`. |
| 2 | Foco = anillo exterior color texto separado 4 px (`base.css`, reglas `:focused`), distinto del borde primario de selección; también visible sobre `.primario`. |
| 3 | Errores del alta de cajero en `mensajeCajero`, justo debajo de su fila (`configuracion-inicial.fxml`). |
| 4 | Márgenes, separaciones, anchos y la lista pasaron a clases CSS en `em` (`pagina`, `grupo`, `fila`, `opciones`, `rejilla-opciones`, `zona-estrecha`, `columna-formulario`, `panel-paisaje`, `lista-corta`). Miniaturas con `.miniatura-estacion` (14em × 7.3em). Nueva prueba a 1000 × 640, letra 20 px, táctil. |
| 5 | Colores de estado en `Estacion.estados(modo)` y del paisaje en `Paleta.detalle/brillo`; `GestorTema` y `EscenaOcaso` ya no tienen hexadecimales. |
| 6 | PIN con 4 posiciones (`puntos-pin`/`punto-pin`) que se rellenan; el campo real es invisible y recibe el teclado; anillo cuando tiene el foco. |

## Sol (UX y seguridad)
| # | Corrección |
|---|------------|
| 1 | `UsuarioService.crearCajero/crearJefe(Usuario actor, …)` exigen `Permisos.exigirJefe(actor)` (relee de la BD). El alta sin sesión es de paquete y solo la usa `ConfiguracionService`. Prueba incluida, también con un `Usuario` "disfrazado". |
| 2 | `ConexionBD` usa transacciones IMMEDIATE (candado de escritura al empezar) y espera de 5 s; la comprobación "no hay jefe" se hace **dentro** de la transacción. |
| 3 | Bloqueo persistente: columnas `intentos_fallidos` y `bloqueado_hasta` (migración V2). Prueba "elBloqueoSobreviveAReiniciarLaApp". |
| 4 | Límite de 72 bytes UTF-8 al crear y al verificar (`Secretos`); contraseña en blanco rechazada; el formulario indica "8 a 72 caracteres". |
| 5 | `DatosException` con mensaje genérico; el manejador global muestra un texto en español sin detalles (solo `ValidacionException` se muestra tal cual) y manda el detalle a la consola. |
| 6 | Login y asistente escuchan `selectedToggleProperty()` (las flechas ya actualizan la cuenta y la opción). |
| 7 | "Entrar" del teclado deshabilitado con menos de 4 dígitos; el servicio rechaza un PIN mal formado **sin** contar intento. |
| 8 | "Terminar configuración" avisa si hay un cajero escrito sin agregar y devuelve el foco. |
| 9 | Asistente con "Cancelar"/Esc: en edición vuelve al **mismo** panel (no se recarga, prueba incluida) con la apariencia guardada; la primera vez vuelve al inicio de sesión. |
| 10 | Bitácora (`bitacora`, migración V2): configuración inicial, altas de usuarios y bloqueos, en la misma transacción y sin credenciales (prueba verifica que no aparecen). |
| Choque | `AuthService.autorizarJefe(contrasena)`: contraseña de cualquier jefe activo, comparte el bloqueo; probado. |

## Sonnet (código)
| # | Corrección |
|---|------------|
| 1 | Igual que Sol 5. |
| 2 | Igual que Sol 9 (panel conservado: `Navegador.abrirApariencia/volverDeApariencia`). |
| 3 | `autorizarJefe`, `Permisos`, `listarJefesActivos`, bitácora. Cambiar secreto, desactivar y "no desactivar al último jefe" se implementan en la sección D (Usuarios), ya descrito en `05-modulos.md`. |
| 4 | Igual que Sol 7. |
| 5 | Mensaje redondeado hacia arriba (29.2 s → "30"); Javadoc indica uso en el hilo de JavaFX. |
| 6 | Igual que Sol 4. |
| 7 | `AparienciaDAOSQLite.leer(...)` usa la opción predeterminada si el texto ya no existe; probado. |
| 8 | `Dinero` creado (formato, `aCentavos`, `importePorPeso` con HALF_UP) con pruebas; la vista previa usa `Dinero.formato`. |
| 9 | Pruebas nuevas: `MigracionesTest` (idempotencia y versión), reinicio de contador, bloqueos independientes, mensaje del jefe, PIN no numérico, `SecretosYPermisosTest`, `ContrasteTest`, `DineroTest`, pantalla chica y conservación del panel. La división de scripts por `;` queda documentada en V2 ("no usar ese carácter dentro de textos"). |

Nota: `CapturasDemoTest` era una prueba temporal ya borrada; aparecía por una clase compilada vieja en `target/` (`mvn clean` la elimina).
