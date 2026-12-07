# Respuesta a la ronda 2 de Astra y Sol · G2c

Las correcciones están en el commit «G2c/G2d: correcciones de la revisión r2» (el último de la rama). Para G2c,
revisa `git show HEAD -- src/main/java/com/pos/modulos/trabajador/CajaController.java src/main/java/com/pos/core/service/VentaService.java`.
La suite completa pasa: 360 pruebas.

## Astra 1 y Sol 2 · [MEDIA] Corregir → F12 → Quitar perdía el aviso de precio

Corregido. F12 conserva la revisión completa del catálogo y le pasa al diálogo los precios cambiados de lo que se
queda. El aviso final dice qué se quitó y repite los precios. Como esa revisión compara con el catálogo y ya no solo
con la pausa, el texto ahora dice «Cambió el precio en el catálogo: Leche entera 1 L de $29.50 a $31.00.».

Prueba nueva en `VistasTest.alReanudar…`, con la captura `16a3-reanudar-corregir-y-cobrar`: Corregir → Cobrar →
Quitar del ticket. Comprueba que el aviso menciona el refresco quitado y los dos precios de la leche.

## Sol 1 · [MEDIA] La cantidad al volver a agregar

Corregido: «para cobrar el nuevo, agrégalo otra vez **con la misma cantidad (F3)** y después quita el renglón
anterior.».

## Sol 3 · [MEDIA] Si fallaba la revisión del catálogo, F12 abría el cobro

Corregido. Ahora F12 deja el ticket en Caja y dice «No se pudo revisar el ticket antes de cobrar. Presiona F12 otra
vez; si sigue, reinicia la aplicación.». El detalle técnico va a la consola.

## Sonnet r3 · [BAJA] Una conexión por renglón

Corregido: `revisarCatalogo(Ticket)` corre en `bd.enLectura`, con una sola conexión y una foto coherente del
catálogo.
