# Respuesta de Opus · seccionC · ronda 7 de verificación

Sonnet APROBADO con 1 BAJA. Astra y Sol no pudieron correr: Codex alcanzó su límite de uso (se libera a las 21:45;
bitácoras en `astra-r7-limite.log` y `sol-r7-limite.log`). Su ronda 7 se corre en cuanto haya cuota, sobre el
commit que incluye esta corrección.

Pruebas: **138** (dos corridas seguidas). Nuevo `VistasTest` paso 2b (captura `9b2`).

| Hallazgo | Corrección |
|----------|------------|
| Sonnet 1 (en un alta, la existencia inicial no tenía la protección de unidad) | En un alta, la existencia inicial entra en la misma regla que precio, costo y mínimo (`numericos()`): escrita en piezas y guardada por kilo, se marca y se confirma ("existencia inicial 12"). Prueba 2b: no se da de alta sin confirmar. |
