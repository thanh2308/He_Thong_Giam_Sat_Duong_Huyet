param([ValidateRange(1,3600)][int]$ReadyTimeoutSeconds=180,[string]$DockerExecutable='docker.exe')
$ErrorActionPreference='Stop'
$projectDirectory=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$dockerCommand=Get-Command $DockerExecutable -ErrorAction SilentlyContinue
if(-not $dockerCommand){throw 'Docker CLI is required. Set -DockerExecutable or add the Docker resources/bin directory to PATH.'}
$dockerExecutable=$dockerCommand.Source
$previousApi=$env:API_URL
$previousProxy=$env:PROXY_URL
$previousLocation=Get-Location
try {
    Set-Location -LiteralPath $projectDirectory
    $deadline=[DateTime]::UtcNow.AddSeconds($ReadyTimeoutSeconds)
    $ready=$false
    while([DateTime]::UtcNow -lt $deadline){
        try {
            $health=Invoke-RestMethod 'http://127.0.0.1:8089/actuator/health' -TimeoutSec 5
            if($health.status -eq 'UP'){$ready=$true;break}
        } catch { }
        Start-Sleep -Seconds 2
    }
    if(-not $ready){throw 'Validation backend did not become healthy before the timeout. Inspect Compose logs.'}
    & $dockerExecutable compose -p glucocare-validation -f compose.yml -f compose.validation.yml exec -T web nginx -t
    if($LASTEXITCODE -ne 0){throw 'Container Nginx configuration check failed'}
    $env:PROXY_URL='http://127.0.0.1:5180'
    & node scripts/check-proxy.mjs
    if($LASTEXITCODE -ne 0){throw 'Container proxy checks failed'}
    foreach($api in @('http://127.0.0.1:8089/api/v1','http://127.0.0.1:5180/api/v1')){
        $env:API_URL=$api
        foreach($script in @('scripts/smoke.mjs','scripts/admin-smoke.mjs')){
            Write-Output "Running $script against $api"
            & node $script
            if($LASTEXITCODE -ne 0){throw "$script failed against $api"}
        }
    }
    # OpenAPI is exposed by Spring directly; Nginx only proxies /api/.
    $env:API_URL='http://127.0.0.1:8089'
    & node scripts/check-openapi.mjs
    if($LASTEXITCODE -ne 0){throw 'OpenAPI checks failed'}
    Write-Output 'PASS Compose readiness, container Nginx, proxy, HTTP workflows and OpenAPI'
} finally {
    $env:API_URL=$previousApi
    $env:PROXY_URL=$previousProxy
    Set-Location -LiteralPath $previousLocation
}
