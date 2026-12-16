# Enciende o apaga las tres máquinas virtuales de Festiva.
# Uso:  powershell -ExecutionPolicy Bypass -File infra\vm.ps1 encender
#       powershell -ExecutionPolicy Bypass -File infra\vm.ps1 apagar
param([ValidateSet('encender', 'apagar')][string]$accion = 'encender')

$vbox     = Join-Path $env:ProgramFiles 'Oracle\VirtualBox\VBoxManage.exe'
$maquinas = 'festiva-datos', 'festiva-cache', 'festiva-servicios'
$pagina   = 'http://192.168.56.50:8080'
$cliente  = "$pagina/api/v1/clientes/c0000000-0000-4000-8000-000000000008"

function Test-Encendida([string]$maquina) { [bool]((& $vbox list runningvms) -match "^`"$maquina`"") }

if ($accion -eq 'apagar') {
    foreach ($m in $maquinas) { if (Test-Encendida $m) { & $vbox controlvm $m acpipowerbutton } }
    for ($i = 0; $i -lt 60 -and ($maquinas | Where-Object { Test-Encendida $_ }); $i++) { Start-Sleep 2 }
    $quedan = @($maquinas | Where-Object { Test-Encendida $_ })
    if ($quedan) { Write-Host "Siguen encendidas: $($quedan -join ', ')" -ForegroundColor Red; exit 1 }
    Write-Host 'Las tres máquinas están apagadas.' -ForegroundColor Green
    exit 0
}

foreach ($m in $maquinas) {
    if (Test-Encendida $m) { Write-Host "$m ya está encendida"; continue }
    & $vbox startvm $m --type headless | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Host "No se pudo encender $m" -ForegroundColor Red; exit 1 }
    Write-Host "$m encendida"
}

# Java arranca despacio y sus primeras consultas fallan por tiempo: se repiten aquí hasta que respondan bien.
Write-Host 'Esperando a los servicios. Suele tardar unos 5 minutos...'
$reloj = [Diagnostics.Stopwatch]::StartNew()
$seguidas = 0
while ($seguidas -lt 3 -and $reloj.Elapsed.TotalMinutes -lt 12) {
    $codigos = foreach ($url in "$pagina/api/v1/clientes", "$cliente/saldo", "$cliente/estado-cuenta") {
        curl.exe -s -m 10 -o NUL -w '%{http_code}' $url
    }
    if (@($codigos | Where-Object { $_ -ne '200' }).Count -eq 0) { $seguidas++ } else { $seguidas = 0 }
    Write-Host ("  {0:mm\:ss}  clientes {1} · saldo {2} · estado de cuenta {3}" -f $reloj.Elapsed, $codigos[0], $codigos[1], $codigos[2])
    if ($seguidas -lt 3) { Start-Sleep $(if ($seguidas) { 1 } else { 5 }) }
}
if ($seguidas -lt 3) {
    Write-Host 'No quedó lista en 12 minutos. Ver "Problemas frecuentes" en docs\maquinas-virtuales.md' -ForegroundColor Red
    exit 1
}
Write-Host "Festiva está lista: $pagina" -ForegroundColor Green
Start-Process $pagina
