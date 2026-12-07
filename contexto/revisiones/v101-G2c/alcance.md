# Alcance · 1.0.1 · G2c (precio al reanudar)

Revisa **solo** esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», punto G2.5;
lo implementado está en su nota «*Hecho (G2c)*». G2a y G2b ya están aprobados (último commit f7346a7).

Cambios: **`git diff f7346a7 cb6b7b1`**. Lo posterior es G2d y G2e, que se revisan aparte.

- `core/service/VentaService.java`:
  - Nuevos records `CambioPrecio` y `Reanudacion`.
  - `reanudar` devuelve la revisión leída en la misma transacción.
  - `revisarCatalogo` aplica las mismas condiciones que `cobrar` exige: el producto existe, está activo y tiene la
    misma unidad.
- `modulos/trabajador/CajaController.java`:
  - `reanudar`, que agrega al aviso los precios cambiados.
  - `textoPreciosCambiados`.
  - `ofrecerQuitar`: con algunos productos, `ConfirmacionDialogo` y `alCorregir`; con todos,
    `VentaSinProductosDialogo`.
  - `cancelarConAutorizacion`, extraído de `cancelar`.
- `modulos/trabajador/dialogos/VentaSinProductosDialogo.java`, nuevo: «Volver», «Cancelar la venta» y «Dejar en
  pausa», este último con el foco y Enter.
- **Pruebas:**
  - `CajaReglasTest.alReanudarSeAvisaQuePreciosCambiaronYQueProductosYaNoSeVenden` y
    `unProductoConOtraUnidadTampocoSePuedeCobrarAlReanudar`.
  - `VistasTest.alReanudarSeAvisaDePreciosYSeOfreceQuitarLoQueYaNoSeVende`.
- La suite completa pasa: 349 pruebas, 1 omitida. Las correcciones de la nota de Sonnet r1 están en `respuesta-r1.md`.

Capturas: `16a-reanudar-precios-y-quitar`, `16b-reanudar-sin-productos` y `16c-reanudar-sin-productos-volver`.
