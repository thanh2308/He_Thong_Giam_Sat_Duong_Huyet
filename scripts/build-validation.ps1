param([double]$MinimumFreeGB=6,[double]$StopBelowGB=2,[ValidatePattern('^[A-Za-z]$')][string]$DockerDrive='C',[string]$DockerExecutable='docker.exe')
$ErrorActionPreference='Stop'
$projectDirectory=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
if($StopBelowGB -lt 1 -or $MinimumFreeGB -lt $StopBelowGB+2){throw 'Reserve at least 1 GB and start with at least 2 GB more than the stop threshold'}
if([IO.DriveInfo]::new($DockerDrive).AvailableFreeSpace -lt $MinimumFreeGB*1GB){throw "Docker build requires at least $MinimumFreeGB GB free on drive $DockerDrive"}
$dockerExecutable=(Get-Command $DockerExecutable -ErrorAction Stop).Source
$arguments=@('compose','-p','glucocare-validation','-f','compose.yml','-f','compose.validation.yml','up','--build','-d')
$buildProcess=Start-Process -FilePath $dockerExecutable -ArgumentList $arguments -WorkingDirectory $projectDirectory -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectDirectory 'docker-validation.log') -RedirectStandardError (Join-Path $projectDirectory 'docker-validation-errors.log')
# Keep the process handle open while polling. Windows PowerShell can otherwise
# return a null ExitCode for a process that exits before WaitForExit is called.
$null=$buildProcess.Handle
while(-not $buildProcess.HasExited){
    if([IO.DriveInfo]::new($DockerDrive).AvailableFreeSpace -lt $StopBelowGB*1GB){
        Stop-Process -Id $buildProcess.Id
        # Closing the CLI alone may leave BuildKit writing a layer. Stop Desktop
        # only when its running containers all belong to this validation project.
        $running=@(& $dockerExecutable ps --format '{{.Names}}')
        if($LASTEXITCODE -eq 0 -and @($running | Where-Object {$_ -and -not $_.StartsWith('glucocare-validation-')}).Count -eq 0){& $dockerExecutable desktop stop}
        throw "Stopped validation because drive $DockerDrive is below its reserve. No images, volumes or unrelated files were deleted."
    }
    Start-Sleep -Seconds 3
    $buildProcess.Refresh()
}
$buildProcess.WaitForExit()
if($buildProcess.ExitCode -ne 0){Get-Content (Join-Path $projectDirectory 'docker-validation-errors.log') -Tail 20;throw 'Docker validation build failed; inspect logs'}
Write-Output 'Docker validation services started. Verify readiness and run HTTP/proxy checks before accepting deployment.'
