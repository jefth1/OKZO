# G2c · Revisión de código · Sonnet · ronda 4 (verificación)

Alcance: `respuesta-r3.md`, commit `3acd303`. Solo lectura.

## Verificación

- **`cobrar()` guarda la revisión completa**: `revision = revisarCatalogo(ticket)`; los dos `catch` terminan en
  `return`, de modo que `revision` está asignada en todo camino que sigue (el compilador lo exige). Si hay no
  disponibles, `ofrecerQuitar` recibe `revision.preciosCambiados()`; esos precios son de renglones disponibles, es
  decir, de los que se quedan, así que el aviso posterior a «Quitar del ticket» sigue siendo cierto. La prueba
  16a3 recorre Corregir → F12 → «Quitar del ticket» y comprueba el aviso con el refresco quitado y los dos precios
  de la leche.
- **Si la revisión falla, no se abre el cobro**: `ValidacionException` se muestra tal cual; un fallo técnico va a la
  consola y se avisa «No se pudo revisar el ticket antes de cobrar. Presiona F12 otra vez…», con el ticket intacto.
  Ya no se capturan pagos sin revisar. Cierra la observación de Sol.
- **`revisarCatalogo(Ticket)` en `enLectura`**: `bd.enLectura` fija la conexión de lectura en el hilo, y
  `productos.buscarPorId` pasa por `bd.usar`, que toma esa misma conexión: una sola conexión y una foto coherente para
  todos los renglones. La copia de los renglones se hace antes de entrar. Cierra mi hallazgo 1 de r3.
- **Texto «con la misma cantidad (F3)»**: coherente con la mecánica real (`F3` es el atajo de cantidad) y con
  `Ticket.agregar` (con otro precio entra un renglón nuevo con la cantidad que se agregue). El texto cambió a «en el
  catálogo», más exacto ahora que el aviso también sale de Cobrar; las pruebas se actualizaron.

## Hallazgos

Ninguno.

Veredicto: APROBADO
