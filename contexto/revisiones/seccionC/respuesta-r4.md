# Respuesta de Opus · seccionC · ronda 4 de verificación (Astra APROBADO con 1 BAJA, Sonnet APROBADO con 2 BAJA, Sol CAMBIOS)

Pruebas: **138** (dos corridas seguidas, sin otro Maven en marcha). `VistasTest` pasos 3c ampliado y 3d nuevo
(capturas `9c3`, `9c4`).

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (el jefe cambia la unidad mientras otra ventana cambia el precio) / Sol 2 (un segundo conflicto quitaba el pendiente) | Regla nueva y explícita: si en un conflicto **la unidad está en juego** (la cambió la otra ventana o la está cambiando el jefe), precio, costo y mínimo quedan **en duda** (`porRevisar`, marcados con `.campo-a-revisar`), vengan de la otra ventana o de la captura del jefe. **Ningún conflicto posterior los borra**: solo se quitan si el jefe vuelve a escribir el campo o los **confirma** — el primer Guardar muestra "Confirma que estos valores son por kilo: precio $16.00"; el segundo confirma. Pruebas 3c (dos conflictos seguidos: el pendiente sobrevive, se confirma y se guarda conservando el nombre de la otra ventana) y 3d (el jefe cambia a kilo, otra ventana sube el precio por pieza: el precio adoptado queda en duda y no se guarda sin confirmar). |
| Sol 3 (historial que no se pudo cargar decía "Sin movimientos") | La tabla dice "No se pudo cargar el historial. Vuelve a elegir el producto para reintentar." y la confirmación del guardado se conserva. |
| Astra 1 (el encabezado aún tapaba el renglón) | El aviso que aparece después empujaba la tabla: se desplaza a **un renglón antes** del elegido (margen), así queda completo aunque el acomodo cambie. |
| Sonnet 1 (Maven en paralelo durante su revisión) | Correcto: fue mío. Regla agregada en `06-flujo-revision.md`: mientras un revisor corre pruebas, Opus no corre Maven ni cambia archivos. Las corridas de esta respuesta fueron sin otro Maven. |
| Sonnet 2 (`recargarOpciones` sin prueba si falla) | Anotado; el caso es seguro (deja los combos intactos y `elegir` agrega la opción faltante). |
