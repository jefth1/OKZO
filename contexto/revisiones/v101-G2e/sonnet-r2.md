# G2e · Revisión de código · Sonnet · ronda 2 (verificación)

Alcance: mis notas 1 y 2 de r1, según `respuesta-r1.md` (commit `b2d1c6d`). Solo lectura.

## Verificación

- **Nota 1, constructor de 5 argumentos**: eliminado de `DatosConfiguracionInicial`; el record solo tiene el
  constructor completo y su validación de `horarioAlcohol` no nulo. No queda ninguna llamada en `src/main` al de 5
  (el controlador ya usaba el de 6 con `horarioEscrito()`), y la suite compila y pasa (360). `ReglaAlcoholService.SUGERIDO`
  sigue en producción solo como texto inicial de los campos de la pantalla, que el jefe ve y puede corregir.
- **`ConfiguracionPrueba`**: utilidad de pruebas (`src/test`) con dos sobrecargas de `datos(...)`, la corta con el
  horario sugerido y la larga con uno explícito; `VistasTest` y `ConfiguracionServiceTest` pasan a usarla. Las pruebas
  de horario inválido y de confirmación siguen usando horarios explícitos.
- **Nota 2, restauración de un respaldo anterior**: `RestauracionServiceTest.unaCopiaDeLaVersionAnterior…` ahora, después
  de instalar la copia (creada con `BaseAntigua`, esquema anterior a V9), construye un `ReglaAlcoholService` sobre la
  misma base y comprueba que `validar(true, "Cerveza", …)` se rechaza con «falta que el jefe confirme» y que
  `validar(false, "Leche", …)` pasa. La prueba es significativa y no la tapa `BaseDatosPrueba`: esa clase pone
  `confirmada = 1` en la base viva, y al instalar la copia el archivo se sustituye; si la restauración no dejara el
  valor en 0, el `assertThrows` fallaría.
- **Notas 3 y 4 (INFO)**: se dejan como están con razones válidas (el mensaje es el mismo de `validar` y nombra el
  producto; la sección se recarga cada vez que se entra).

## Hallazgos

Ninguno.

Veredicto: APROBADO
