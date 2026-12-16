# Compara cuánto tarda cada consulta desde PostgreSQL (MISS) y desde Redis (HIT), 20 veces cada una.
# Uso (con todo encendido):  powershell -ExecutionPolicy Bypass -File demo\medir-cache.ps1

$compose  = Join-Path $PSScriptRoot '..\infra\docker-compose.yml'
$archivo  = Join-Path $PSScriptRoot "evidencias\cache-$(Get-Date -Format 'yyyyMMdd-HHmm').md"
$cliente  = 'c0000000-0000-4000-8000-000000000004'
$veces    = 20
$invariante = [Globalization.CultureInfo]::InvariantCulture

$consultas = @(
    @{ Nombre = 'Cliente';  Ruta = "/api/v1/clientes/$cliente";          Clave = "cache:cliente:$cliente" },
    @{ Nombre = 'Facturas'; Ruta = "/api/v1/clientes/$cliente/facturas"; Clave = "cache:facturas:$cliente" },
    @{ Nombre = 'Saldo';    Ruta = "/api/v1/clientes/$cliente/saldo";    Clave = "cache:saldo:$cliente" }
)

# Devuelve el tiempo medido dentro del servicio y comprueba que el origen sea el esperado.
function Get-Tiempo([string]$ruta, [string]$origen) {
    $cabeceras = (curl.exe -s -m 15 -D - -o NUL "http://localhost:8080$ruta") -join "`n"
    if ($cabeceras -notmatch "(?im)^x-cache:\s*$origen") { throw "Se esperaba $origen en $ruta. ¿Está todo encendido?" }
    [void]($cabeceras -match '(?im)^x-tiempo-ms:\s*([\d.]+)')
    [double]::Parse($Matches[1], $invariante)
}

function Clear-Copia([string]$clave) {
    cmd /c "docker compose -f `"$compose`" exec -T redis sh -c `"redis-cli -a `$REDIS_PASSWORD --no-auth-warning del $clave`" >nul 2>&1"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo borrar la clave de Redis' }
}

function Get-Mediana([double[]]$valores) {
    $o = $valores | Sort-Object
    ($o[[math]::Floor(($o.Count - 1) / 2)] + $o[[math]::Floor($o.Count / 2)]) / 2
}

$ErrorActionPreference = 'Stop'
$md = @("# Medición de la caché · $(Get-Date -Format 'yyyy-MM-dd HH:mm')", '',
    "Mediana de $veces consultas por origen. Tiempo medido dentro del servicio (``X-Tiempo-Ms``).", '',
    '| Consulta | PostgreSQL (MISS) | Redis (HIT) | Redis es más rápido |', '|---|---|---|---|')
$bien = $true
foreach ($q in $consultas) {
    # Calentar: las primeras consultas de Java son lentas y alterarían la medición
    foreach ($i in 1..10) { Clear-Copia $q.Clave; [void](Get-Tiempo $q.Ruta 'MISS'); [void](Get-Tiempo $q.Ruta 'HIT') }
    $miss = @(); $hit = @()
    foreach ($i in 1..$veces) {
        Clear-Copia $q.Clave
        $miss += Get-Tiempo $q.Ruta 'MISS'
        $hit  += Get-Tiempo $q.Ruta 'HIT'
    }
    $m = Get-Mediana $miss; $h = Get-Mediana $hit
    if ($h -ge $m) { $bien = $false }
    $linea = [string]::Format($invariante, '| {0} | {1:N2} ms | {2:N2} ms | {3:N1} veces |', $q.Nombre, $m, $h, $m / $h)
    Write-Host $linea
    $md += $linea
}
[IO.File]::WriteAllText($archivo, ($md -join "`n") + "`n", (New-Object System.Text.UTF8Encoding $false))
Write-Host "Evidencia: $archivo"
exit [int](-not $bien)
