[CmdletBinding()]
param([string]$AdminUsername = 'admin')
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
  & docker compose up -d --no-deps keycloak
  if ($LASTEXITCODE -ne 0) { throw 'Docker could not mount the Keycloak theme.' }
  $ready = $false
  for ($attempt = 0; $attempt -lt 45; $attempt++) {
    try {
      Invoke-RestMethod -Uri 'http://localhost:8081/realms/time-contour/.well-known/openid-configuration' -TimeoutSec 3 | Out-Null
      $ready = $true
      break
    } catch { Start-Sleep -Seconds 2 }
  }
  if (!$ready) { throw 'Keycloak did not become ready. Check docker logs timecontour-keycloak.' }
  & (Join-Path $PSScriptRoot 'docker\keycloak\Configure-Keycloak.ps1') -AdminUsername $AdminUsername
} finally { Pop-Location }
