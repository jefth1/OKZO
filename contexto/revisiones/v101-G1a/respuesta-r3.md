# Respuesta de Opus · G1a · ronda 3

Sonnet aprobó (su nota BAJA, atendida). Hallazgos de Sol aceptados. `ArranqueTest` 45 pruebas y suite completa en verde.

## Sol
1 y 2. Apartado que separa base y WAL / que mueve antes de revisar → se rediseñó: **apartar = copiar base y WAL al
   destino, sincronizar, y solo después borrar el original** (SHM, WAL, base). El registro (escrito de forma atómica:
   temporal + reemplazo) guarda la fase. Interrumpido *copiando*: el original no se tocó; se descarta la copia a medias
   (es de OKZO: el destino se eligió libre, sin base, WAL ni SHM). Interrumpido *borrando*: la copia ya está completa y
   sincronizada; se termina de borrar, y si falta la copia se detiene sin borrar. Como nunca hay un estado con base y
   WAL separados, resolverlo al arrancar (antes de revisar versiones) es seguro: en *copiando* no se toca el original
   y en *borrando* todo está ya en la copia. Pruebas: `unApartadoInterrumpidoBorrando…`, `…Copiando…`,
   `unApartadoCopiandoNoTocaUnaBaseDeUnaVersionMasNueva`, `borrandoSinLaCopiaNoBorraElOriginalNiSuWal`,
   `apartarCopiaBaseYWalAntesDeBorrar`.
3. Marca que exime de tablas → `completa` ya no se salta con la marca: la vigente debe tener todas sus tablas. La rama
   de traslado exige `completa` solo a la vieja sin marca. Prueba: `unaBaseViejaMarcadaPuestaComoVigenteNoSeAbre`.
4. Identificador nuevo antes de apartar el temporal → el temporal se aparta (copia sincronizada) **antes** de escribir
   el identificador nuevo. Prueba: `elTemporalDelMismoTrasladoSeApartaAntesDeCambiarElIdentificador`.

## Sonnet (BAJA)
- `lasTablasEsperadasCoincidenConUnaBaseRecienMigrada` compara `tablasEsperadas` con las tablas reales.
