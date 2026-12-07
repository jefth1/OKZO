# Alcance · 1.0.1 · G2b (corte, impresión, cambio grande)

Revisa **solo** esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», puntos G2.2, G2.3
y G2.4; lo implementado está en sus notas «*Hecho (G2b)*». G2a ya está aprobado (commit cda6d29).

Cambios: **`git diff cda6d29`** (sin commit).

- **Corte (G2.2):**
  - `TurnoService.cerrar(ResumenCorte visto, long contado)` compara el resumen completo: fondo, número de ventas,
    total, efectivo neto, tarjeta, transferencia, devoluciones y esperado.
  - `CorteDialogo` le pasa el resumen que mostró. Si algo cambió, recarga las cifras y explica el motivo (no cambió).
  - Los llamadores de las pruebas se actualizaron.
  - Prueba nueva: `CajaReglasTest.unaVentaConTarjetaDespuesDeAbrirElCorteTambienLoDetiene`.
- **Impresión (G2.3):** se quitó el aviso «Imprimir ticket: disponible cuando se conecte una impresora» de
  `CobroDialogo`. El README y las notas van en G4.
- **Cambio grande (G2.4):**
  - `CobroDialogo.finalizar`: si el cambio pasa de $500.00 (`CAMBIO_GRANDE`), pide confirmar antes de cobrar.
  - `ConfirmacionDialogo.conFocoEnCorregir()`: el foco empieza en «Corregir», que pasa a ser el botón principal con
    «Corregir  Enter». Enter y Esc vuelven al cobro, y «Dar el cambio» queda sin atajo, para elegirlo a propósito.
  - Prueba: `VistasTest.unCambioGrandePideConfirmarConElFocoEnCorregir`, que verifica el foco y que Enter en
    «Corregir» vuelve al cobro sin cobrar.
- La suite completa pasa: 341 pruebas, 1 omitida.

Capturas: `15a-cobro-cambio-grande`, `15b-cobro-tras-corregir` y `7b-caja-cobro`, este último ya sin el aviso de
impresión.
