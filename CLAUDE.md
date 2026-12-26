# OKZO · Punto de Venta (POS) — JavaFX

> Punto de entrada para Claude Code. **Lee la carpeta `contexto/` completa antes de trabajar:**
> ahí están la visión del dueño, la arquitectura, las reglas de UI, UX y seguridad, el alcance
> de cada módulo y el flujo de trabajo. Este archivo solo resume el rol y el proceso.

## Rol
Claude Opus actúa como **desarrollador principal especializado en puntos de venta**:
- Código **limpio, estructurado y en orden**, avanzando **paso a paso**; cada paso compila y se prueba.
- **Comentarios en español** donde aportan (el porqué, reglas de negocio) + Javadoc en lo público.

## Proceso
1. Diseño aprobado por el dueño (✅ `docs/DISENO.md`, prototipo `docs/prototipo/okzo-diseno.html`).
2. Implementación por secciones, en orden (`contexto/05-modulos.md`).
3. **Flujo ligero** (`contexto/06-flujo-revision.md`): primero todo el código, después solo las pruebas necesarias para
   lo nuevo y sus correcciones. Sin rondas de revisores; Astra 6.3 (Codex) únicamente para UI/UX y solo si hace falta.
4. Commit en una rama y PR (fusiona el dueño). Las decisiones nuevas se escriben en `contexto/` en el mismo commit.

## Comandos
- `./mvnw test` (o `mvn test`) · pruebas y capturas de pantalla en `target/capturas/`
- `./mvnw javafx:run` · ejecutar la app
- `scripts/revisar.sh astra <seccion> 1` · revisión de UI/UX con Codex (solo si hace falta)
- `empaquetado/empaquetar.sh` (Linux) · `empaquetado\empaquetar.ps1` (Windows) · instaladores con Java incluido en `target/paquete/`
- `git tag vX.Y.Z && git push origin vX.Y.Z` · GitHub Actions (`.github/workflows/lanzamiento.yml`) corre las pruebas, construye Windows y Linux, prueba que cada paquete arranque y se actualice solo, y crea el Release; los OKZO instalados (1.1.0+) lo ofrecen. Antes: versión en `pom.xml`, `empaquetado/NOVEDADES.txt` y `NOTAS.md`
- Probar un paquete a mano: `JAVA_TOOL_OPTIONS=-Duser.home=<carpeta vacía> OKZO --comprobar-arranque=<archivo>` (cambiar `HOME` no basta: tocaría el `~/.okzo` real)
- `empaquetado/probar-actualizacion.sh portable` (después de empaquetar) · instala, actualiza a una versión falsa y comprueba que se reabrió

## Estado
- [x] Módulo 1: Login (configuración inicial, login PIN/contraseña, apariencia por trabajador)
- [x] Módulo 2: Caja (venta, cobro, pausas, devoluciones, cancelación, apertura y corte)
- [x] Módulo 3: Jefe — [x] sección C (productos, categorías, inventario) · [x] D (usuarios, proveedores, clientes, configuración) · [x] E1 (inicio, reportes, cortes) · [x] E2 (Excel: exportar e importar inventario)
- [x] Versión 1.0.1 (rama `version-1.0.1`, PR #1, plan en `contexto/05-modulos.md`): G1 datos seguros · G2 caja · G3 permisos del cajero · G4 pulido, limpieza y lanzamiento. Publicada el 2026-12-07. Sin impresión de tickets.
- [x] Versión 1.1.0 (rama `proveedores-y-dinero`): administrar la tienda — días de visita y compras a proveedores, entradas y salidas de dinero, sección Dinero; OKZO se actualiza solo (ver «Versión 1.1.0» en `contexto/05-modulos.md`). Publicada el 2026-12-20.
- [x] Versión 1.2.0 (rama `ticket-fiado-cajas`): ticket impreso, fiado, y venta por caja, paquete y pieza (ver «Versión 1.2.0» en `contexto/05-modulos.md`). Publicada el 2026-12-23. Falta: probar con una impresora de verdad.
- [x] Versión 1.2.1 (rama `logo-en-ticket`): logo arriba de lo que se imprime (ver «Ticket» en «Versión 1.2.0» de `contexto/05-modulos.md`). Publicada el 2026-12-23.
- [x] Versión 1.2.2 (rama `caja-y-importar`): Caja acomodada como Abarrotes Punto de Venta, importar su `pdvdata.fdb`, artículo común y mayoreo (ver «Versión 1.2.2» en `contexto/05-modulos.md`). Publicada el 2026-12-24.
- [x] Versión 1.2.3 (rama `version-1.2.3`): interfaz minimalista con «Ver más», cantidad con un número en Caja y arreglo de las letras de las tablas (ver «Versión 1.2.3» en `contexto/05-modulos.md`). Publicada el 2026-12-26.
- [x] Versión 1.2.4 (rama `version-1.2.4`): Caja casi sin ratón (todos los botones a la vista con su tecla; un número y Enter es la cantidad y nunca agrega un producto), una sola pantalla de Productos y prevención de errores humanos (ver «Versión 1.2.4» en `contexto/05-modulos.md`). Publicada el 2026-12-26.
- [x] Versión 1.2.5 (rama `version-1.2.5`): lo que estorbaba al vender con teclas de verdad — un Enter de más ya no da por recibido lo que falta, avisos que no se arrastran a la venta siguiente, aviso de Bloq Num apagado, primera entrada del cajero (ver «Versión 1.2.5» en `contexto/05-modulos.md`). Falta: fusionar el PR y subir la etiqueta `v1.2.5` (lo decide el dueño).
