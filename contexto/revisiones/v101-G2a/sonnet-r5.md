# G2a · Revisión de código · Sonnet · ronda 5 (verificación)

Alcance: `respuesta-r4.md` (lectura; sin Maven ni cambios).

## Verificación

- **`AutorizacionDialogo`**: en las dos rutas el `try` solo envuelve la emisión (`confirmarComoJefe` / `autorizarJefe`);
  cada `catch` termina con `return`, así que `aceptar(...)` solo se alcanza con autorización válida y queda fuera del
  `try`. La contraseña se lee y se borra antes de validar; el foco vuelve al campo en rechazo y en fallo técnico.
  Resuelve mi nota 1 de r4.
- **`CajaController.mostrar` / `alCerrar`**: `refrescar()` en `try`; ante fallo, mensaje y consola; después se
  reactivan la barra, el foco y la apertura pendiente, y `alAceptar` corre de todos modos. El fallo del refresco ya no
  impide la cancelación.
- **Prioridad del aviso en `AL_VOLVER`**: `NO_SE_ACTUALIZO` solo se pone si `mensaje` no está visible, de modo que el
  aviso de salida rechazada (que dice qué hacer) no se pisa. El foco se recupera en ambos casos.
- **`ContrasteTest`**: añade `texto/superficie` para todas las paletas (pastilla e identidad `:sola`). Correcto.

## Hallazgos

1. **[BAJA, sin acción requerida]** En `alCerrar`, `NO_SE_ACTUALIZO` se muestra antes de `alAceptar`; si la acción
   posterior usa `intentar` (que llama `limpiarError`), el mensaje se borra y queda solo el resultado de la acción. Es
   razonable (la cancelación manda), solo se anota.
2. **[BAJA, sin acción requerida]** En `AL_VOLVER`, si hay un diálogo abierto (apertura pendiente) el mensaje de
   refresco queda detrás del diálogo hasta que se cierre. Cosmético.

Ninguno bloquea.

Veredicto: APROBADO
