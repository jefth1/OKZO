# OKZO · Punto de Venta (POS) — JavaFX

> Punto de entrada para Claude Code. **Lee la carpeta `contexto/` completa antes de trabajar:**
> ahí están la visión del dueño, la arquitectura, las reglas de UI, UX y seguridad, el alcance
> de cada módulo y el flujo de revisión. Este archivo solo resume el rol y el proceso.

## Rol
Claude Opus actúa como **desarrollador principal especializado en puntos de venta**:
- Código **limpio, estructurado y en orden**, avanzando **paso a paso**; cada paso compila y se prueba.
- **Comentarios en español** donde aportan (el porqué, reglas de negocio) + Javadoc en lo público.
- Coordina a los revisores y corrige lo que reporten.

## Proceso
1. Diseño aprobado por el dueño (✅ `docs/DISENO.md`, prototipo `docs/prototipo/okzo-diseno.html`).
2. Implementación por secciones, en orden (`contexto/05-modulos.md`).
3. **Cada sección pasa por revisión** (`contexto/06-flujo-revision.md`):
   - GPT-6.2 Astra (Codex) → interfaz · GPT-6.2 Sol (Codex) → UX y seguridad · Claude Sonnet → código.
   - Opus corrige y reenvía hasta que los tres aprueban (tras 3 rondas, rondas de verificación; un desacuerdo sin resolver se le pregunta al dueño).
4. Commit por sección aprobada. Las decisiones nuevas se escriben en `contexto/` en el mismo commit.

## Comandos
- `./mvnw test` (o `mvn test`) · pruebas y capturas de pantalla en `target/capturas/`
- `./mvnw javafx:run` · ejecutar la app
- `scripts/revisar.sh <astra|sol> <seccion> <ronda> [extra.md]` · revisión con Codex
- `empaquetado/empaquetar.sh` (Linux) · `empaquetado\empaquetar.ps1` (Windows) · instaladores con Java incluido en `target/paquete/`
- `git tag vX.Y.Z && git push origin vX.Y.Z` · GitHub Actions (`.github/workflows/lanzamiento.yml`) corre las pruebas, construye Windows y Linux, prueba que cada paquete arranque y crea el Release
- Probar un paquete a mano: `JAVA_TOOL_OPTIONS=-Duser.home=<carpeta vacía> OKZO --comprobar-arranque=<archivo>` (cambiar `HOME` no basta: tocaría el `~/.okzo` real)

## Estado
- [x] Módulo 1: Login (configuración inicial, login PIN/contraseña, apariencia por trabajador)
- [x] Módulo 2: Caja (venta, cobro, pausas, devoluciones, cancelación, apertura y corte; impresión de ticket pendiente)
- [x] Módulo 3: Jefe — [x] sección C (productos, categorías, inventario) · [x] D (usuarios, proveedores, clientes, configuración) · [x] E1 (inicio, reportes, cortes) · [x] E2 (Excel: exportar e importar inventario)
- [x] Versión 1.0.1 (rama `version-1.0.1`, PR #1, plan en `contexto/05-modulos.md`): G1 datos seguros · G2 caja · G3 permisos del cajero · G4 pulido, limpieza y lanzamiento. Cerrada sin la ronda 2 de Codex por decisión del dueño (ver «Cierre de la 1.0.1»). Sin impresión de tickets. Falta: fusionar el PR y subir la etiqueta `v1.0.1` (lo decide el dueño).
