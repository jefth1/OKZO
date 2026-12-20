# 06 · Flujo de trabajo

Decisión del dueño (2026-12-20): **se abandona el flujo de rondas** con tres revisores (Astra, Sol y Sonnet por cada
sección). Gastaba mucho uso y el resultado no lo valía.

## Cómo se trabaja ahora
1. **Primero el código** de toda la función, completo y compilando.
2. **Después las pruebas, solo las necesarias** para lo nuevo: sus reglas de negocio y un recorrido por sus pantallas
   (con capturas en `target/capturas/`). No se corre la suite completa en cada cambio.
3. **Se corrige** lo que salga y se miran las capturas nuevas.
4. Una sola corrida de lo que comparte código con el cambio, antes de subirlo. La suite completa la corre GitHub
   Actions al publicar la etiqueta.
5. Commit en una rama y PR; fusionar lo decide el dueño. Las decisiones nuevas se escriben en `contexto/`.

**Revisión externa:** solo **GPT Astra 6.3** (Codex), solo para interfaz y experiencia, y **solo si de verdad hace
falta**. Esfuerzo medio y nada más las capturas de lo nuevo: `CAPTURAS='21*' scripts/revisar.sh astra <seccion> 1`.

Para correr grupos de pruebas en paralelo sin recompilar: `./mvnw -q test-compile` y después
`./mvnw surefire:test -Dtest='…' -DreportsDirectory=<carpeta propia>` por cada grupo.

`contexto/prompts/` y `contexto/revisiones/` quedan como historial de la 1.0.0 y la 1.0.1.
