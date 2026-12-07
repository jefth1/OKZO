# G2b · Revisión de código · Sonnet · ronda 2 (verificación)

Alcance: `respuesta-r1.md` (lectura; sin Maven ni cambios).

## Verificación

- **`ConfirmacionDialogo.alCorregir / confirmar / alCerrarPropio`**: `confirmar()` marca `aceptado` antes de `aceptar`,
  así que `alCerrarPropio` (que `Dialogo.cerrar` corre una sola vez, protegido por `capas != null`) solo ejecuta
  `alCorregir` cuando se cierra por «Corregir», Enter sobre él o Esc. El orden en `cerrar()` es: capa fuera, capas de
  abajo rehabilitadas, `alCerrarPropio`, `alCerrar`, y al final el `runLater` que reenfoca al de abajo. Por eso
  `corregirUltimoPago` corre con el cobro ya habilitado y su `runLater` (foco y `selectAll` en «Monto») queda antes del
  reenfoque del diálogo de abajo, que luego es un no-op. Correcto.
- **`CobroDialogo.corregirUltimoPago`**: quita el último pago, que es siempre el que causó el cambio (con el total
  cubierto `agregar` ya no admite más pagos, y tarjeta/transferencia no pueden pasarse del restante). Reselecciona el
  método por `userData` (el listener solo reprepara la referencia y la ayuda), llama `actualizar()` y después escribe
  el monto («1000.00», formato aceptado por `Dinero.aCentavos`) y la ayuda propia, que gana sobre la del listener
  porque se asigna al final. Los demás pagos se conservan. Con `pagos` vacío retorna.
- **Texto con el efectivo recibido**: suma solo los pagos en efectivo; correcto para pagos combinados.
- **Ayuda de Enter con cambio grande**: la rama `completo && cambio > CAMBIO_GRANDE` va antes de la genérica; coincide
  con lo que hace Enter (`finalizar` pide confirmar). Los demás casos no cambian.
- **`catch (RuntimeException)`**: en `CobroDialogo.cobrar` y `CorteDialogo.confirmado` registran en consola y muestran un
  mensaje de fallo técnico que explica el estado («no se registró», «sigue abierto»); el diálogo queda abierto. Orden de
  los `catch` correcto.
- **`CorteDialogo.cargar / leerCifras`**: se borran cifras y diferencia antes de leer y `resumen` se asigna solo al
  final, con todas las filas a la vista; si la lectura falla, `resumen == null` y `cerrarTurno` reintenta la carga en
  vez de confirmar contra cifras viejas. Tras `CorteDesactualizadoException` el aviso solo sale si la recarga funcionó.
  `leerCifras` empieza con `limpiarError`, así que un error previo no se queda tras una recarga buena.
- **Pruebas 15b y 15c**: 15b comprueba Enter en «Corregir» (2 capas, monto «1000.00», ayuda de pago quitado); 15c cubre
  Esc, reescribir 600, la segunda confirmación y «Dar el cambio» con el aviso «Cambio $570.50» y sin pausadas. Cierran
  los huecos que anoté en r1.

## Hallazgos

1. **[BAJA, sin acción requerida] `aceptar(...)` sigue dentro del `try` en `CobroDialogo.cobrar` y `CorteDialogo.confirmado`,**
   ahora con el `catch (RuntimeException)`. Si la continuación de la pantalla (`alAceptar`, ya con el diálogo cerrado y
   la venta o el corte hechos) lanzara, se mostraría «la venta no se registró» / «sigue abierto» en un diálogo que ya no
   se ve; queda solo la traza en consola, igual que antes. Es el mismo patrón que en G2a se corrigió separando la emisión
   de `aceptar`. Si se quiere uniformar: `VentaCobrada v = ...cobrar(...)` y `Turno t = ...cerrar(...)` dentro del `try`,
   y `aceptar(v)` / `aceptar(t)` fuera.
2. **[INFO]** Si el cobro se cierra por otra vía mientras la confirmación sigue abierta (p. ej. cierre de ventana),
   `alCorregir` correría sobre un cobro ya sin capa; solo modifica sus propios controles, así que es inocuo.

Ninguno bloquea.

Veredicto: APROBADO
