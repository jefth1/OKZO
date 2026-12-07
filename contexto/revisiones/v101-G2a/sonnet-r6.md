# G2a · Revisión de código · Sonnet · ronda 6 (verificación)

Alcance: el cambio de `respuesta-r5.md` en `CajaController.intentar` (lectura; sin Maven ni cambios).

## Verificación

- **Orden de los `catch`**: `SinTurnoException` y `ValidacionException` primero, `RuntimeException` al final; los
  rechazos esperados no cambian de comportamiento. El fallo técnico registra el detalle en consola y muestra
  `FALLO_TECNICO` (con `error`, que devuelve el foco al escaneo).
- **`refrescar()` protegido**: el `try` propio solo pone `NO_SE_ACTUALIZO` si `mensaje` no está visible. Como
  `limpiarError()` corre al inicio de `intentar`, un aviso visible es siempre el de la operación en curso: conserva
  prioridad. Con la operación exitosa y el refresco fallido, sí se avisa.
- **Llamadores (los siete)**: arranque (`initialize`, recuperar reanudadas), `escanear`, búsqueda, `quitar`,
  nota/pausar, reanudar y cancelar. Ninguno usa el valor devuelto (todos son sentencias) y ninguno tiene un `catch`
  fuera que esperara un `RuntimeException`. `reanudar` relanza `ValidacionException` desde dentro de la acción, que
  `intentar` sigue atrapando igual. En `initialize`, un fallo al recuperar reanudadas antes abortaba la carga de la
  vista; ahora se avisa y la caja abre (mejora). `alSalir` y `mostrar/alCerrar` tienen su propio manejo y no pasan por
  `intentar`.

## Hallazgos

1. **[BAJA, sin acción requerida]** `quitar()` llama a `refrescar()` y `enfocarEscaneo()` después de `intentar`, que ya
   refresca; el `refrescar()` de `quitar` queda fuera de todo `try` y, si fallara, el `RuntimeException` sí se
   propagaría. Es redundante: se puede quitar esa línea.
2. **[BAJA, sin acción requerida]** En `reanudar`, si la venta actual se pausó y luego `reanudar` falla con un error
   técnico (no de validación), no se escribe «Tu venta anterior quedó en pausa»; el mensaje genérico manda a
   «revisar la venta en pantalla» y el refresco muestra el estado real. Aceptable.

Ninguno bloquea.

Veredicto: APROBADO
