# ============================================================
# Prueba de punta a punta de la actualización en Windows, con los paquetes de verdad: abre el OKZO recién empaquetado,
# le ofrece una versión 99.0.0 (el mismo programa con otro número) desde esta misma computadora, y comprueba que se
# descargó, se instaló y se volvió a abrir solo. Si esto falla, las tiendas no podrían recibir la siguiente versión.
#
# Uso:   .\empaquetado\probar-actualizacion.ps1 -Tipo portable|instalador      (después de empaquetar.ps1)
# Necesita Python y Git Bash. «instalador» instala OKZO en este usuario: solo en una computadora de pruebas.
# ============================================================
param([Parameter(Mandatory)][ValidateSet("portable", "instalador")][string]$Tipo)
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$Nueva = "99.0.0"
$Falsa = "target\prueba-actualizacion"
# Con espacio y acento, como el nombre de muchos usuarios
$Prueba = Join-Path ([IO.Path]::GetTempPath()) "okzo señor prueba $Tipo"
if (Test-Path $Prueba) { Remove-Item -Recurse -Force $Prueba }
New-Item -ItemType Directory -Force "$Prueba\casa", "$Prueba\app", "$Prueba\web\latest\download", "$Prueba\web\download\v$Nueva" | Out-Null

if (-not (Test-Path "$Falsa\okzo-actualizacion.properties")) {
    & "$PSScriptRoot\empaquetar.ps1" -Version $Nueva -Dest $Falsa -SinCompilar
    [IO.File]::WriteAllText((Join-Path $PWD "$Falsa\novedades.txt"), "$Nueva`nVersión de prueba: no se publica`n")
    $env:NOVEDADES = "target/prueba-actualizacion/novedades.txt"
    & "C:\Program Files\Git\bin\bash.exe" empaquetado/manifiesto.sh $Nueva target/prueba-actualizacion
    if ($LASTEXITCODE -ne 0) { throw "Falló el manifiesto" }
}
# Las mismas direcciones que usa GitHub
Copy-Item "$Falsa\okzo-actualizacion.properties" "$Prueba\web\latest\download\"
Copy-Item "$Falsa\OKZO-$Nueva-*" "$Prueba\web\download\v$Nueva\"
$Puerto = Get-Random -Minimum 20000 -Maximum 40000
$Servidor = Start-Process python -ArgumentList "-I", "-m", "http.server", $Puerto, "--bind", "127.0.0.1", "--directory", "`"$Prueba\web`"" `
    -PassThru -WindowStyle Hidden
$Programa = $null
try {
    Start-Sleep -Seconds 2
    if ($Tipo -eq "instalador") {
        $base = Get-ChildItem "target\paquete\*-windows-instalador.exe" | Select-Object -First 1
        $i = Start-Process -FilePath $base.FullName -ArgumentList "/passive", "/norestart" -Wait -PassThru
        if ($i.ExitCode -ne 0) { throw "No se instaló la versión de partida: $($i.ExitCode)" }
        $Programa = "$env:LOCALAPPDATA\OKZO\OKZO.exe"
    } else {
        $zip = Get-ChildItem "target\paquete\*-windows-portable.zip" | Select-Object -First 1
        Expand-Archive -Path $zip.FullName -DestinationPath "$Prueba\app"
        $Programa = "$Prueba\app\OKZO\OKZO.exe"
    }
    if (-not (Test-Path $Programa)) { throw "No está $Programa" }

    # Entre comillas: una ruta con espacios no parte la opción
    $env:JAVA_TOOL_OPTIONS = "`"-Duser.home=$Prueba\casa`" -Dokzo.actualizaciones=http://127.0.0.1:$Puerto/"
    $p = Start-Process -FilePath $Programa -ArgumentList "`"--comprobar-actualizacion=$Prueba\resultado.txt`"" -PassThru
    $null = $p.Handle # guarda el handle: así ExitCode se puede leer al terminar
    if (-not $p.WaitForExit(180000)) { $p.Kill(); throw "OKZO no terminó de descargar" }
    $resultado = (Get-Content "$Prueba\resultado.txt" -ErrorAction SilentlyContinue | Select-Object -First 1)
    Write-Host "Código de salida: $($p.ExitCode) · Resultado: $resultado"
    if ($p.ExitCode -ne 0 -or $resultado -ne "OK $Nueva") { throw "No se preparó la actualización" }

    # El ayudante instala y vuelve a abrir OKZO: al abrirse, la versión nueva lo anota
    $registro = "$Prueba\casa\.okzo\actualizaciones\actualizaciones.log"
    $listo = $false
    for ($n = 0; $n -lt 180 -and -not $listo; $n++) {
        Start-Sleep -Seconds 1
        $listo = [bool](Select-String -Path $registro -Pattern "Actualizada de la .* a la $Nueva" -Quiet -ErrorAction SilentlyContinue)
    }
    Get-Content $registro -ErrorAction SilentlyContinue
    if (-not $listo) { throw "No se actualizó en tres minutos" }

    if ($Tipo -eq "instalador") {
        # Una sola OKZO en «Aplicaciones instaladas», la nueva, y el acceso del escritorio sigue ahí
        $instaladas = @(Get-ItemProperty "HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*", `
            "HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*" -ErrorAction SilentlyContinue |
            Where-Object { $_.PSObject.Properties["DisplayName"] -and $_.DisplayName -eq "OKZO" })
        Write-Host "Instaladas: $($instaladas.DisplayVersion -join ', ')"
        if ($instaladas.Count -ne 1 -or $instaladas[0].DisplayVersion -ne $Nueva) { throw "Quedaron versiones de más" }
        if (-not (Test-Path (Join-Path ([Environment]::GetFolderPath("Desktop")) "OKZO.lnk"))) { throw "Se perdió el acceso directo" }
    } else {
        Start-Sleep -Seconds 3
        $restos = @(Get-ChildItem "$Prueba\app" | Where-Object Name -ne "OKZO")
        if ($restos.Count -ne 0) { throw "Quedaron restos: $($restos.Name -join ', ')" }
    }
    Write-Host "OK: se actualizó ($Tipo) a la $Nueva y se volvió a abrir"
} finally {
    Stop-Process -Id $Servidor.Id -Force -ErrorAction SilentlyContinue
    Get-Process OKZO -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $Programa } | Stop-Process -Force -ErrorAction SilentlyContinue
    Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue
}
