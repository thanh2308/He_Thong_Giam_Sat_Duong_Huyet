param([string]$DockerExecutable='docker.exe')
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$docker=(Get-Command $DockerExecutable -ErrorAction Stop).Source
$compose=@('compose','-p','glucocare-validation','-f',(Join-Path $root 'compose.yml'),'-f',(Join-Path $root 'compose.validation.yml'))
function Config([string]$Name,[string]$Default){
    $existing=[Environment]::GetEnvironmentVariable($Name);if($existing){return $existing}
    $match=Get-Content -LiteralPath (Join-Path $root '.env') | Where-Object {$_ -match "^$Name="} | Select-Object -First 1
    if(-not $match){return $Default}
    $value=$match.Substring($Name.Length+1).Trim()
    if($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))){$value=$value.Substring(1,$value.Length-2)}
    return $value
}
$database='glucocare_test_'+[Guid]::NewGuid().ToString('N')
& $docker @compose exec -T postgres sh -c ('createdb -U "$POSTGRES_USER" '+$database)
if($LASTEXITCODE -ne 0){throw 'Could not create an isolated PostgreSQL test database'}
$before=@{};foreach($key in @('TEST_DATABASE_URL','TEST_DATABASE_USER','TEST_DATABASE_PASSWORD')){$before[$key]=[Environment]::GetEnvironmentVariable($key)}
try{
    $env:TEST_DATABASE_URL="jdbc:postgresql://127.0.0.1:55432/$database"
    $env:TEST_DATABASE_USER=Config 'POSTGRES_USER' 'glucocare'
    $env:TEST_DATABASE_PASSWORD=Config 'POSTGRES_PASSWORD' ''
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'scripts/maven.ps1') -f (Join-Path $root 'backend/pom.xml') test
    if($LASTEXITCODE -ne 0){throw 'PostgreSQL acceptance tests failed'}
    $output=Join-Path $root '.cache/release/junit-postgres';New-Item -ItemType Directory -Force -Path $output | Out-Null
    Copy-Item -Path (Join-Path $root 'backend/target/surefire-reports/TEST-*.xml') -Destination $output -Force
    [ordered]@{at=[DateTime]::UtcNow.ToString('o');database=$database;url=$env:TEST_DATABASE_URL;result='PASS';note='Fresh test database retained; no demo database overwritten. Password not included.'} | ConvertTo-Json | Set-Content (Join-Path $output 'run.json') -Encoding UTF8
}finally{foreach($key in $before.Keys){[Environment]::SetEnvironmentVariable($key,$before[$key])}}
