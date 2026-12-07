# Respuesta de Opus · G1b · ronda 6

Hallazgo de Sol atendido, eliminando la atribución en lugar de agregar más estado. `RespaldoServiceTest` (28),
`FranjaRespaldoTest` (5) y suite completa en verde.

## Sol
1. Resultado compartido atribuido al corte equivocado → tres cambios:
   - **Orden:** en `trasCorte()`, copiar, anotar y fijar `ultimoTrasCorte` van juntos dentro de `synchronized (this)`
     (el contador «en curso» se sube antes, fuera del bloque, para que una Caja que espera vea «Guardando…»). Un
     respaldo de un corte anterior ya no puede terminar ni anotarse después del de un corte posterior: el último
     resultado es siempre el de la copia más reciente, que contiene a las anteriores. Orden de candados: monitor del
     servicio → base (como antes en `respaldarDesdeLaBase`); `trasCorte` no toma el de `Sesion`.
   - **Con la bitácora legible:** el aviso «sin constancia» sale **solo** de `corteGuardadoSinConstancia()`, que
     comprueba que la copia llega al registro del último corte. Se quitó `ultimo == SIN_CONSTANCIA` de `franja()`.
     Prueba `unaCopiaSinConstanciaQueNoContieneElUltimoCorteNoSeLeAtribuye`.
   - **Con la bitácora ilegible:** `franja()` ya no oculta ni atribuye. Si terminó algún intento, muestra el aviso
     general con «Reintentar respaldo» (otra copia no hace daño), así nunca deja «Guardando…» colgado. Si no hubo
     ninguno, deja la franja como está. Prueba `sinPoderLeerLaBitacoraNoOcultaNiAtribuyeYOfreceReintentar`
     (confirmado, sin constancia y fallido → aviso general con reintento).
