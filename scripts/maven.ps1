$ErrorActionPreference = 'Stop'
$mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($mavenCommand) {
    $mavenExecutable = $mavenCommand.Source
} else {
    $wrapperDirectory = Join-Path $env:USERPROFILE '.m2/wrapper/dists'
    if (Test-Path -LiteralPath $wrapperDirectory) {
        $mavenExecutable = Get-ChildItem -LiteralPath $wrapperDirectory -Filter mvn.cmd -Recurse -File | Select-Object -First 1 -ExpandProperty FullName
    }
}
if (-not $mavenExecutable) { throw 'Maven 3.9+ is required. Install Maven and add its bin directory to PATH.' }
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/java.exe'))) {
    $jdkDirectory = 'C:/Program Files/Java/jdk-17'
    if (Test-Path -LiteralPath $jdkDirectory) { $env:JAVA_HOME = $jdkDirectory }
}
& $mavenExecutable @args
exit $LASTEXITCODE
