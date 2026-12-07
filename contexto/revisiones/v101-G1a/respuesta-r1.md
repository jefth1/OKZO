# Respuesta de Opus · G1a · ronda 1

Todo aceptado. Pruebas: `ArranqueTest` 34/34 y suite completa en verde. Decisiones nuevas en `05-modulos.md`
(«Decisiones técnicas (G1a)»).

## Sol
1. Base vacía/truncada → `InspectorBase.Info.completa` (tablas de su versión) y `vacia`; una vigente vacía solo vale
   con `datos/base-nueva` (escrita y sincronizada al crearla; `Arranque.baseAbierta` la borra tras migrar). Pruebas:
   `unaBaseQueQuedoEnCeroBytes…`, `unaBaseVaciaRecienCreada…`, `unaBaseSinLasTablasDeSuVersion…`.
2. Versión antes de mover → bloqueo, sin acceso y versión más nueva se revisan antes de cualquier regla
   (`Arranque.decidir`); la rama de traslado exige vieja completa y de la 1.0.0; marcar una vieja exige versión ≤ 8.
   Prueba: `conTrasladoEnCursoUnaBaseMasNueva…`.
3. Jefe entre revisión y bloqueo → `Traslado.marcarSinCopia` vuelve a leer versión y jefes con la conexión exclusiva y
   devuelve false si ya tiene jefe (se anota y avisa). Prueba: `conElBloqueoUnaBaseQueYaTieneJefeNoSeMarca`.
4. Temporal y evidencia → el temporal de un intento anterior se aparta, nunca se borra; «en curso» vacío o ilegible es
   recuperación. Pruebas: `unTemporalCompleto…SeApartaNoSeBorra`, `enCursoVacio…`, y el de temporal a medias.
5. Apartado reanudable → `apartado-en-curso` anota origen y destino antes de mover; WAL y SHM primero, base al final;
   `completarApartado` lo termina al arrancar y antes de empezar de cero. Prueba: `unApartadoInterrumpido…`.
6. Sincronizar carpeta → ahora lanza `IOException` fuera de Windows; el traslado no llega a la marca si falla.
7. `integrity_check` → `InspectorBase.inspeccionarCompleta` para la copia; `quick_check` al arrancar.
8. Bloqueo / sin acceso ≠ dañada → estados `BLOQUEADA` y `SIN_ACCESO` (códigos de SQLite y `isReadable`); el arranque
   los muestra como aviso (OCUPADA, SIN_ACCESO), no como recuperación. Pruebas: `unaBaseBloqueada…`, `sinPermiso…`.
9. Texto del aviso → ya no manda borrar: explica que esas ventas no aparecen aquí, pide cerrar la versión anterior,
   conservar sus datos y pedir ayuda.
- Choque (ruta en el error técnico) → el mensaje ya no tiene rutas; el detalle va a consola.

## Astra
1. Texto ambiguo → igual que Sol 9.
2. `Alert` sin tema → los avisos de arranque son ahora una pantalla con el tema de la tienda
   (`login/aviso-arranque.fxml`), con una sola acción «Salir de OKZO». Captura `0c-aviso-arranque-version-nueva`.

## Sonnet
1. Igual que Sol 9. 2. `anotarUnaVez(clave, detalle)`: compara sin la fecha. 3. `marcar` crea `version_esquema` = 8 si
falta. Prueba: `marcarUnaBaseDeCeroBytes…`. 4. Igual que Sol 8.
