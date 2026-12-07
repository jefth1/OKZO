# G2c · Revisión de código · Sonnet · ronda 1

Alcance: `git diff f7346a7` (avisos de precio y de productos no disponibles al reanudar). Solo lectura.

## Lo que se comprobó

- **`revisarCatalogo` y las posiciones**: se calcula dentro de la misma transacción que `marcarReanudada`, sobre
  `v.renglones()`, y `Ticket.cargar` hace `renglones.addAll(nuevos)` con esa misma lista y orden: la posición `i` de
  `noDisponibles` es la posición `i` del ticket cargado. Las condiciones (existe, activo, misma unidad) son las de
  `cobrar` (`buscarPorId`, `activo()`, `exigirMismaUnidad`); el cobro además valida alcohol, que no es parte de este
  aviso. Un renglón no disponible no se reporta además como cambio de precio (`else if`), sin duplicados. Las listas
  salen inmutables (`List.copyOf`) y `noDisponibles` en orden ascendente.
- **Quitar varias en orden descendente**: el bucle va de la última posición a la primera, así que quitar una no mueve
  las que faltan. Cada `quitar` pasa por el servicio (toma vigente, bitácora, transacción propia).
- **Regla del último renglón de una reanudada** (`quitar` lo rechaza si queda uno): la rama parcial solo se alcanza
  cuando `posiciones.size() < renglones.size()`; al hacer la k-ésima baja quedan al menos `n - (m - 1) >= 2` renglones,
  así que la regla nunca se dispara. Cuando son todos (`>=`), se ofrece `VentaSinProductosDialogo` en vez de quitar,
  justo para no chocar con esa regla.
- **Cancelación con autorización**: `cancelarConAutorizacion` es la extracción literal del cuerpo de `cancelar`; al
  elegir «Cancelar la venta» el callback corre con el diálogo ya cerrado y abre `AutorizacionDialogo`
  (`CANCELAR_VENTA`, el jefe en sesión solo confirma). `VentaService.cancelar` resuelve la reanudada antes de gastar la
  autorización, así que la venta pausada de origen se elimina. «Dejar en pausa» usa `pausar`, que ya vuelve a pausar una
  reanudada, con la nota original o «Revisar con el jefe».
- **`Platform.runLater` de `ofrecerQuitar`**: se programa como último paso del `intentar`, después de armar el aviso;
  el diálogo de pausadas ya se cerró (el callback corre tras `cerrar()`). Guarda `ticket.vacio()` por si la venta se
  resolvió. Los atajos de teclado se ignoran con un diálogo abierto, y mientras la confirmación está abierta la capa de
  abajo está deshabilitada, así que los índices no cambian durante el diálogo.
- **`alCorregir`** de la confirmación parcial: Corregir, Enter sobre él o Esc dejan el aviso «Antes de cobrar, quita del
  ticket…» (`error`), que sobrevive al `alCerrar` del diálogo (no limpia mensajes).
- **Texto del aviso**: la composición con o sin punto final de la nota es correcta; se muestran hasta tres cambios y
  «y N más».

## Hallazgos

1. **[BAJA, recomendado] Las posiciones de `ofrecerQuitar` no se revalidan al correr el `runLater`.** Solo se comprueba
   `ticket.vacio()`. Si entre el `reanudar` y el siguiente pulso de JavaFX el ticket cambió (un renglón quitado con
   Supr o una captura ya encolada), `ticket.renglones().get(i)` puede lanzar `IndexOutOfBoundsException` sin atrapar
   (en el `runLater`), o, peor, `quitar` borraría otro producto. La ventana es de milisegundos y requiere un evento
   encolado justo ahí, por eso no es mayor. Corrección barata: al entrar, `if (posiciones.stream().anyMatch(i ->
   i >= ticket.renglones().size())) return;`, o conservar el `productoId` de cada posición y comprobar que coincide con
   `ticket.renglones().get(i).productoId()` antes de ofrecer y de quitar.
2. **[BAJA] Cobertura de pruebas**: la de vistas solo comprueba que se ofrece el diálogo (textos y botones). No
   ejercita confirmar «Quitar del ticket» con posiciones no contiguas (p. ej. 0 y 2 de 3, donde el orden descendente
   importa), ni Esc/Corregir (el aviso), ni las acciones «Dejar en pausa» / «Cancelar la venta». La lógica es correcta
   por lectura, pero es justo la zona donde un cambio futuro rompería índices.
3. **[INFO]** «Volver» (Esc) en `VentaSinProductosDialogo` no deja ningún mensaje, a diferencia de la confirmación
   parcial; la venta queda en pantalla sin indicar por qué no se puede cobrar hasta que el cobro la rechaza. Se podría
   dejar el mismo `error(...)`.
4. **[INFO]** El texto de la confirmación dice «lo desactivó o le cambió la unidad» también en plural y no cubre el
   producto eliminado; solo redacción.

Ninguno bloquea.

Veredicto: APROBADO
