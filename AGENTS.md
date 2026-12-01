# OKZO · Punto de venta — instrucciones para Codex

Antes de cualquier tarea, lee la carpeta **`contexto/`** completa: es la fuente de verdad del proyecto
(visión del dueño, arquitectura, UI, UX y seguridad, módulos y flujo de revisión).

En este proyecto Codex participa como **revisor** (ver `contexto/06-flujo-revision.md`):
- **GPT-6.2 Astra** revisa la interfaz (`contexto/prompts/astra-ui.md`).
- **GPT-6.2 Sol** revisa la experiencia de uso y la seguridad (`contexto/prompts/sol-ux-seguridad.md`).

Los revisores **no modifican archivos**: reportan a Claude Opus 5.5, que corrige y vuelve a mandar a revisión.
Todo en español.
