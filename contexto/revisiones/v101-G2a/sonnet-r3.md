# G2a · Revisión de código · Sonnet · ronda 3 (verificación)

Alcance: solo lo descrito en `respuesta-r2.md` (lectura; sin Maven ni cambios).

## Verificación

- **`BarraSuperiorController.acomodar`**: sin bucle ni oscilación. La decisión depende solo de `raiz.getWidth()`,
  `prefWidth` de los dos textos, `hgap`, `spacing` y `acciones.minWidth(-1)`. Ninguna de esas medidas cambia al mover
  `acciones` entre `fila` y `raiz` (el mínimo de un `FlowPane` horizontal es el de su hijo más ancho; el
  `prefWrapLength` solo afecta al ancho preferido). Mover las acciones dispara `acciones.widthProperty`, se vuelve a
  llamar y sale lo mismo: el cambio de padre ocurre una sola vez (idempotente, no hay ping-pong). Con
  `disponible <= 0` retorna sin tocar nada, así que el primer layout no decide con medidas vacías.
- **Fugas de listeners**: los tres listeners están en nodos de la propia barra (`raiz`, `nombreTienda`, `acciones`) y
  no referencian nada de vida más larga; mueren con la barra. Sin fuga.
- **`barra-superior.fxml`**: estructura coherente (`VBox` > `HBox` > identidad + acciones). `HBox.hgrow` queda como
  propiedad inofensiva cuando las acciones están en el `VBox`; el orden al volver a la fila (`add` al final) es el
  correcto. El CSS (`barra-fila`, `identidad-barra`, `acciones-barra`) coincide.
- **`ponerRaiz` con el nombre**: `lookup("#nombreTienda")` con guarda `instanceof Label`; en los paneles solo existe
  el de la barra (los `TextField` con ese id están en login/restauración, fuera de estas raíces). El `try/catch`
  deja el nombre previo si falla. Correcto.
- **`Navegador.cerrarSesion`**: el `RuntimeException` de `antesDeSalir` se toma como «no se pudo»; la acción se
  conserva, la sesión sigue abierta y se llama a `irADondeEstaElAviso` (que ya tiene su propio `try/catch`). Coherente
  con la X. **`CajaController.alSalir`**: `refrescar()` en su propio `try`; el aviso sale siempre y devuelve false.
- **Ayuda de la devolución**: el jefe ve «Escribe tu contraseña para autorizar.» y «Tu contraseña»; la rama del
  trabajador no cambia. Correcto.
- **Mis hallazgos bajos de r2**: Javadoc de `Dialogo.activo` y `reenfocar` bien colocados;
  `ConfiguracionSeccion.alVolver` limpia `resultadoSinVer`; la altura al envolver está cubierta por `sinRecortes`
  (bordes dentro de la ventana) en 14c, 14d y 14e.
- **Pruebas nuevas**: la de cierre/fallo restaura `Navegador.alSalir(null)` en `finally` y cierra la sesión; la del
  nombre largo restaura el nombre en `finally`. `sinRecortes` hace dos pasadas de layout (necesario porque `acomodar`
  corre dentro del primer layout) y comprueba los cuatro bordes.

## Hallazgos

1. **[BAJA, sin acción requerida] `acomodar` reparenta nodos dentro de un listener de ancho, durante el layout.**
   JavaFX lo tolera (pide otro layout y converge en la siguiente pasada), y la prueba ya cubre el efecto con dos
   pasadas. Solo queda anotado: si algún día aparece un parpadeo de un fotograma al redimensionar, es la causa.
2. **[BAJA, sin acción requerida] Si el nombre solo ya fuera más ancho que la ventana** (`prefWidth` del nombre >
   `disponible`; hoy imposible dentro de 40 letras y la letra más grande a 1000 px, como muestra 14e), el `Label`
   con `minWidth=-Infinity` se recortaría por la derecha. No hay corrección pendiente, pues la ventana tiene mínimo.

Ninguno bloquea.

Veredicto: APROBADO
