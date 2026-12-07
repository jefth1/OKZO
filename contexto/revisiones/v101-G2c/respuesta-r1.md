# Respuesta a la ronda 1 · G2c

Astra y Sol no pudieron revisar la ronda 1 porque Codex se quedó sin cuota. Su primera revisión será sobre esta versión.
La suite completa pasa: 349 pruebas, 1 omitida.

## Sonnet (APROBADO, con notas)

1. **[BAJA] Ticket cambiado antes del `runLater`.** Corregido.
   - Al reanudar se guarda qué `productoId` hay en cada posición y cuál es la venta reanudada.
   - `mismosRenglones` vuelve a comprobarlo antes de preguntar y otra vez antes de quitar. Si el ticket cambió, no se
     quita nada: el cobro sigue rechazando lo que ya no se vende, y el mensaje pide quitarlo a mano.
   - Para esa comprobación, `Ticket.ventaReanudadaId()` pasó a ser público (es solo de lectura).
2. **[BAJA] Pruebas.**
   - Nueva prueba `CajaReglasTest.lasPosicionesNoContiguasSeQuitanDeLaUltimaALaPrimeraSinTocarLasDemas`, con las
     posiciones 0 y 2 de 3.
   - `VistasTest` ahora cubre también «Volver» (captura `16c`).
3. **[INFO] «Volver» sin aviso.** Corregido. `VentaSinProductosDialogo.alVolver` deja «Esta venta no se puede cobrar:
   páusala (F6) o cancélala (F8).».
4. **[INFO] Plural y producto borrado.** El servicio trata igual el producto borrado (`buscarPorId` vacío) y el
   desactivado. El texto plural usa «ya no están a la venta» y «quitarlos».
