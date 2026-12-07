# G2b · Revisión de código · Sonnet · ronda 1

Alcance: `git diff cda6d29` (corte con resumen completo, aviso de impresión, cambio grande). Solo lectura.

## Lo que se comprobó

- **`TurnoService.cerrar(ResumenCorte, long)`**: `ResumenCorte` es un record de nueve componentes primitivos, así que
  `equals` compara valores sin falsos positivos. Las dos lecturas pasan por el mismo `resumen(Turno)`, dentro de la
  transacción del cierre. Un `turnoId` ajeno falla antes (id distinto del turno abierto). La prueba de tarjeta cubre el
  hueco anterior (esperado igual, resumen distinto).
- **`CorteDialogo`**: pasa el `resumen` que mostró (copia local `visto`). Ante `CorteDesactualizadoException` recarga y
  muestra el motivo; lo contado se conserva.
- **`CobroDialogo.finalizar/cobrar`**: el cambio sale de `VentaService.calcularCobro(total, pagos)`, la misma función
  del servicio; `cobrar()` además exige `ticket.totalCentavos() == total` y entrega `List.copyOf(pagos)`. No hay desfase
  entre lo que se confirma y lo que se cobra. Todos los caminos que finalizan pasan por `finalizar()`. Umbral estricto
  (`>` $500.00).
- **Enter dos veces**: con la confirmación abierta, la capa del cobro queda deshabilitada; un segundo Enter no apila
  otra confirmación. El foco inicial es «Corregir» (Enter solo en `KEY_PRESSED`); con la tecla mantenida el ciclo abre
  y cierra la confirmación, nunca cobra. Aceptar exige ir a «Dar el cambio».
- **`ConfirmacionDialogo.conFocoEnCorregir`**: se usa antes de `mostrar`, como debe.
- **Aviso de impresión**: eliminado; sin referencias.
- **Pruebas**: foco en «Corregir», Enter vuelve al cobro sin cobrar; firmas nuevas de `cerrar` actualizadas.

## Hallazgos

1. **[BAJA, recomendado] Un `RuntimeException` al cobrar o cerrar el turno se pierde sin aviso.**
   `CobroDialogo.cobrar` solo atrapa `TomaPerdidaException` y `ValidacionException`; `CorteDialogo.confirmado` solo
   `CorteDesactualizadoException` y `ValidacionException`. Si la base falla, la transacción se deshace pero el cajero no
   ve nada. Corrección: `catch (RuntimeException)` con consola y mensaje de fallo técnico, diálogo abierto.
2. **[BAJA] Faltan pruebas del camino «Dar el cambio» y de Esc** en la confirmación.
3. **[INFO]** En el corte, la confirmación tiene el foco en «Cerrar turno»: dos Enter cierran el turno. Es el diseño
   vigente; si el dueño quiere la protección del cambio grande, bastaría `.conFocoEnCorregir()`.
4. **[INFO]** `CAMBIO_GRANDE` está declarada entre métodos.

Ningún hallazgo bloquea.

Veredicto: APROBADO
