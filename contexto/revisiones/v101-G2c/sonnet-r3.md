# G2c · Revisión de código · Sonnet · ronda 3 (verificación)

Alcance: correcciones de Astra y Sol (`respuesta-r2.md`), commit `b2d1c6d`. Solo lectura.

## Verificación

- **`VentaService.quitarVarios`**: ordena y deduplica las posiciones; `ticket.renglon(i)` valida cada una (lanza
  «Elige un renglón del ticket» si alguna no existe) antes de tocar nada; para una reanudada rechaza quitar todos los
  renglones (`orden.size() >= renglones().size()`, coherente con la regla de `quitar`); la bitácora de todas las bajas
  y `exigirTomaVigente` van en una sola `bd.enTransaccion`, y el ticket se modifica solo después, de la última
  posición a la primera, con posiciones ya validadas (el ticket es de un solo hilo, así que no cambia entre la
  validación y el borrado). Todo o nada. Lista vacía: sin efecto.
- **`revisarCatalogo(Ticket)`**: público, exige usuario, copia los renglones y reutiliza la misma revisión privada que
  `reanudar` (misma regla: existe, activo, misma unidad), sin guardar nada. Ver hallazgo 1 sobre cómo lee.
- **`CajaController.cobrar()`**: revisa antes de abrir la captura; un `ValidacionException` se muestra y se detiene,
  un fallo técnico se registra y se sigue (el cobro valida todo al final, así que no se pierde la protección). Si hay
  no disponibles, llama directamente a `ofrecerQuitar` con la venta, las posiciones y los `productoId` actuales (la
  comprobación `mismosRenglones` es trivialmente cierta) y no abre el cobro: con todos, el diálogo de pausar o
  cancelar; con algunos, «Quitar del ticket». Aplica igual a una venta que no viene de una pausa.
- **`ofrecerQuitarLuego`**: captura `productoId` por posición y la venta en el mismo instante en que sale de `reanudar`
  y difiere la pregunta con `runLater`; `ofrecerQuitar` vuelve a comprobar con `mismosRenglones` y, al confirmar,
  otra vez dentro del `intentar`, antes de `quitarVarios`. Sin cambios de fondo respecto a r2.
- **Aviso de precios después de quitar**: se arma con `textoPreciosCambiados(precios)`; la lista solo contiene
  productos disponibles (la revisión usa `else if`), es decir, los que se quedan, así que el texto sigue siendo cierto.
- **Texto «agrégalo otra vez y después quita el renglón anterior»**: es correcto con la regla de `Ticket.agregar`, que
  solo combina piezas con el mismo producto, precio y unidad: con otro precio entra un renglón nuevo y el anterior
  deja de ser el único. Los productos a granel nunca se combinan. El plural de la confirmación quedó bien.
- **Pruebas**: `CajaReglasTest` cubre `quitarVarios` con posiciones no contiguas en cualquier orden (2 y 0), las dos
  bajas en bitácora, `revisarCatalogo(ticket)` igual a la revisión de la reanudación y vacía después; y el rechazo de
  quitar todas las de una reanudada sin tocar el ticket ni la bitácora. `VistasTest` cubre «Quitar del ticket» con el
  aviso de precios y el ticket de un renglón (16a2), y que Cobrar con todos no disponibles muestra el diálogo de
  pausar/cancelar en lugar de la captura de pagos.

## Hallazgos

1. **[BAJA, recomendado] `revisarCatalogo(Ticket)` lee fuera de una transacción**, así que `buscarPorId` abre una
   conexión por renglón y no ve una foto coherente. En un ticket de 30 o 40 renglones, F12 hace 30–40 aperturas de
   conexión en el hilo de JavaFX antes de mostrar el cobro (milisegundos cada una, pero se nota), y un cambio del jefe
   a mitad de la revisión podría dar un resultado mezclado (el cobro final vuelve a validar, así que no es un riesgo de
   dinero). Corrección: envolver la lectura en `bd.enLectura(c -> revisarCatalogo(...))` (una conexión, una foto).
2. **[INFO]** La revisión previa de Cobrar solo cubre el catálogo; un producto de alcohol sin confirmar el horario o
   fuera de horario se sigue descubriendo al finalizar el cobro, ya con los pagos capturados. Es el comportamiento de
   antes y queda fuera del alcance de G2c.

Ninguno bloquea.

Veredicto: APROBADO
