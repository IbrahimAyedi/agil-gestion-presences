# CampusPrésence — Démarrage du Frontend en mode API réel
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$frontendDir = Join-Path $repoRoot 'frontend'
if (-not (Test-Path (Join-Path $frontendDir 'package.json'))) {
    throw "Répertoire frontend invalide : package.json introuvable dans $frontendDir."
}
Set-Location $frontendDir

if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    throw "Node.js est introuvable dans PATH."
}
if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
    throw "Dépendances manquantes : exécutez 'npm install' dans frontend/."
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

if (Test-TcpPort '127.0.0.1' 5173) {
    throw "Le port 5173 est déjà utilisé."
}

try {
    $health = Invoke-RestMethod -Uri 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 3
    if ($health.status -ne 'UP') {
        throw "Le Backend sur http://127.0.0.1:8080 n'est pas prêt (statut : $($health.status))."
    }
    Write-Host "Backend détecté : $($health.status) (http://127.0.0.1:8080)" -ForegroundColor Green
} catch {
    throw "Le Backend est indisponible sur http://127.0.0.1:8080/actuator/health. Démarrez d'abord scripts/start-backend.ps1."
}

$env:VITE_MOCK_MODE = 'false'
$env:VITE_API_BASE_URL = 'http://127.0.0.1:8080'

Write-Host "Démarrage du Frontend CampusPrésence (API réelle) sur http://127.0.0.1:5173 ..." -ForegroundColor Cyan
npm.cmd run dev:api -- --host 127.0.0.1 --port 5173 --strictPort
