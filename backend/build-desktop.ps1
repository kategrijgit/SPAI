# Buduje aplikację SmartPlan AI dla Windows z Javą w środku:
#   target\desktop\SmartPlan AI\SmartPlan AI.exe  oraz  target\desktop\SmartPlan-AI-Windows.zip
# Wymaga JDK 21+ (z narzędziem jpackage). Klucz OpenRouter bierze z OPENROUTER_BUILD_KEY
# albo z pliku .env w głównym folderze repozytorium; wbudowuje go tylko na czas budowania.
$ErrorActionPreference = 'Stop'

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Split-Path -Parent $backendRoot
$keyFile = Join-Path $backendRoot 'src\main\resources\desktop-build.properties'
$appName = 'SmartPlan AI'
$appVersion = if ($env:APP_VERSION) { $env:APP_VERSION } else { '1.0.0' }

function Read-DotEnvValue([string]$Name) {
    $path = Join-Path $repoRoot '.env'
    if (-not (Test-Path -LiteralPath $path)) { return $null }
    $line = Get-Content -LiteralPath $path | Where-Object { $_ -match "^\s*$Name\s*=" } | Select-Object -Last 1
    if (-not $line) { return $null }
    return ($line -replace "^\s*$Name\s*=\s*", '').Trim().Trim('"').Trim("'")
}

$pushed = $false
try {
    $key = if ($env:OPENROUTER_BUILD_KEY) { $env:OPENROUTER_BUILD_KEY } else { Read-DotEnvValue 'OPENROUTER_API_KEY' }
    if ($key -and $key -ne 'replace_with_your_openrouter_api_key') {
        Set-Content -LiteralPath $keyFile -Value "openrouter.key=$key" -Encoding ascii
        Write-Host 'Klucz OpenRouter zostanie wbudowany w aplikacje.'
    } else {
        Write-Host 'Uwaga: brak klucza OpenRouter - aplikacja poprosi o niego w zakladce Ustawienia.'
    }

    if ($env:JAVA_HOME) {
        $jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
    } else {
        $jpackage = (Get-Command jpackage -ErrorAction Stop).Source
    }
    if (-not (Test-Path -LiteralPath $jpackage)) {
        throw 'Nie znaleziono jpackage. Zainstaluj JDK 21+ (np. Temurin) i ustaw JAVA_HOME.'
    }
    $java = Join-Path (Split-Path -Parent $jpackage) 'java.exe'

    Push-Location $backendRoot
    $pushed = $true

    Write-Host 'Buduje i testuje backend...'
    & .\mvnw.cmd -q -B package
    if ($LASTEXITCODE -ne 0) { throw 'Budowanie backendu nie powiodlo sie.' }

    Remove-Item -Recurse -Force 'target\jpackage-input', 'target\desktop' -ErrorAction SilentlyContinue
    New-Item -ItemType Directory 'target\jpackage-input' | Out-Null
    Copy-Item 'target\smartplan.jar' 'target\jpackage-input\'

    # Moduły Javy potrzebne Springowi, HTTPS do OpenRouter i polskim nazwom dni.
    $modules = 'java.se,jdk.unsupported,jdk.localedata,jdk.charsets,jdk.zipfs,jdk.management,jdk.naming.dns,jdk.net'
    if ((& $java --list-modules) -match '^jdk\.crypto\.ec@') { $modules += ',jdk.crypto.ec' }

    & $jpackage --type app-image --name $appName --app-version $appVersion `
        --input 'target\jpackage-input' --main-jar smartplan.jar `
        --java-options '-Dspai.desktop-launch=true' `
        --add-modules $modules `
        --icon 'packaging\icon.ico' `
        --dest 'target\desktop'
    if ($LASTEXITCODE -ne 0) { throw 'jpackage nie powiodl sie.' }

    Compress-Archive -Path "target\desktop\$appName" -DestinationPath 'target\desktop\SmartPlan-AI-Windows.zip' -Force
    Write-Host ''
    Write-Host "Gotowe: $backendRoot\target\desktop\$appName\$appName.exe"
    Write-Host "Archiwum do wyslania: $backendRoot\target\desktop\SmartPlan-AI-Windows.zip"
} finally {
    Remove-Item -LiteralPath $keyFile -ErrorAction SilentlyContinue
    if ($pushed) { Pop-Location }
}
