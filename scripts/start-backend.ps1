# CampusPrésence — Démarrage du Backend (profil dev, PostgreSQL local)
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $repoRoot 'backend'
if (-not (Test-Path (Join-Path $backendDir 'pom.xml'))) {
    throw "Répertoire backend invalide : pom.xml introuvable dans $backendDir."
}
Set-Location $backendDir

if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $defaultJdk = 'C:\Program Files\Java\jdk-21.0.12'
    if (Test-Path (Join-Path $defaultJdk 'bin\java.exe')) {
        $env:JAVA_HOME = $defaultJdk
    } else {
        throw "Java 21 introuvable. Définissez JAVA_HOME avant de relancer."
    }
}
$env:Path = "$($env:JAVA_HOME)\bin;$env:Path"

function Test-TcpPort([string]$TargetHost, [int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect($TargetHost, $Port, $null, $null)
        $connected = $iar.AsyncWaitHandle.WaitOne(1500, $false)
        if ($connected) { $client.EndConnect($iar); return $true }
        return $false
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

$pgPort = if ($env:POSTGRES_PORT) { [int]$env:POSTGRES_PORT } else { 5432 }
if (-not (Test-TcpPort '127.0.0.1' $pgPort)) {
    throw "PostgreSQL n'écoute pas sur 127.0.0.1:$pgPort. Démarrez PostgreSQL puis réessayez."
}
if (Test-TcpPort '127.0.0.1' 8080) {
    throw "Le port 8080 est déjà utilisé. Arrêtez l'instance existante avant de démarrer le Backend."
}

$pgDb = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { 'agil_presences' }
$pgUser = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { 'agil' }
$addedEnvVars = @()

if (-not $env:POSTGRES_PASSWORD) {
    $securePwd = Read-Host -Prompt "Mot de passe PostgreSQL pour '$pgUser' ($pgDb)" -AsSecureString
    $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePwd)
    try {
        $env:POSTGRES_PASSWORD = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
        $addedEnvVars += 'POSTGRES_PASSWORD'
    } finally {
        [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}

# Pre-validate PostgreSQL authentication if psql is available
$psqlCmd = Get-Command psql -ErrorAction SilentlyContinue
if (-not $psqlCmd -and (Test-Path 'C:\Program Files\PostgreSQL\17\bin\psql.exe')) {
    $psqlCmd = Get-Item 'C:\Program Files\PostgreSQL\17\bin\psql.exe'
}
if ($psqlCmd) {
    $env:PGPASSWORD = $env:POSTGRES_PASSWORD
    try {
        & $psqlCmd.FullName -h 127.0.0.1 -p $pgPort -U $pgUser -d $pgDb -tAc 'SELECT 1' | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw "Échec d'authentification PostgreSQL pour '$pgUser' sur '$pgDb'."
        }
    } finally {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    }
}

$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$pgPort/$pgDb"
$env:SPRING_DATASOURCE_USERNAME = $pgUser
$env:SPRING_DATASOURCE_PASSWORD = $env:POSTGRES_PASSWORD
$addedEnvVars += 'SPRING_DATASOURCE_PASSWORD'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8080'
$env:SPRING_PROFILES_ACTIVE = 'dev'
if (-not $env:APP_BOOTSTRAP_ADMIN_ENABLED) {
    $env:APP_BOOTSTRAP_ADMIN_ENABLED = 'false'
}

Write-Host "Démarrage du Backend CampusPrésence (profil dev) sur http://127.0.0.1:8080 ..." -ForegroundColor Cyan
Write-Host "Health check : http://127.0.0.1:8080/actuator/health" -ForegroundColor DarkGray
Write-Host "Bootstrap ADMIN : $($env:APP_BOOTSTRAP_ADMIN_ENABLED)" -ForegroundColor DarkGray

try {
    .\mvnw.cmd spring-boot:run
} finally {
    foreach ($varName in $addedEnvVars) {
        Remove-Item "Env:$varName" -ErrorAction SilentlyContinue
    }
    Remove-Item Env:APP_BOOTSTRAP_ADMIN_PASSWORD -ErrorAction SilentlyContinue
}
