# CampusPrésence — Runner isolé pour les tests Playwright Full Stack
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $repoRoot 'backend'
$frontendDir = Join-Path $repoRoot 'frontend'

if (-not (Test-Path (Join-Path $backendDir 'pom.xml')) -or -not (Test-Path (Join-Path $frontendDir 'package.json'))) {
    throw "Structure du projet invalide sous $repoRoot."
}

$pgPort = if ($env:E2E_PG_PORT) { [int]$env:E2E_PG_PORT } else { 5432 }
$pgDb = if ($env:E2E_PG_DB) { $env:E2E_PG_DB } else { 'agil_presences_e2e' }
$pgUser = if ($env:E2E_PG_USER) { $env:E2E_PG_USER } else { 'agil_e2e' }
$backendPort = 8081
$frontendPort = 5174

# Fail-fast isolation guards
if ($pgDb -eq 'agil_presences') {
    throw "INTERDIT : la base persistante 'agil_presences' ne peut pas servir aux tests E2E."
}
if ($pgUser -eq 'agil') {
    throw "INTERDIT : utilisez un rôle PostgreSQL dédié (ex: agil_e2e) et non 'agil'."
}

if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $defaultJdk = 'C:\Program Files\Java\jdk-21.0.12'
    if (Test-Path (Join-Path $defaultJdk 'bin\java.exe')) {
        $env:JAVA_HOME = $defaultJdk
    } else {
        throw "Java 21 introuvable. Définissez JAVA_HOME."
    }
}
if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    throw "Node.js est introuvable dans PATH."
}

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

if (-not (Test-TcpPort '127.0.0.1' $pgPort)) {
    throw "PostgreSQL n'écoute pas sur 127.0.0.1:$pgPort."
}
if (Test-TcpPort '127.0.0.1' $backendPort) {
    throw "Le port Backend de test $backendPort est déjà occupé."
}
if (Test-TcpPort '127.0.0.1' $frontendPort) {
    throw "Le port Frontend de test $frontendPort est déjà occupé."
}

# Acquire isolated DB password securely
$pgPwd = $env:E2E_PG_PASSWORD
if (-not $pgPwd) {
    $securePwd = Read-Host -Prompt "Mot de passe PostgreSQL E2E pour '$pgUser' ($pgDb)" -AsSecureString
    $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePwd)
    try {
        $pgPwd = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
    } finally {
        [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}
if (-not $pgPwd) {
    throw "Mot de passe PostgreSQL E2E requis."
}

# Verify isolated DB & role via psql and reset E2E tables safely
$psqlCmd = Get-Command psql -ErrorAction SilentlyContinue
if (-not $psqlCmd -and (Test-Path 'C:\Program Files\PostgreSQL\17\bin\psql.exe')) {
    $psqlCmd = Get-Item 'C:\Program Files\PostgreSQL\17\bin\psql.exe'
}
if (-not $psqlCmd) {
    throw "psql introuvable. PostgreSQL client requis pour vérifier l'isolation et réinitialiser la base E2E."
}
$jarPath = Join-Path $backendDir 'target\presences-backend-0.1.0-SNAPSHOT.jar'
if (-not (Test-Path $jarPath)) {
    throw "JAR Backend introuvable : $jarPath. Compilez le Backend avant de lancer le runner E2E."
}

$env:PGPASSWORD = $pgPwd
try {
    $identity = (& $psqlCmd.FullName -h 127.0.0.1 -p $pgPort -U $pgUser -d $pgDb -tAc "SELECT current_database() || '|' || current_user" 2>&1).Trim()
    if ($LASTEXITCODE -ne 0 -or $identity -ne "$pgDb|$pgUser") {
        throw "Connexion PostgreSQL E2E refusée ou contexte invalide ($identity) pour '$pgUser' sur '$pgDb'."
    }
    $resetSql = @"
DO `$`$
BEGIN
  IF current_database() <> 'agil_presences_e2e' OR current_user <> 'agil_e2e' THEN
    RAISE EXCEPTION 'Isolation PostgreSQL invalide : db=%, user=%', current_database(), current_user;
  END IF;
  IF to_regclass('public.users') IS NOT NULL THEN
    TRUNCATE TABLE attendance_records, session_roster, class_sessions, enrollments, students, class_teachers, classes, users RESTART IDENTITY CASCADE;
  END IF;
END `$`$;
"@
    $resetOut = & $psqlCmd.FullName -h 127.0.0.1 -p $pgPort -U $pgUser -d $pgDb -v ON_ERROR_STOP=1 -c $resetSql 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "Échec de la réinitialisation E2E : $resetOut"
    }
    Write-Host "Base isolée $pgDb vérifiée et réinitialisée pour $pgUser." -ForegroundColor DarkGray
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

# Generate ephemeral test ADMIN password
$bytes = New-Object byte[] 18
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($bytes)
} finally {
    $rng.Dispose()
}
$ephemeralAdminPwd = 'E2e!' + [Convert]::ToBase64String($bytes)
$e2eAdminEmail = "e2e-admin-$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())@campuspresence.local"

$backendProc = $null
$exitCode = 1

try {
    $env:Path = "$($env:JAVA_HOME)\bin;$env:Path"
    $env:SPRING_PROFILES_ACTIVE = 'dev'
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:SERVER_PORT = "$backendPort"
    $env:CORS_ALLOWED_ORIGINS = "http://127.0.0.1:$frontendPort"
    $env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$pgPort/$pgDb"
    $env:SPRING_DATASOURCE_USERNAME = $pgUser
    $env:SPRING_DATASOURCE_PASSWORD = $pgPwd
    $env:APP_BOOTSTRAP_ADMIN_ENABLED = 'true'
    $env:APP_BOOTSTRAP_ADMIN_NAME = 'Administrateur E2E'
    $env:APP_BOOTSTRAP_ADMIN_EMAIL = $e2eAdminEmail
    $env:APP_BOOTSTRAP_ADMIN_PASSWORD = $ephemeralAdminPwd

    Write-Host "Démarrage du Backend E2E isolé sur http://127.0.0.1:$backendPort (base $pgDb)..." -ForegroundColor Cyan
    $backendProc = Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin\java.exe') `
        -ArgumentList '-jar', 'target\presences-backend-0.1.0-SNAPSHOT.jar' `
        -WorkingDirectory $backendDir `
        -PassThru -NoNewWindow

    $healthy = $false
    for ($i = 0; $i -lt 45; $i++) {
        if ($backendProc.HasExited) {
            throw "Le Backend E2E s'est arrêté prématurément (code $($backendProc.ExitCode))."
        }
        try {
            $h = Invoke-RestMethod -Uri "http://127.0.0.1:$backendPort/actuator/health" -TimeoutSec 2
            if ($h.status -eq 'UP') { $healthy = $true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (-not $healthy) {
        throw "Le Backend E2E n'a pas répondu UP dans le délai imparti."
    }

    $env:E2E_API_BASE_URL = "http://127.0.0.1:$backendPort"
    $env:E2E_ADMIN_EMAIL = $e2eAdminEmail
    $env:E2E_ADMIN_PASSWORD = $ephemeralAdminPwd
    if (-not $env:PLAYWRIGHT_CHANNEL) { $env:PLAYWRIGHT_CHANNEL = 'msedge' }

    Set-Location $frontendDir
    npx.cmd playwright test --config playwright.fullstack.config.ts
    $exitCode = $LASTEXITCODE
} finally {
    if ($backendProc -and -not $backendProc.HasExited) {
        Write-Host "Arrêt du Backend E2E isolé (PID $($backendProc.Id))..." -ForegroundColor DarkGray
        Stop-Process -Id $backendProc.Id -Force -ErrorAction SilentlyContinue
    }
    foreach ($v in @('SPRING_DATASOURCE_PASSWORD', 'APP_BOOTSTRAP_ADMIN_PASSWORD', 'E2E_ADMIN_PASSWORD', 'E2E_PG_PASSWORD')) {
        Remove-Item "Env:$v" -ErrorAction SilentlyContinue
    }
}

exit $exitCode

