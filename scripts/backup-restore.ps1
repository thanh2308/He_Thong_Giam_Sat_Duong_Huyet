param([string]$DockerExecutable='docker.exe',[string]$OutputDirectory='data/backups',[switch]$VerifyRestore)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$output=[IO.Path]::GetFullPath((Join-Path $root $OutputDirectory))
if(-not $output.StartsWith($root+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)){throw 'Backup output must stay inside the project'}
New-Item -ItemType Directory -Force -Path $output | Out-Null
$docker=(Get-Command $DockerExecutable -ErrorAction Stop).Source
$compose=@('compose','-p','glucocare-validation','-f',(Join-Path $root 'compose.yml'),'-f',(Join-Path $root 'compose.validation.yml'))
$suffix=[Guid]::NewGuid().ToString('N')
$containerFile="/tmp/glucocare-$suffix.dump"
$archive=Join-Path $output "glucocare-$suffix.dump"
$testDb="glucocare_restore_$suffix"
function RunDocker([string[]]$Arguments){& $docker @Arguments;if($LASTEXITCODE -ne 0){throw "Docker command failed: $($Arguments[0])"}}
try {
    # pg_dump runs inside PostgreSQL; secrets never become host command arguments.
    RunDocker ($compose+@('exec','-T','postgres','sh','-c',('pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f '+$containerFile)))
    RunDocker ($compose+@('cp',"postgres:$containerFile",$archive))
    if((Get-Item -LiteralPath $archive).Length -eq 0){throw 'Empty backup'}
    $verified=$false
    if($VerifyRestore){
        # Always create a fresh random database. Never drop/overwrite an existing database.
        RunDocker ($compose+@('exec','-T','postgres','sh','-c',('createdb -U "$POSTGRES_USER" '+$testDb)))
        RunDocker ($compose+@('exec','-T','postgres','sh','-c',('pg_restore -U "$POSTGRES_USER" --exit-on-error -d '+$testDb+' '+$containerFile)))
        $counts=& $docker @compose exec -T postgres sh -c ('psql -U "$POSTGRES_USER" -d '+$testDb+' -At -c "SELECT COUNT(*) FROM flyway_schema_history; SELECT COUNT(*) FROM users; SELECT COUNT(*) FROM glucose_readings;"')
        if($LASTEXITCODE -ne 0){throw 'Restored database query failed'}
        $sourceCounts=& $docker @compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -c "SELECT COUNT(*) FROM flyway_schema_history; SELECT COUNT(*) FROM users; SELECT COUNT(*) FROM glucose_readings;"'
        if($LASTEXITCODE -ne 0){throw 'Source database query failed'}
        if(($counts -join ',') -ne ($sourceCounts -join ',')){throw 'Counts differ: stop demo writes and repeat the restore drill'}
        $verified=$true
    }
    $report=[ordered]@{created_at=[DateTime]::UtcNow.ToString('o');archive=[IO.Path]::GetFileName($archive);sha256=(Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash;restore_verified=$verified;verification_database=if($VerifyRestore){$testDb}else{$null};note='Contains demo health data and session hashes; store privately. Verification DB is retained; no database was dropped.'}
    $report | ConvertTo-Json | Set-Content -LiteralPath ($archive+'.json') -Encoding UTF8
    Write-Output "Backup saved: $archive; restore verified: $verified"
} finally {
    & $docker @compose exec -T postgres rm -f $containerFile
}
