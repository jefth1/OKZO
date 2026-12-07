# Respuesta a la ronda 1 · G2e

Las correcciones van en un commit aparte, después de 32ae961: «G2d/G2e: correcciones de Sonnet».

## Sonnet (APROBADO, con notas)

1. **[BAJA] Constructor de 5 argumentos en producción.** Corregido.
   - `DatosConfiguracionInicial` solo tiene ahora el constructor completo, y en producción el horario siempre viene
     de la pantalla.
   - Las pruebas usan `com.pos.ConfiguracionPrueba.datos(...)`, que pone el horario sugerido.
2. **[BAJA] Restaurar un respaldo V9 de extremo a extremo.** Agregado en
   `RestauracionServiceTest.unaCopiaDeLaVersionAnteriorPide…`. Después de instalar la copia de la 1.0.0, la regla
   rechaza el alcohol («falta que el jefe confirme») y acepta lo demás.
3. **[INFO] El cobro no sugiere quitar el renglón.** Se deja así. El mensaje es el mismo de `validar` y aparece al
   agregar, donde «quítalo» no aplica. En el cobro, el cajero ve el nombre del producto y la causa.
4. **[INFO] Texto rojo desactualizado si otro jefe confirma.** Se deja así. Al guardar, la pantalla se pone al día, y
   la sección se recarga cada vez que se entra en ella.

## G2d ronda 2 (Sonnet, nota nueva)

- **[BAJA] Volver al texto anterior tras un fallo dejaba la lista vacía.** Corregido: al vaciar la lista también se
  pone `buscado = null`.
