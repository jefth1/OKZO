# Sonnet · G4b · ronda 1 (código, commit 8fc6c15)

Revisé de solo lectura todo el diff, y las notas de G4a de `v101-G4a/respuesta-r1.md`.

## Reloj de prueba
- `Contenedor.reloj` arranca en `Clock.systemDefaultZone()`. `relojDePrueba` solo cambia con `usarRelojDePrueba`, que no
  llama ningún código de producción (grep). `inicializar` toma el reloj de prueba solo si existe; en la app real queda el
  del sistema.
- `VistasTest` lo instala en `@BeforeAll` **después** de comprobar que hay pantalla (si se omite la clase, no toca nada) y
  **antes** de `Contenedor.inicializar`, y lo apaga en `@AfterAll`. Cualquier clase posterior que llame a `inicializar` usa el
  reloj del sistema.
- `Clock.offset(Clock.system(zona), Duration.between(ahora, fija))`: la diferencia se calcula una vez y el reloj sigue
  avanzando, así que bloqueos, respaldos y esperas siguen funcionando. Martes 1 de diciembre de 2026 es martes.
- Los usos que dependían del día (`LocalDate.now(...)` en las pruebas, `LoginController`, nombre del archivo del
  `ImportarDialogo`) pasan por `Contenedor.reloj()`. Ya no queda `LocalDate.now()` sin reloj en `VistasTest` (grep).
  `LoginController` funciona antes de inicializar el contenedor, porque `reloj` ya tiene valor desde su declaración.

## Seccion y ProximamenteSeccion
- `Seccion` sin `llegaEn` ni `disponible`; se borró `ProximamenteSeccion`; no queda ninguna referencia en el código
  (grep). El `switch` de `crear` cubre las diez constantes sin `default`, así que un nuevo valor del enum falla al compilar,
  lo que es mejor que caer en una sección vacía. `InicioSeccion` muestra siempre la descripción.

## mvnw
- `maven-wrapper.properties` fija 3.9.9 con `distributionType=only-script` y `distributionSha256Sum`. Descargué
  `apache-maven-3.9.9-bin.zip` de Maven Central a una carpeta temporal aparte y su SHA-256 es
  `4ec3f26f…3a3c`: coincide con la suma del archivo. `mvnw` se versionó ejecutable (100755) y trae la validación de la suma.

## `llenando` en ProductosSeccion
- La búsqueda y «Mostrar» no recargan mientras `llenando`. `mostrarPorAprobar` asigna con la bandera encendida (en `try/finally`)
  y `irA(seccion, preparar)` llama después a `alMostrar`, que carga una sola vez ya con el filtro. En `alMostrar`, la bandera
  se apaga en un `finally` antes de `recargar()`, así que un fallo no la deja pegada. El mensaje vacío se corrigió.

## ImportarDialogo, DISENO.md
- Nombre largo: más de 40 letras queda en 24, «…» y 14 finales (conserva la extensión), con el nombre completo en un
  `Tooltip`. Los nombres de hasta 40 letras no cambian.
- `docs/DISENO.md`: el estado y la sección de la 1.0.1 coinciden con lo construido (carpeta `~/.okzo`, jefe en Caja,
  permisos del cajero y «Por aprobar», marca de alcohol, Mostrar, Inicio lado a lado). Lo que dice de impresión (no
  incluida) y de la autorización con contraseña es consistente con el código.

## Hallazgos
1. [INFO] `Contenedor.usarRelojDePrueba(null)` en `@AfterAll` no restablece el campo `reloj` ya asignado: sigue siendo el
   reloj desplazado hasta el siguiente `inicializar`. Hoy nada lo lee entre clases, pero si una prueba posterior usa
   `Contenedor.reloj()` sin inicializar, vería la fecha fija. Opcional: restablecer también `reloj` si `relojDePrueba` pasa a
   null.
2. [INFO] Los dos campos estáticos de `Contenedor` no son seguros entre hilos ni con ejecución paralela de pruebas. No hay
   paralelismo hoy.
3. [INFO] `ImportarDialogo`: un nombre de 41 letras se acorta a 39 (queda más corto que el original). Trivial.

Sobre las preguntas: el reloj de prueba no puede llegar a la app real, y solo se filtra a otras clases si una de ellas no vuelve a
llamar a `inicializar` (ver hallazgo 1). `docs/DISENO.md` describe bien la 1.0.1.

Veredicto: APROBADO
