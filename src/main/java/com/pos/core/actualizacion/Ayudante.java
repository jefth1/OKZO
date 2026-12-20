package com.pos.core.actualizacion;

import java.io.IOException;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * El script que instala la versión nueva cuando OKZO ya se cerró y lo vuelve a abrir, haya salido bien o no.
 *
 * <p>Las rutas van en variables de entorno, nunca dentro del script: así no importan los espacios ni los acentos del
 * nombre del usuario.
 */
final class Ayudante {

    private static final String ESPERAR_LINUX = """
            for p in $OKZO_PIDS; do
              i=0
              while [ -d "/proc/$p" ] && ! grep -q '^State:.*Z' "/proc/$p/status" 2>/dev/null; do
                i=$((i+1))
                if [ "$i" -gt 240 ]; then echo "OKZO no se cerro: no se instalo nada"; exit 1; fi
                sleep 0.5
              done
            done
            """;

    /**
     * Cambia la carpeta; si la nueva no se puede poner en su lugar, regresa la que estaba. La vieja pasa por la carpeta
     * temporal, que solo se borra si OKZO quedó en su lugar.
     */
    private static final String PORTABLE_LINUX = ESPERAR_LINUX + """
            if mv "$OKZO_RAIZ" "$OKZO_VIEJA"; then
              if mv "$OKZO_NUEVA" "$OKZO_RAIZ"; then rm -rf "$OKZO_VIEJA"; else mv "$OKZO_VIEJA" "$OKZO_RAIZ"; fi
            fi
            if [ -d "$OKZO_RAIZ" ]; then rm -rf "$OKZO_TEMPORAL"; fi
            exec "$OKZO_PROGRAMA"
            """;

    /** Instalar un .deb necesita permiso: pkexec abre la ventana del sistema que pide la clave de la computadora. */
    private static final String DEB = ESPERAR_LINUX + """
            /usr/bin/pkexec /usr/bin/apt-get install -y "$OKZO_PAQUETE"
            echo "apt-get termino con codigo $?"
            exec "$OKZO_PROGRAMA"
            """;

    // En Windows va como un solo argumento de PowerShell: sin comillas dobles y con cada instrucción terminada en «;»
    private static final String ESPERAR_WINDOWS = """
            foreach ($p in $env:OKZO_PIDS.Split(' ')) {
              try { Wait-Process -Id $p -Timeout 120 -ErrorAction Stop }
              catch { if (Get-Process -Id $p -ErrorAction SilentlyContinue) {
                Write-Output 'OKZO no se cerro: no se instalo nada'; exit 1 } }
            };
            """;

    /** En la carpeta de siempre, el instalador solo muestra su avance; en otra, abre su asistente para elegirla. */
    private static final String INSTALADOR_WINDOWS = ESPERAR_WINDOWS + """
            if ($env:OKZO_DIRECTO -eq 'si') {
              $i = Start-Process -FilePath $env:OKZO_PAQUETE -ArgumentList '/passive','/norestart' -Wait -PassThru
            } else { $i = Start-Process -FilePath $env:OKZO_PAQUETE -Wait -PassThru };
            Write-Output ('El instalador termino con codigo ' + $i.ExitCode);
            Start-Process -FilePath $env:OKZO_PROGRAMA;
            """;

    /** Windows tarda un momento en soltar los archivos de un programa recién cerrado: se insiste medio minuto. */
    private static final String PORTABLE_WINDOWS = ESPERAR_WINDOWS + """
            $movida = $false;
            for ($n = 0; $n -lt 30 -and -not $movida; $n++) {
              try { Move-Item -LiteralPath $env:OKZO_RAIZ -Destination $env:OKZO_VIEJA -ErrorAction Stop; $movida = $true }
              catch { Start-Sleep -Seconds 1 }
            };
            if ($movida) {
              try { Move-Item -LiteralPath $env:OKZO_NUEVA -Destination $env:OKZO_RAIZ -ErrorAction Stop;
                Remove-Item -LiteralPath $env:OKZO_VIEJA -Recurse -Force }
              catch { Write-Output $_; Move-Item -LiteralPath $env:OKZO_VIEJA -Destination $env:OKZO_RAIZ }
            };
            if (Test-Path -LiteralPath $env:OKZO_RAIZ) { Remove-Item -LiteralPath $env:OKZO_TEMPORAL -Recurse -Force };
            Start-Process -FilePath $env:OKZO_PROGRAMA;
            """;

    private Ayudante() {
    }

    static void lanzar(Instalacion i, Actualizador.Preparada p, Path carpeta, Path registro) throws IOException {
        Files.createDirectories(carpeta);
        ProcessBuilder pb = new ProcessBuilder(orden(i.paquete()));
        // Fuera de la carpeta de OKZO: Windows no deja mover la carpeta en la que está parado un programa
        pb.directory(carpeta.toFile());
        pb.redirectInput(new File(i.paquete().windows() ? "NUL" : "/dev/null"));
        pb.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(registro.toFile()));
        Map<String, String> entorno = pb.environment();
        // El lanzador de jpackage las deja puestas; con ellas, el OKZO nuevo creería que ya se lanzó
        entorno.keySet().removeIf(k -> k.startsWith("_JPACKAGE"));
        entorno.put("OKZO_PIDS", procesos(i));
        entorno.put("OKZO_PROGRAMA", i.ejecutable().toString());
        entorno.put("OKZO_PAQUETE", p.paquete().toString());
        if (i.paquete() == Paquete.WINDOWS_INSTALADOR) {
            String local = System.getenv("LOCALAPPDATA");
            boolean deSiempre = local != null && i.raiz().equals(Path.of(local, "OKZO")); // en Windows no distingue mayúsculas
            entorno.put("OKZO_DIRECTO", deSiempre ? "si" : "no");
        }
        if (p.nueva() != null) {
            entorno.put("OKZO_RAIZ", i.raiz().toString());
            entorno.put("OKZO_NUEVA", p.nueva().toString());
            entorno.put("OKZO_TEMPORAL", p.nueva().getParent().toString());
            entorno.put("OKZO_VIEJA", p.nueva().resolveSibling("anterior").toString());
        }
        pb.start();
    }

    private static List<String> orden(Paquete paquete) {
        return switch (paquete) {
            case LINUX_PORTABLE -> List.of("setsid", "sh", "-c", PORTABLE_LINUX);
            case LINUX_DEB -> List.of("setsid", "sh", "-c", DEB);
            case WINDOWS_INSTALADOR -> powershell(INSTALADOR_WINDOWS);
            case WINDOWS_PORTABLE -> powershell(PORTABLE_WINDOWS);
        };
    }

    private static List<String> powershell(String script) {
        String sistema = System.getenv().getOrDefault("SystemRoot", "C:\\Windows");
        return List.of(sistema + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-Command", script.replaceAll("\\s*\\n\\s*", " ").trim());
    }

    /** Este proceso y, en Windows, el OKZO.exe que lo lanzó y sigue abierto mientras tanto. */
    private static String procesos(Instalacion i) {
        ProcessHandle yo = ProcessHandle.current();
        return Stream.concat(Stream.of(yo), yo.parent().stream().filter(padre -> padre.info().command()
                        .map(c -> Path.of(c).equals(i.ejecutable())).orElse(false)))
                .map(h -> Long.toString(h.pid())).collect(Collectors.joining(" "));
    }
}
