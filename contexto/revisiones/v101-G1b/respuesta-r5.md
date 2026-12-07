# Respuesta de Opus · G1b · ronda 5

Sonnet aprobó; su única nota BAJA es el mismo caso del hallazgo de Sol. Atendido. `RespaldoServiceTest` (28),
`FranjaRespaldoTest` (4) y suite completa en verde.

## Sol
1. Caja del siguiente cajero colgada en «Guardando…» → el resultado ya no vive en el controlador que lanzó la copia:
   `RespaldoService` guarda en memoria cómo terminó el último respaldo tras el corte (`ultimoTrasCorte()`:
   `CONFIRMADO`, `SIN_CONSTANCIA` o `FALLIDO`; se fija antes del aviso `alTerminarTrasCorte`). Toda actualización de la
   franja, también la que dispara el aviso en otra Caja, lee ese resultado sin tocar la base (`Intento.de(...)`); si la
   bitácora no se puede leer, `franja()` decide con él. `NINGUNO` (deja la franja como está) solo queda cuando en esta
   ejecución no hubo ningún respaldo tras el corte, y entonces la franja no está en «Guardando…». Pruebas:
   `elServicioRecuerdaComoTerminoElUltimoRespaldoTrasElCorte` (confirmado y fallido),
   `siFallaLaConstancia…` (sin constancia) y `FranjaRespaldoTest.elResultadoLlegaDelServicioAunqueLoHayaLanzadoOtraCaja`
   (Caja que no lanzó la copia, constancia fallida y bitácora ilegible → aviso con reintento).
