param(
    [switch]$SkipOpenRouterPrompt,
    # Uruchom z bazą PostgreSQL (docker compose up -d) zamiast lokalnej H2.
    [switch]$Postgres
)

$ErrorActionPreference = 'Stop'
$backendRoot = $PSScriptRoot
$secretsDirectory = Join-Path $backendRoot '.local-secrets'
$jwtSecretFile = Join-Path $secretsDirectory 'jwt-secret.dpapi'
$openRouterKeyFile = Join-Path $secretsDirectory 'openrouter-key.dpapi'
$dotenvFile = Join-Path (Split-Path $backendRoot -Parent) '.env'
$jarPath = Join-Path $backendRoot 'target\backend-0.0.1-SNAPSHOT.jar'

function Save-ProtectedSecret {
    param(
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][Security.SecureString]$Secret
    )

    $encrypted = ConvertFrom-SecureString -SecureString $Secret
    [IO.File]::WriteAllText($Path, $encrypted, [Text.UTF8Encoding]::new($false))
}

function Read-ProtectedSecret {
    param([Parameter(Mandatory = $true)][string]$Path)

    $encrypted = [IO.File]::ReadAllText($Path)
    $secureSecret = ConvertTo-SecureString -String $encrypted
    $pointer = [IntPtr]::Zero
    try {
        $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureSecret)
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    }
    finally {
        if ($pointer -ne [IntPtr]::Zero) {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
        }
        $secureSecret.Dispose()
    }
}

function Read-DotEnvValue {
    param(
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][string]$Name
    )

    if (-not (Test-Path -LiteralPath $Path)) {
        return $null
    }

    $pattern = '^\s*' + [regex]::Escape($Name) + '\s*=\s*(.*?)\s*$'
    foreach ($line in [IO.File]::ReadAllLines($Path)) {
        if ($line -match '^\s*(#|$)') {
            continue
        }
        if ($line -match $pattern) {
            $value = $Matches[1]
            if ($value.Length -ge 2 -and
                (($value.StartsWith('"') -and $value.EndsWith('"')) -or
                 ($value.StartsWith("'") -and $value.EndsWith("'")))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            return $value
        }
    }

    return $null
}

New-Item -ItemType Directory -Path $secretsDirectory -Force | Out-Null

if (-not (Test-Path -LiteralPath $jwtSecretFile)) {
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $secretBytes = [byte[]]::new(32)
    try {
        $random.GetBytes($secretBytes)
        $jwtSecret = [Convert]::ToBase64String($secretBytes)
        $jwtSecure = ConvertTo-SecureString -String $jwtSecret -AsPlainText -Force
        Save-ProtectedSecret -Path $jwtSecretFile -Secret $jwtSecure
        $jwtSecure.Dispose()
    }
    finally {
        [Array]::Clear($secretBytes, 0, $secretBytes.Length)
        $random.Dispose()
    }
}

$env:JWT_SECRET = Read-ProtectedSecret -Path $jwtSecretFile

$dotenvOpenRouterKey = Read-DotEnvValue -Path $dotenvFile -Name 'OPENROUTER_API_KEY'
if ($dotenvOpenRouterKey -eq 'replace_with_your_openrouter_api_key') {
    $dotenvOpenRouterKey = $null
}
if (-not [string]::IsNullOrWhiteSpace($dotenvOpenRouterKey)) {
    $env:OPENROUTER_API_KEY = $dotenvOpenRouterKey
}
elseif (Test-Path -LiteralPath $openRouterKeyFile) {
    $env:OPENROUTER_API_KEY = Read-ProtectedSecret -Path $openRouterKeyFile
}
elseif (-not $SkipOpenRouterPrompt) {
    Write-Host 'Ключ OpenRouter вводится скрыто и хранится зашифрованным для этой учётной записи Windows.'
    $openRouterSecure = Read-Host 'Вставь ключ OpenRouter (Enter — продолжить без генерации ИИ)' -AsSecureString
    if ($openRouterSecure.Length -gt 0) {
        Save-ProtectedSecret -Path $openRouterKeyFile -Secret $openRouterSecure
        $pointer = [IntPtr]::Zero
        try {
            $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($openRouterSecure)
            $env:OPENROUTER_API_KEY = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
        }
        finally {
            if ($pointer -ne [IntPtr]::Zero) {
                [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
            }
            $openRouterSecure.Dispose()
        }
    }
}

if (-not $env:OPENROUTER_API_KEY) {
    Remove-Item Env:\OPENROUTER_API_KEY -ErrorAction SilentlyContinue
    Write-Warning 'OPENROUTER_API_KEY не задан. Backend запустится, но генерация планов ИИ будет недоступна.'
}

$springProfile = 'local'
if ($Postgres) {
    $springProfile = 'postgres'
    $dbPassword = Read-DotEnvValue -Path $dotenvFile -Name 'DB_PASSWORD'
    if ([string]::IsNullOrWhiteSpace($dbPassword) -or $dbPassword -eq 'change_me') {
        throw 'Ustaw DB_PASSWORD w pliku .env (obok .env.example) i uruchom bazę: docker compose up -d'
    }
    $env:DB_PASSWORD = $dbPassword
}

$javaPath = $null
if ($env:JAVA_HOME) {
    $javaPath = Join-Path $env:JAVA_HOME 'bin\java.exe'
}
if (-not $javaPath -or -not (Test-Path -LiteralPath $javaPath)) {
    $javaCommand = Get-Command java -ErrorAction SilentlyContinue
    if ($javaCommand) {
        $javaPath = $javaCommand.Source
    }
}
if (-not $javaPath -or -not (Test-Path -LiteralPath $javaPath)) {
    $javaPath = 'D:\bin\java.exe'
}
if (-not (Test-Path -LiteralPath $javaPath)) {
    throw 'Nie znaleziono java.exe. Zainstaluj Javę 21 i ustaw JAVA_HOME albo dodaj java do PATH.'
}
if (-not (Test-Path -LiteralPath $jarPath)) {
    throw "Не найден backend JAR: $jarPath. Сначала собери проект командой .\mvnw.cmd '-Dmaven.test.skip=true' package."
}

Write-Host "Uruchamiam backend (profil: $springProfile) na http://127.0.0.1:8080. Zatrzymanie: Ctrl+C."
Push-Location $backendRoot
try {
    & $javaPath -jar $jarPath "--spring.profiles.active=$springProfile"
    exit $LASTEXITCODE
}
finally {
    Remove-Item Env:\JWT_SECRET -ErrorAction SilentlyContinue
    Remove-Item Env:\OPENROUTER_API_KEY -ErrorAction SilentlyContinue
    Remove-Item Env:\DB_PASSWORD -ErrorAction SilentlyContinue
    Pop-Location
}
