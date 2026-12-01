# Contexto de OKZO · Punto de venta

Esta carpeta es la **fuente de verdad** para todos los que trabajan en el proyecto:
el desarrollador principal (Claude Opus) y los revisores (GPT-6.2 Astra, GPT-6.2 Sol y Claude Sonnet).
Léela completa antes de escribir o revisar código.

| Archivo | Qué contiene | Quién lo usa más |
|---------|--------------|------------------|
| [01-proyecto.md](01-proyecto.md) | Qué es OKZO, el negocio, el resultado que busca el dueño y las decisiones tomadas | Todos |
| [02-arquitectura.md](02-arquitectura.md) | Capas, estructura de carpetas y reglas de código | Opus, Sonnet |
| [03-ui.md](03-ui.md) | Identidad visual, temas por estación, reglas de interfaz | Opus, Astra |
| [04-ux-seguridad.md](04-ux-seguridad.md) | Principios de experiencia en caja y reglas de seguridad | Opus, Sol |
| [05-modulos.md](05-modulos.md) | Alcance y reglas de negocio de cada módulo | Todos |
| [06-flujo-revision.md](06-flujo-revision.md) | Cómo se revisa cada sección y el formato de los reportes | Todos |
| [prompts/](prompts/) | Instrucciones fijas de cada revisor | Revisores |
| [revisiones/](revisiones/) | Historial de reportes y respuestas por sección | Todos |

Documentos relacionados fuera de esta carpeta:
- `docs/DISENO.md`: cuestionario original y respuestas del dueño (historial).
- `docs/prototipo/okzo-diseno.html`: prototipo visual aprobado.
- `CLAUDE.md` y `AGENTS.md`: punto de entrada para Claude Code y Codex; ambos apuntan aquí.

**Regla de mantenimiento:** cuando una decisión cambia, se actualiza aquí en el mismo commit que el código.
