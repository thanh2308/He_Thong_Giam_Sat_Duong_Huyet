param([int]$Port=5181,[string]$BackendUrl='http://127.0.0.1:8088',[switch]$Stop)
$ErrorActionPreference='Stop'
if($Port -lt 1024 -or $Port -gt 65535) {throw 'Choose a port between 1024 and 65535'}
if($BackendUrl -notmatch '^http://(127\.0\.0\.1|localhost):[0-9]{2,5}$') {throw 'Validation proxy must use a local HTTP Backend URL'}
$projectDirectory=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$runtimeDirectory=Join-Path $projectDirectory '.cache/nginx/nginx-1.28.0'
$binary=Join-Path $runtimeDirectory 'nginx.exe'
if(-not(Test-Path -LiteralPath $binary)) {
    New-Item -ItemType Directory -Force -Path (Join-Path $projectDirectory '.cache/nginx') | Out-Null
    $archivePath=Join-Path $projectDirectory '.cache/nginx/nginx-1.28.0.zip'
    Invoke-WebRequest -UseBasicParsing -Uri 'https://nginx.org/download/nginx-1.28.0.zip' -OutFile $archivePath
    Expand-Archive -LiteralPath $archivePath -DestinationPath (Join-Path $projectDirectory '.cache/nginx') -Force
}
$prefix=$runtimeDirectory.Replace('\','/')+'/'
$arguments=@('-p',$prefix,'-c','conf/glucocare-validation.conf')
if($Stop) {& $binary @arguments -s quit;exit $LASTEXITCODE}
if(-not(Test-Path -LiteralPath (Join-Path $projectDirectory 'doctor-web/dist/index.html'))) {throw 'Build doctor-web before starting the proxy'}
$server=[IO.File]::ReadAllText((Join-Path $projectDirectory 'doctor-web/nginx.conf'))
$dist=(Join-Path $projectDirectory 'doctor-web/dist').Replace('\','/')
$server=$server.Replace('listen 8080;',"listen 127.0.0.1:$Port;").Replace('root /usr/share/nginx/html;',"root `"$dist`";").Replace('http://backend:8080',$BackendUrl)
$configuration="worker_processes 1;`nevents { worker_connections 128; }`nhttp { include mime.types; default_type application/octet-stream;`n$server`n}`n"
[IO.File]::WriteAllText((Join-Path $runtimeDirectory 'conf/glucocare-validation.conf'),$configuration,[Text.UTF8Encoding]::new($false))
& $binary @arguments -t
if($LASTEXITCODE -ne 0) {throw 'Nginx configuration validation failed'}
$pidPath=Join-Path $runtimeDirectory 'logs/nginx.pid'
$pidText=if(Test-Path -LiteralPath $pidPath){[IO.File]::ReadAllText($pidPath).Trim()}else{''}
if($pidText -match '^[1-9][0-9]*$' -and (Get-Process -Id ([int]$pidText) -ErrorAction SilentlyContinue)) {
    & $binary @arguments -s reload
    if($LASTEXITCODE -ne 0){throw 'Nginx reload failed'}
} else {Start-Process -FilePath $binary -ArgumentList $arguments -WorkingDirectory $runtimeDirectory -WindowStyle Hidden}
Write-Output "Validation proxy: http://127.0.0.1:$Port -> $BackendUrl"
Write-Output 'Uses the production server block with local listen/root/upstream adaptations; does not validate Docker DNS or container networking.'
