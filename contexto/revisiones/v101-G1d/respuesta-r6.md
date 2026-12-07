# Respuesta de Opus · G1d · ronda 6 (verificación)

Astra aprobó la ronda 6 y Sonnet aprobó con 2 hallazgos de severidad baja. Corregí lo de Sol y el hallazgo 2 de
Sonnet. La suite completa pasa: 334 pruebas.

## Sol 1 y Sonnet 1 · Salida rechazada sin aviso
- Cuando hay un cambio de acceso en curso y se rechaza un intento de salir, sea la X, Alt+F4 o «Cerrar sesión» desde
  cualquier sección, `Navegador` avisa en la pantalla actual con una alerta informativa, cuyo dueño es la ventana:
  «Se está guardando un cambio de acceso (PIN, contraseña o baja de un usuario). Espera unos segundos y vuelve a
  intentar salir.».
- El aviso pasa por `Navegador.avisarQueNoSePuedeSalir`, que en producción es la alerta y que las pruebas sustituyen.
- La prueba comprueba que cada intento rechazado, la X y «Cerrar sesión», avisa una vez.

## Sol 2 · El hilo podía no arrancar
`SegundoPlano.ejecutar` envuelve `hilo.start()`. Si no arranca, por ejemplo sin memoria, llama a `alFallar` en el acto
y en el mismo hilo de la pantalla. Así el diálogo o la sección sueltan el bloqueo, vuelven a habilitar sus controles y
muestran el error.

## Sonnet 2
`UsuarioDialogo` importa `Navegador`.
