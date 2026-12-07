# Respuesta de Opus · G1d · ronda 5 (verificación)

Sonnet aprobó la ronda 5 con 3 hallazgos de severidad baja. Corregí lo de Astra, lo de Sol y el hallazgo 1 de Sonnet.
La suite completa pasa: 334 pruebas.

## Astra 1 · Contraste de «Guardando…»
- El botón conserva su texto «Guardar  Enter», deshabilitado.
- El estado se muestra en una etiqueta `.mensaje-aviso`, con el texto normal del tema: «Guardando… espera un
  momento.».
- La etiqueta va fuera del cuerpo desplazable, justo encima de los botones, así que siempre está a la vista.
- Captura: `13d-contrasena-guardando`.

## Sol 1 y Sol 2 · La X y «Cerrar sesión» durante un cambio de acceso
- Nuevo `Navegador.trabajoQueNoSeCorta()`. Lo toman el diálogo (cambio de PIN o contraseña) y la sección (desactivar o
  reactivar) al empezar, y lo sueltan al terminar, bien o mal.
- Mientras haya alguno:
  - `guardarAntesDeCerrar` devuelve false, así que la X y Alt+F4 se consumen;
  - `cerrarSesion` devuelve false, así que ni el botón ni otra ruta sacan al login.
- La pantalla que lo pidió sigue mostrando su estado. En cuanto se conoce el resultado, la ventana y la sesión se
  pueden cerrar normalmente.
- Todo ocurre en el hilo de la pantalla, porque el contador solo se toca ahí. `SegundoPlano` siempre entrega el
  resultado o el error, incluso ante errores graves, así que el estado siempre se suelta. Soltarlo dos veces no hace
  nada.
- **Contraseña propia:** el diálogo suelta el estado antes de entregar el resultado, y la sección cierra la sesión
  después.
- **Prueba:** mientras se guarda (con el candado retenido por otro hilo), la X se consume, `cerrarSesion()` devuelve
  false y la sesión sigue abierta. Al confirmarse, sale al login con el aviso.

## Sol 3 · El aviso se perdía al cambiar de sección
- El resultado de desactivar o reactivar pasa por la cola de la sección: `VistaSeccion.resultado`, ahora `protected`.
  Si el jefe está en otra sección, lo ve al volver, después de la recarga.
- Si al volver el cambio sigue en curso, `alMostrar` vuelve a poner el aviso «Desactivando a «…»…».

## Sonnet (severidad baja)
1. La prueba suelta el candado antes de escribir las imágenes.
2. Tras terminar, bien o mal, el foco vuelve a la contraseña.
3. `enSesion` con sesión nula: sin cambio. Siempre se llama con `Sesion.id()` de una sesión abierta, porque el panel
   del jefe solo existe con sesión.
