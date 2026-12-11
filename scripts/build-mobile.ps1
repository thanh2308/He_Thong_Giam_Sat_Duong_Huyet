param(
    [string]$ApiUrl='http://10.0.2.2:8089/api/v1',
    [ValidatePattern('^(arm64-v8a|x86_64)(,(arm64-v8a|x86_64))*$')][string]$Architectures='arm64-v8a,x86_64',
    [switch]$AllowDemoHttp
)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$uri=[Uri]$ApiUrl
if($uri.Scheme -ne 'https' -and -not $AllowDemoHttp){throw 'Use HTTPS or explicitly pass -AllowDemoHttp for a labelled local test build'}
if($uri.Scheme -eq 'http' -and $uri.Host -notin @('10.0.2.2','localhost','127.0.0.1') -and $uri.Host -notmatch '^192\.168\.' -and $uri.Host -notmatch '^10\.'){throw 'HTTP demo builds are restricted to local/LAN addresses'}
$oldLocation=Get-Location;$previousApi=$env:EXPO_PUBLIC_API_URL;$previousJava=$env:JAVA_HOME
try {
    Set-Location (Join-Path $root 'mobile-app')
    $env:EXPO_PUBLIC_API_URL=$ApiUrl
    if(-not $env:JAVA_HOME){$env:JAVA_HOME='C:/Program Files/Java/jdk-17'}
    if(-not $env:ANDROID_HOME){$env:ANDROID_HOME=Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
    & npx.cmd expo prebuild --platform android --no-install
    if($LASTEXITCODE -ne 0){throw 'Expo prebuild failed'}
    if($AllowDemoHttp){
        $manifest=Join-Path (Get-Location) 'android/app/src/main/AndroidManifest.xml'
        [xml]$xml=Get-Content -LiteralPath $manifest -Raw
        $xml.manifest.application.SetAttribute('usesCleartextTraffic','http://schemas.android.com/apk/res/android','true') | Out-Null
        $xml.Save($manifest)
    }
    $properties=Join-Path (Get-Location) 'android/gradle.properties'
    $text=Get-Content -LiteralPath $properties -Raw
    $text=[regex]::Replace($text,'(?m)^org.gradle.jvmargs=.*$','org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=768m')
    [IO.File]::WriteAllText($properties,$text,[Text.UTF8Encoding]::new($false))
    Set-Location android
    & ./gradlew.bat assembleRelease "-PreactNativeArchitectures=$Architectures" --max-workers=2 --no-daemon
    if($LASTEXITCODE -ne 0){throw 'Android release test build failed'}
    $output=Join-Path $root 'output/mobile';New-Item -ItemType Directory -Force -Path $output | Out-Null
    $apk=Join-Path $output 'GlucoCare-demo.apk'
    Copy-Item -LiteralPath 'app/build/outputs/apk/release/app-release.apk' -Destination $apk -Force
    [ordered]@{built_at=[DateTime]::UtcNow.ToString('o');api_url=$ApiUrl;architectures=$Architectures;demo_cleartext=[bool]$AllowDemoHttp;signing='Android template debug key: test distribution only';sha256=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash} | ConvertTo-Json | Set-Content -LiteralPath ($apk+'.json') -Encoding UTF8
    Write-Output "Test APK: $apk"
} finally {
    $env:EXPO_PUBLIC_API_URL=$previousApi;$env:JAVA_HOME=$previousJava;Set-Location $oldLocation
}
