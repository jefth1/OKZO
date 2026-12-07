# Revisión de código · 1.0.1 · G1d · ronda 6 (Claude Sonnet, verificación)

Revisé `Navegador.trabajoQueNoSeCorta/guardarAntesDeCerrar/cerrarSesion`, `UsuarioDialogo.ocupar` y la etiqueta `estado`,
`UsuariosSeccion.ocupar/cambiarActivo/alMostrar`, la cola `VistaSeccion.resultado/mostrarPendientes` y su uso. Solo lectura.

## ¿El contador siempre se suelta? Sí
- `trabajoQueNoSeCorta()` devuelve un `Runnable` idempotente (`terminado`): llamarlo dos veces no resta dos veces, y nunca queda
  negativo.
- Diálogo: `ocupar(true)` suma y guarda el `Runnable`; `ocupar(false)` es la **primera** instrucción de los dos callbacks de
  `SegundoPlano` (éxito y error). `SegundoPlano` garantiza uno de los dos aun ante `Throwable` (lo envuelve en `alFallar`), y el
  trabajo está acotado (`tryLock` de 3 s + `busy_timeout` de 5 s), así que no queda colgado. Si el diálogo se cierra por otro
  medio mientras trabaja, el callback sigue llegando y suelta. `ocupar(true)` no puede ejecutarse dos veces seguidas (`guardar()`
  sale si `ocupado`), y aun así `alTerminar.run()` antes de reasignar cubriría ese caso.
- Sección: igual, `ocupar(false)` abre ambos callbacks; el aviso se recoloca por la cola (`resultado`), no por controles que
  pudieran haber desaparecido.
- Orden en la contraseña propia: `ocupar(false)` (suelta) corre **antes** de `aceptar(...)`, que es lo que llama a
  `Navegador.cerrarSesion(aviso)`; por eso el cierre de sesión ya no encuentra `sinCortar > 0` y procede. Los dos contadores
  (diálogo y sección) son independientes y el de la sección no está activo en ese flujo.
- Solo se toca desde el hilo de la pantalla (clic y callbacks de `SegundoPlano`), sin necesidad de sincronizar.

## Otros puntos
- `guardarAntesDeCerrar` y `cerrarSesion` devuelven false mientras hay un cambio en curso: la X se consume y «Cerrar sesión»
  no procede, sin tocar `antesDeSalir` ni la sesión. La espera máxima es la del propio cambio (segundos).
- El aviso de la sección sobrevive al cambio de sección: `enCurso` se repone en `alMostrar` solo si `ocupado`, y el resultado
  final entra por `resultado`, que lo muestra en el acto si la sección se ve y no hay pendientes, o lo encola y lo muestra al volver.
  No queda un «Desactivando…» obsoleto porque `alMostrar` consulta `ocupado`.
- «Guardando…» ahora es una etiqueta `.mensaje-aviso` fuera del cuerpo, antes de los botones (legible en el botón desactivado).
- `ocupar(false)` del diálogo devuelve el foco a la contraseña (mi hallazgo 2 de la ronda 5).

## Hallazgos (bajos, no bloquean)
1. Si el jefe cambia a otra sección mientras desactiva a alguien y pulsa «Cerrar sesión» (o la X) en esos segundos, la acción se
   ignora sin ningún aviso en la pantalla donde está. Dura lo que el cambio (unos milisegundos, hasta ~3 s con un archivo
   guardándose). Si molesta, `Navegador` podría devolver un motivo o `BarraSuperior` mostrar un texto «Se está guardando un
   cambio; vuelve a intentar».
2. `UsuarioDialogo` usa `com.pos.app.Navegador` calificado en línea (`:150`); con `import` quedaría como el resto del archivo.

Veredicto: APROBADO
