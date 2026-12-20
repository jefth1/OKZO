# Contexto de OKZO · Punto de venta

Esta carpeta es la **fuente de verdad** para quien trabaja en el proyecto. Léela completa antes de escribir o revisar
código.

| Archivo | Qué contiene | Quién lo usa más |
|---------|--------------|------------------|
| [01-proyecto.md](01-proyecto.md) | Qué es OKZO, el negocio, el resultado que busca el dueño y las decisiones tomadas | Todos |
| [02-arquitectura.md](02-arquitectura.md) | Capas, estructura de carpetas y reglas de código | Opus, Sonnet |
| [03-ui.md](03-ui.md) | Identidad visual, temas por estación, reglas de interfaz | Opus, Astra |
| [04-ux-seguridad.md](04-ux-seguridad.md) | Principios de experiencia en caja y reglas de seguridad | Opus, Sol |
| [05-modulos.md](05-modulos.md) | Alcance y reglas de negocio de cada módulo | Todos |
| [06-flujo-revision.md](06-flujo-revision.md) | Cómo se trabaja: código primero, pruebas de lo nuevo, revisión solo si hace falta | Todos |
| [prompts/](prompts/) | Instrucciones de los revisores (Astra sigue en uso; los demás, historial) | Astra |
| [revisiones/](revisiones/) | Historial de revisiones de la 1.0.0 y la 1.0.1 | — |

Documentos relacionados fuera de esta carpeta:
- `docs/DISENO.md`: cuestionario original y respuestas del dueño (historial).
- `docs/prototipo/okzo-diseno.html`: prototipo visual aprobado.
- `CLAUDE.md` y `AGENTS.md`: punto de entrada para Claude Code y Codex; ambos apuntan aquí.

**Regla de mantenimiento:** cuando una decisión cambia, se actualiza aquí en el mismo commit que el código.
