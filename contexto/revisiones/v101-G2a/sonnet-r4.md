# G2a · Revisión de código · Sonnet · ronda 4 (verificación)

Alcance: `respuesta-r3.md` (lectura; sin Maven ni cambios).

## Verificación

- **`AutorizacionDialogo` / FALLO_TECNICO**: las dos rutas (confirmar como jefe y contraseña) atrapan `RuntimeException`,
  registran en consola, muestran el mensaje y dejan el diálogo abierto; la de contraseña la borra antes de validar y
  devuelve el foco al campo. `ValidacionException` se atrapa antes, así que el orden de los `catch` es correcto.
- **`AL_VOLVER` de la caja**: `refrescar()` y `actualizarAvisoRespaldo()` en un `try`; el aviso sale y el foco se
  recupera después en ambos casos (escaneo o diálogo activo). Correcto.
- **Pseudoclase `:sola`**: `SOLA` está definida y se activa con `!caben`; el relleno de la identidad ahora es constante
  en el CSS (con y sin fondo) y `acomodar` lo suma (`ocupa`) a la identidad, así que activar la pseudoclase no cambia
  ninguna medida de la decisión: sigue sin oscilar. La regla `.identidad-barra:sola .label` tiene más especificidad
  que `.barra-superior .label`, por lo que el texto usa `-okzo-texto` sobre `-okzo-superficie` (la combinación de la
  pastilla). La prueba 14f comprueba la pseudoclase y `sinRecortes`.

## Hallazgos

1. **[BAJA, sin acción requerida] `aceptar(...)` está dentro del `try`** (AutorizacionDialogo, ambas rutas): si la
   continuación que recibe la autorización (`alAceptar`) lanzara un `RuntimeException`, ya con el diálogo cerrado y la
   autorización emitida, se atrapa y se "muestra" FALLO_TECNICO («no se cambió nada») en un diálogo que ya no se ve;
   queda solo el `printStackTrace`. Los llamadores lanzan trabajo en segundo plano, así que es improbable. Si se
   quiere afinar: obtener la autorización dentro del `try` y llamar `aceptar` fuera.
2. **[BAJA, sin acción requerida]** Antes del primer CSS el relleno medido es 0; el siguiente cambio de ancho
   (listener de `acciones`/`raiz`) lo corrige. La prueba con dos pasadas lo cubre.

Ninguno bloquea.

Veredicto: APROBADO
