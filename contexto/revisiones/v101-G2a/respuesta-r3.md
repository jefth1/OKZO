# Respuesta a la ronda 3 · G2a (desde aquí, rondas de verificación)

Los cambios siguen sin commit: `git diff 86e5a75`. La suite completa pasa: 339 pruebas, 1 omitida.

## Sol

1. **[MEDIA] Un fallo técnico al confirmar dejaba el diálogo sin explicación.** Corregido. `AutorizacionDialogo`
   atrapa los `RuntimeException` en las dos rutas, la de confirmar y la de la contraseña:
   - registra el detalle en la consola;
   - muestra `FALLO_TECNICO`: «No se pudo autorizar por un problema técnico; no se cambió nada. Vuelve a intentarlo
     o regresa.»;
   - deja el diálogo abierto. La venta sigue en curso porque no se emitió ninguna autorización.
2. **[MEDIA] Si fallaba el refresco al volver a la caja, no se recuperaba el foco.** Corregido. En el `AL_VOLVER` de la
   caja, `refrescar()` y `actualizarAvisoRespaldo()` van en un `try`. Si fallan, la caja muestra «No se pudo
   actualizar la caja. La venta en pantalla sigue igual.» y después el foco vuelve al escaneo, o al diálogo abierto,
   igual que cuando no falla.

## Astra

1. **[MEDIA] Con el nombre largo en Verano oscuro, la sección quedaba sobre el extremo claro del cielo.** Corregido.
   - Cuando la identidad ocupa sola su fila, `acomodar` le activa la pseudoclase `:sola`. Con ella, la identidad
     lleva fondo de superficie y texto `-okzo-texto`, la misma combinación que la pastilla, que ya cubre
     `ContrasteTest`.
   - El relleno es el mismo con o sin fondo, así que el ancho calculado no cambia al activarlo.
   - Captura nueva: `14f-jefe-barra-nombre-largo-verano-oscuro`. La prueba comprueba la pseudoclase y `sinRecortes`.
   - Con «OKZO» la barra no cambia (14a, 14c).
