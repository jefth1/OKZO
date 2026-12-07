# Revisión de código · 1.0.1 · G1c · ronda 7 (Claude Sonnet, verificación)

Revisé `Restauracion.destinoCodificado` (`:153`) y sus dos usos (`fijarPendiente` `:198`, `instalarSiHay` `:316`).

- El destino se codifica en Base64 URL sin relleno sobre los bytes UTF-8 de la ruta real: el valor solo tiene `A-Za-z0-9-_`, así
  que no puede traer saltos de línea ni espacios finales (los rompían `readAllLines`/`strip`) ni un `=` que confunda al análisis
  `clave=valor` de `datos()`. Escritura y comparación usan la misma función, por lo que son simétricas.
- No cambia nada más del flujo: una marca sin codificar (de una versión de trabajo) no coincide y la copia se aparta como
  fallida sin tocar la base, que es el lado seguro.
- Observación baja, sin cambio requerido: en Linux un nombre con bytes no UTF-8 se convierte con pérdida en `Path.toString`; dos
  rutas así distintas podrían codificar igual, pero la ruta real además debe coincidir en `privadaSegura`, así que no abre un
  riesgo práctico.

Sin hallazgos nuevos.

Veredicto: APROBADO
