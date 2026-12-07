# Respuesta a Astra y Sol r1 · G4b

- **[MEDIA] Importar a 1000×640:** corregido (ver `v101-G4a/respuesta-r1.md`). El primer error, con su fila y qué
  corregir, va en el aviso fijo.
- **[MEDIA] `docs/DISENO.md` describía otra primera ejecución:**
  - corregido: configuración inicial (tienda y jefe con contraseña, cajeros con PIN, o restaurar un respaldo), login, y
    asistente de apariencia por usuario; después, el botón «Apariencia»;
  - el login distingue el PIN de los cajeros de la contraseña del jefe;
  - los temas se describen como `base.css` más `GestorTema`, sin un archivo por tema.
- **[Sol MEDIA] Faltaba el bloqueo de alcohol tras actualizar:** documentado en DISENO (sección B), en las notas del
  Release y en la validación al cobrar.
- **[Sol MEDIA] `mvnw` sin `unzip`:** corregido. Si hay suma configurada, pide instalar `unzip` (o usar `mvn`) en lugar
  de bajar el `.tar.gz`, cuya suma no coincidiría. El formato `-bin.zip` lo exige el propio wrapper.
- **[BAJA] El reloj de prueba seguía activo:** corregido. `usarRelojDePrueba(null)` también regresa el reloj activo al
  del sistema.
- **[Sol BAJA] Nombre de archivo largo solo al pasar el ratón:** corregido. Si se acorta, el nombre completo también
  aparece en el resumen de la vista previa, a la vista con teclado o en pantalla táctil.
