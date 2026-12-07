# Respuesta a la ronda 4 · G2a (verificación)

Los cambios siguen sin commit: `git diff 86e5a75`. La suite completa pasa: 339 pruebas, 1 omitida.

## Sol

1. **[MEDIA] «No se pudo actualizar la caja» pisaba el aviso de que no se pudo salir.** Corregido. En el `AL_VOLVER` de
   la caja, ese mensaje solo se pone si la etiqueta no muestra ya otro aviso. El aviso del cierre rechazado, que
   explica qué hacer, tiene prioridad. El foco se recupera igual.
2. **[MEDIA] `aceptar()` dentro del `try`, y un refresco fallido al cerrar el diálogo impedía la cancelación.**
   Corregido en dos lugares.
   - **`AutorizacionDialogo`:** en las dos rutas, el `try` solo envuelve la emisión (`confirmarComoJefe` o
     `autorizarJefe`). `aceptar(...)` va fuera del `try`, así que un fallo posterior ya no muestra «no se cambió
     nada» en un diálogo cerrado. Lo mismo señaló Sonnet en su nota 1 de la ronda 4.
   - **`CajaController.mostrar`:** en el `alCerrar` de todo diálogo de la caja, `refrescar()` va en un `try`. Si
     falla, muestra «No se pudo actualizar la caja. La venta en pantalla sigue igual.». Después se reactiva la barra,
     el foco vuelve al escaneo y `alAceptar` corre de todos modos; en este caso, cancelar la venta con su `intentar`,
     que muestra sus propios errores.

## Astra (aprobado)

1. **[BAJA] Faltaba revisar `texto` sobre `superficie`.** `ContrasteTest` ahora revisa esa combinación en las ocho
   paletas: la usan la pastilla y la identidad `:sola`.

## Sonnet (aprobado)

1. `aceptar` fuera del `try`: hecho (ver Sol 2).
2. Relleno 0 antes del primer CSS: el layout siguiente lo corrige, y las capturas 14c, 14e y 14f lo confirman.
