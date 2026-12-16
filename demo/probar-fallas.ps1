# Apaga cada pieza de Festiva, comprueba qué falla y qué sigue, la enciende y guarda la evidencia.
# Uso (con todo encendido):  powershell -ExecutionPolicy Bypass -File demo\probar-fallas.ps1
# Registra pagos de 1 centavo en una factura del cliente ...006 para comprobar los pagos.

$compose  = Join-Path $PSScriptRoot '..\infra\docker-compose.yml'
$carpeta  = Join-Path $PSScriptRoot 'evidencias'
$temporal = Join-Path $env:TEMP "festiva-$PID"
$gateway  = 'http://localhost:8080'
$enCache  = 'c0000000-0000-4000-8000-000000000006'   # se consulta antes de apagar: queda en Redis
$sinCache = 'c0000000-0000-4000-8000-000000000009'   # se borra de Redis antes de apagar
$factura  = 'f0000000-0000-4000-8000-000000000012'
$utf8     = New-Object System.Text.UTF8Encoding $false
$filas    = New-Object System.Collections.ArrayList
$ejemplos = New-Object System.Collections.ArrayList
$tiempos  = New-Object System.Collections.ArrayList

function Invoke-Compose([string]$orden) {
    cmd /c "docker compose -f `"$compose`" $orden >nul 2>&1"
    if ($LASTEXITCODE -ne 0) { throw "Falló: docker compose $orden" }
}

# Hace una solicitud y devuelve código, tiempo, X-Cache y la pieza que falta.
function Invoke-Festiva([string]$ruta, [string]$base = $gateway, [switch]$pago) {
    $opciones = @('-s', '-m', '15', '-D', "$temporal\cabeceras", '-o', "$temporal\cuerpo", '-w', '%{http_code} %{time_total}')
    if ($pago) {
        $cuerpo = '{"facturaId":"' + $factura + '","montoCentavos":1,"metodo":"TARJETA"}'
        [IO.File]::WriteAllText("$temporal\pago.json", $cuerpo, $utf8)
        $opciones += @('-X', 'POST', '-H', 'Content-Type: application/json',
            '-H', "Idempotency-Key: falla-$([guid]::NewGuid())", '--data-binary', "@$temporal\pago.json")
    }
    Remove-Item "$temporal\cabeceras", "$temporal\cuerpo" -ErrorAction SilentlyContinue
    $partes = (curl.exe @opciones "$base$ruta") -split ' '
    $texto = ''; $cache = ''; $falta = ''
    if (Test-Path "$temporal\cuerpo") { $texto = [IO.File]::ReadAllText("$temporal\cuerpo", $utf8) }
    if (Test-Path "$temporal\cabeceras") {
        if ((Get-Content "$temporal\cabeceras" -Raw) -match '(?im)^x-cache:\s*(\w+)') { $cache = $Matches[1] }
    }
    if ($texto -match '"pieza":"([^"]+)"') { $falta = $Matches[1] }
    [pscustomobject]@{
        Codigo = [int]$partes[0]; Cache = $cache; Pieza = $falta; Cuerpo = $texto
        Ms     = [int]([double]::Parse($partes[1], [Globalization.CultureInfo]::InvariantCulture) * 1000)
    }
}

# Compara una respuesta con lo esperado y la anota en la evidencia.
function Test-Funcion([string]$apagada, [string]$nombre, $r, [int]$codigo, [string]$falta = '', [string]$cache = '') {
    $bien = $r.Codigo -eq $codigo -and $r.Pieza -eq $falta -and $r.Ms -lt 5000 -and (-not $cache -or $r.Cache -eq $cache)
    $esperado = (@($codigo, $cache, $falta) | Where-Object { $_ }) -join ' '
    $obtenido = (@($r.Codigo, $r.Cache, $r.Pieza) | Where-Object { $_ }) -join ' '
    if ($codigo -eq 0) { $esperado = 'sin conexión'; if ($r.Codigo -eq 0) { $obtenido = 'sin conexión' } }
    Add-Fila $apagada $nombre $esperado $obtenido $r.Ms $bien
    if ($falta -and -not ($ejemplos | Where-Object { $_.Apagada -eq $apagada })) {
        [void]$ejemplos.Add([pscustomobject]@{ Apagada = $apagada; Cuerpo = $r.Cuerpo })
    }
}

function Add-Fila($apagada, $nombre, $esperado, $obtenido, $ms, $bien) {
    $marca = if ($bien) { 'OK' } else { 'NO COINCIDE' }
    [void]$filas.Add([pscustomobject]@{ Apagada = $apagada; Funcion = $nombre; Esperado = $esperado; Obtenido = $obtenido; Ms = $ms; Resultado = $marca })
    $color = if ($bien) { 'Green' } else { 'Red' }
    Write-Host ('  {0,-34} {1,-26} {2,5} ms  {3}' -f $nombre, $obtenido, $ms, $marca) -ForegroundColor $color
}

function Get-Saldo { if ((Invoke-Festiva "/api/v1/clientes/$enCache/saldo").Cuerpo -match '"saldoCentavos":(\d+)') { $Matches[1] } }

# Deja al cliente ...006 en caché y al ...009 fuera de ella.
function Initialize-Cache {
    $claves = foreach ($c in $enCache, $sinCache) { "cache:cliente:$c cache:facturas:$c cache:saldo:$c" }
    Invoke-Compose "exec -T redis sh -c `"redis-cli -a `$REDIS_PASSWORD --no-auth-warning del $($claves -join ' ')`""
    foreach ($i in 1, 2) { [void](Invoke-Festiva "/api/v1/clientes/$enCache/estado-cuenta") }
}

# Espera hasta que todas las funciones respondan y Redis vuelva a guardar copias.
function Wait-Recuperacion([string]$pieza) {
    $reloj = [Diagnostics.Stopwatch]::StartNew()
    while ($reloj.Elapsed.TotalSeconds -lt 90) {
        $r = Invoke-Festiva "/api/v1/clientes/$enCache/estado-cuenta"
        $c = Invoke-Festiva "/api/v1/clientes/$sinCache"
        if ($r.Codigo -eq 200 -and $r.Cache -eq 'HIT' -and $c.Codigo -eq 200 -and (Invoke-Festiva '/api/v1/pagos' -pago).Codigo -eq 201) {
            $segundos = [math]::Round($reloj.Elapsed.TotalSeconds, 1)
            [void]$tiempos.Add([pscustomobject]@{ Pieza = $pieza; Segundos = $segundos; Bien = $segundos -lt 60 })
            Write-Host "  Se recuperó en $segundos s" -ForegroundColor Cyan
            return
        }
        Start-Sleep -Milliseconds 500
    }
    [void]$tiempos.Add([pscustomobject]@{ Pieza = $pieza; Segundos = 'más de 90'; Bien = $false })
    Write-Host '  No se recuperó en 90 s' -ForegroundColor Red
}

function Test-Falla([string]$pieza, [scriptblock]$pruebas) {
    Write-Host "`nApagando $pieza" -ForegroundColor Yellow
    Initialize-Cache
    Invoke-Compose "stop $pieza"
    & $pruebas $pieza
    Invoke-Compose "start $pieza"
    Wait-Recuperacion $pieza
}

New-Item -ItemType Directory -Force $temporal, $carpeta | Out-Null
$c = "/api/v1/clientes/$enCache"
$n = "/api/v1/clientes/$sinCache"

# Calentar: la primera consulta de Java es lenta. También confirma que todo esté encendido.
Write-Host 'Comprobando que todo esté encendido...'
for ($i = 0; $i -lt 20; $i++) {
    $listo = (Invoke-Festiva "$c/estado-cuenta").Codigo -eq 200
    if ($listo) { break }
    Start-Sleep 1
}
if (-not $listo) {
    Write-Host 'Festiva no responde. Primero ejecuta en infra: docker compose up -d --wait' -ForegroundColor Red
    Remove-Item -Recurse -Force $temporal
    exit 2
}

try {
    Test-Falla 'identity-service' {
        param($p)
        Test-Funcion $p 'Cliente'          (Invoke-Festiva $c) 503 $p
        Test-Funcion $p 'Estado de cuenta' (Invoke-Festiva "$c/estado-cuenta") 503 $p
        Test-Funcion $p 'Facturas'         (Invoke-Festiva "$c/facturas") 200
        Test-Funcion $p 'Saldo'            (Invoke-Festiva "$c/saldo") 200
        Test-Funcion $p 'Pago'             (Invoke-Festiva '/api/v1/pagos' -pago) 201
    }
    Test-Falla 'payment-service' {
        param($p)
        Test-Funcion $p 'Facturas'         (Invoke-Festiva "$c/facturas") 503 $p
        Test-Funcion $p 'Saldo'            (Invoke-Festiva "$c/saldo") 503 $p
        Test-Funcion $p 'Estado de cuenta' (Invoke-Festiva "$c/estado-cuenta") 503 $p
        Test-Funcion $p 'Pago'             (Invoke-Festiva '/api/v1/pagos' -pago) 503 $p
        Test-Funcion $p 'Cliente'          (Invoke-Festiva $c) 200
    }
    Test-Falla 'postgres' {
        param($p)
        Test-Funcion $p 'Cliente en caché'          (Invoke-Festiva $c) 200 '' 'HIT'
        Test-Funcion $p 'Estado de cuenta en caché' (Invoke-Festiva "$c/estado-cuenta") 200 '' 'HIT'
        Test-Funcion $p 'Cliente sin caché'         (Invoke-Festiva $n) 503 $p
        Test-Funcion $p 'Facturas sin caché'        (Invoke-Festiva "$n/facturas") 503 $p
        Test-Funcion $p 'Saldo sin caché'           (Invoke-Festiva "$n/saldo") 503 $p
        Test-Funcion $p 'Pago'                      (Invoke-Festiva '/api/v1/pagos' -pago) 503 $p
    }
    Test-Falla 'redis' {
        param($p)
        $antes = Get-Saldo
        Test-Funcion $p 'Cliente'          (Invoke-Festiva $c) 200 '' 'MISS'
        Test-Funcion $p 'Facturas'         (Invoke-Festiva "$c/facturas") 200 '' 'MISS'
        Test-Funcion $p 'Saldo'            (Invoke-Festiva "$c/saldo") 200 '' 'MISS'
        Test-Funcion $p 'Estado de cuenta' (Invoke-Festiva "$c/estado-cuenta") 200 '' 'MISS'
        Test-Funcion $p 'Pago'             (Invoke-Festiva '/api/v1/pagos' -pago) 503 $p
        $despues = Get-Saldo
        Add-Fila $p 'Saldo tras el pago rechazado' "$antes" "$despues" 0 ($antes -and $antes -eq $despues)
    }
    Test-Falla 'api-gateway' {
        param($p)
        Test-Funcion $p 'Entrada única (8080)'    (Invoke-Festiva $c) 0
        Test-Funcion $p 'identity directo (8081)' (Invoke-Festiva $c 'http://localhost:8081') 200
        Test-Funcion $p 'payment directo (8085)'  (Invoke-Festiva "$c/saldo" 'http://localhost:8085') 200
    }
}
finally {
    # Pase lo que pase, todo queda encendido.
    Invoke-Compose 'start'
    Remove-Item -Recurse -Force $temporal -ErrorAction SilentlyContinue
}

$malas = @($filas | Where-Object { $_.Resultado -ne 'OK' }).Count + @($tiempos | Where-Object { -not $_.Bien }).Count
$fecha = Get-Date
$md = @("# Evidencia de fallas · $($fecha.ToString('yyyy-MM-dd HH:mm'))", '',
    "Generada por ``demo/probar-fallas.ps1``. Diferencias con lo esperado: **$malas**.", '',
    '| Pieza apagada | Función | Esperado | Obtenido | Tiempo | Resultado |', '|---|---|---|---|---|---|')
$md += $filas | ForEach-Object { "| $($_.Apagada) | $($_.Funcion) | $($_.Esperado) | $($_.Obtenido) | $($_.Ms) ms | $($_.Resultado) |" }
$md += @('', '## Recuperación al encender', '', '| Pieza | Segundos |', '|---|---|')
$md += $tiempos | ForEach-Object { "| $($_.Pieza) | $($_.Segundos) |" }
$md += @('', '## Respuesta de error de cada falla', '')
$md += $ejemplos | ForEach-Object { "**$($_.Apagada)**", '', '```json', $_.Cuerpo, '```', '' }
$archivo = Join-Path $carpeta "fallas-$($fecha.ToString('yyyyMMdd-HHmm')).md"
[IO.File]::WriteAllText($archivo, (($md -join "`n").TrimEnd() + "`n"), $utf8)

Write-Host "`nDiferencias con lo esperado: $malas" -ForegroundColor $(if ($malas) { 'Red' } else { 'Green' })
Write-Host "Evidencia: $archivo"
exit [int]($malas -gt 0)
