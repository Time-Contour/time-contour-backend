[CmdletBinding()]
param(
  [string]$KeycloakUrl = 'http://localhost:8081',
  [string]$Realm = 'time-contour',
  [string]$ClientId = 'time-contour-frontend',
  [string[]]$FrontendOrigins = @('http://localhost:5173'),
  [string]$AdminUsername = 'admin',
  [Security.SecureString]$AdminPassword,
  [switch]$SkipTheme
)
$ErrorActionPreference = 'Stop'
$KeycloakUrl = $KeycloakUrl.TrimEnd('/')
$password = if ($AdminPassword) { $AdminPassword } else { Read-Host 'Keycloak administrator password (not saved)' -AsSecureString }
$credential = New-Object System.Management.Automation.PSCredential($AdminUsername, $password)
try {
  $login = Invoke-RestMethod -Method Post -Uri "$KeycloakUrl/realms/master/protocol/openid-connect/token" -Body @{
    grant_type = 'password'; client_id = 'admin-cli'; username = $AdminUsername; password = $credential.GetNetworkCredential().Password
  }
} finally { $password = $null; $credential = $null }
$headers = @{ Authorization = "Bearer $($login.access_token)" }
$admin = "$KeycloakUrl/admin/realms/$([Uri]::EscapeDataString($Realm))"
function Get-Kc([string]$Path) {
  $result = Invoke-RestMethod -Headers $headers -Uri "$admin$Path"
  return $result
}
function Write-Kc([string]$Method, [string]$Path, $Data) {
  $body = ConvertTo-Json -InputObject $Data -Depth 40 -Compress
  Invoke-RestMethod -Method $Method -Headers $headers -Uri "$admin$Path" -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) | Out-Null
}
function Set-Property($Object, [string]$Name, $Value) { $Object | Add-Member -MemberType NoteProperty -Name $Name -Value $Value -Force }
try {
  # Work with an existing realm only: never replace/import user data.
  $settings = Get-Kc ''
  if ($settings.realm -ne $Realm) { throw 'Unexpected realm returned by server.' }
  if (!$SkipTheme) {
    $serverInfo = Invoke-RestMethod -Headers $headers -Uri "$KeycloakUrl/admin/serverinfo"
    if (!($serverInfo.themes.login | Where-Object name -eq 'time-contour')) {
      throw 'The time-contour theme is not mounted. Run Enable-Auth.ps1 from the backend folder first.'
    }
  }
  # Validate capabilities before modifying the client or realm.
  $required = @(Get-Kc '/authentication/required-actions')
  foreach ($alias in @('UPDATE_PASSWORD','UPDATE_PROFILE','UPDATE_EMAIL')) {
    if (!($required | Where-Object alias -eq $alias)) {
      throw "Required action $alias is unavailable. Check the installed Keycloak version and its enabled features before applying this package."
    }
  }
  $backupFolder = Join-Path $PSScriptRoot ('keycloak-backup-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
  New-Item -ItemType Directory -Path $backupFolder -Force | Out-Null
  $settings | Select-Object realm, displayName, loginTheme, registrationAllowed, resetPasswordAllowed, verifyEmail, rememberMe, loginWithEmailAllowed, internationalizationEnabled, supportedLocales, defaultLocale, eventsListeners | ConvertTo-Json -Depth 15 | Set-Content (Join-Path $backupFolder 'realm-settings.json') -Encoding UTF8
  $required | ConvertTo-Json -Depth 20 | Set-Content (Join-Path $backupFolder 'required-actions.json') -Encoding UTF8
  $userProfile = Get-Kc '/users/profile'
  $userProfile | ConvertTo-Json -Depth 40 | Set-Content (Join-Path $backupFolder 'user-profile.json') -Encoding UTF8
  foreach ($attributeName in @('firstName', 'lastName')) {
    $attribute = $userProfile.attributes | Where-Object name -eq $attributeName | Select-Object -First 1
    if (!$attribute) {
      $attribute = [pscustomobject]@{
        name = $attributeName
        displayName = '${' + $attributeName + '}'
        validations = @{ length = @{ max = 255 }; 'person-name-prohibited-characters' = @{} }
      }
      Set-Property $userProfile 'attributes' @(@($userProfile.attributes) + $attribute)
    }
    Set-Property $attribute 'permissions' @{ view = @('admin', 'user'); edit = @('admin', 'user') }
    Set-Property $attribute 'required' @{ roles = @('user') }
  }
  Write-Kc 'PUT' '/users/profile' $userProfile
  $emailConfig = $null
  try { $emailConfig = Get-Kc '/authentication/required-actions/UPDATE_EMAIL/config' } catch {
    if ([int]$_.Exception.Response.StatusCode -ne 404) { throw }
  }
  if ($emailConfig) { $emailConfig | ConvertTo-Json -Depth 20 | Set-Content (Join-Path $backupFolder 'update-email-config.json') -Encoding UTF8 }
  $patch = @{
    displayName = 'Контур сроков'; loginTheme = 'time-contour'; registrationAllowed = $true;
    resetPasswordAllowed = $false; verifyEmail = $false; rememberMe = $true; loginWithEmailAllowed = $true;
    internationalizationEnabled = $true; defaultLocale = 'ru'; supportedLocales = @('ru', 'en')
  }
  if ($SkipTheme) { $patch.Remove('loginTheme') }
  # No email delivery: preserve SMTP credentials but remove the email event listener.
  if ($settings.eventsListeners) { $patch.eventsListeners = @($settings.eventsListeners | Where-Object { $_ -ne 'email' }) }
  $clients = @(Get-Kc ("/clients?clientId=" + [Uri]::EscapeDataString($ClientId)))
  $client = $clients | Where-Object clientId -eq $ClientId | Select-Object -First 1
  $redirects = @($FrontendOrigins | ForEach-Object {
    $origin = $_.TrimEnd('/')
    foreach ($route in @('/home', '/profile', '/profile?*', '/works', '/departments', '/risks', '/reports', '/silent-check-sso.html')) {
      $origin + $route
    }
  })
  if (!$client) {
    Write-Kc 'POST' '/clients' @{ clientId=$ClientId; protocol='openid-connect'; publicClient=$true; standardFlowEnabled=$true; redirectUris=$redirects; webOrigins=$FrontendOrigins }
    $client = @(Get-Kc ("/clients?clientId=" + [Uri]::EscapeDataString($ClientId)))[0]
  }
  $client | ConvertTo-Json -Depth 40 | Set-Content (Join-Path $backupFolder 'frontend-client.json') -Encoding UTF8
  Set-Property $client 'publicClient' $true
  Set-Property $client 'standardFlowEnabled' $true
  Set-Property $client 'implicitFlowEnabled' $false
  Set-Property $client 'directAccessGrantsEnabled' $false
  Set-Property $client 'redirectUris' @((@($client.redirectUris) + $redirects) | Where-Object { $_ } | Select-Object -Unique)
  Set-Property $client 'webOrigins' @((@($client.webOrigins) + $FrontendOrigins) | Where-Object { $_ } | Select-Object -Unique)
  if (!$client.attributes) { Set-Property $client 'attributes' ([pscustomobject]@{}) }
  Set-Property $client.attributes 'pkce.code.challenge.method' 'S256'
  $logoutUris = @($FrontendOrigins | ForEach-Object { $_.TrimEnd('/') + '/login' })
  $oldLogout = @($client.attributes.'post.logout.redirect.uris' -split '##' | Where-Object { $_ })
  Set-Property $client.attributes 'post.logout.redirect.uris' ((($oldLogout + $logoutUris) | Select-Object -Unique) -join '##')
  Write-Kc 'PUT' "/clients/$($client.id)" $client
  $mappers = @(Get-Kc "/clients/$($client.id)/protocol-mappers/models")
  if (!($mappers | Where-Object { $_.protocolMapper -eq 'oidc-audience-mapper' -and $_.config.'included.custom.audience' -eq 'time-contour-backend' })) {
    Write-Kc 'POST' "/clients/$($client.id)/protocol-mappers/models" @{
      name='time-contour-backend-audience'; protocol='openid-connect'; protocolMapper='oidc-audience-mapper';
      config=@{'included.custom.audience'='time-contour-backend';'id.token.claim'='false';'access.token.claim'='true'}
    }
  }
  if (!($mappers | Where-Object name -eq 'time-contour-realm-roles')) {
    Write-Kc 'POST' "/clients/$($client.id)/protocol-mappers/models" @{
      name='time-contour-realm-roles'; protocol='openid-connect'; protocolMapper='oidc-usermodel-realm-role-mapper';
      config=@{'multivalued'='true';'claim.name'='realm_access.roles';'jsonType.label'='String';'id.token.claim'='true';'access.token.claim'='true';'userinfo.token.claim'='true'}
    }
  }
  # New registrations need USER because /api/v1/users/me requires USER or ADMIN.
  $roles = @(Get-Kc '/roles')
  $userRole = $roles | Where-Object name -eq 'USER' | Select-Object -First 1
  if (!$userRole) { Write-Kc 'POST' '/roles' @{name='USER';description='Time Contour application user'}; $userRole = Get-Kc '/roles/USER' }
  $defaultRole = $roles | Where-Object name -eq "default-roles-$Realm" | Select-Object -First 1
  if ($defaultRole) {
    $composites = @(Get-Kc "/roles-by-id/$($defaultRole.id)/composites")
    if (!($composites | Where-Object id -eq $userRole.id)) { Write-Kc 'POST' "/roles-by-id/$($defaultRole.id)/composites" @($userRole) }
  } else { Write-Warning 'No default realm role found. Assign USER to application users in Keycloak.' }
  # Enable supported application-initiated actions without making them mandatory.
  foreach ($alias in @('UPDATE_PASSWORD','UPDATE_PROFILE','UPDATE_EMAIL')) {
    $action = $required | Where-Object alias -eq $alias | Select-Object -First 1
    if ($action -and !$action.enabled) { Set-Property $action 'enabled' $true; Write-Kc 'PUT' "/authentication/required-actions/$alias" $action }
  }
  $verify = $required | Where-Object alias -eq 'VERIFY_EMAIL' | Select-Object -First 1
  if ($verify) {
    Set-Property $verify 'enabled' $false
    Set-Property $verify 'defaultAction' $false
    Write-Kc 'PUT' '/authentication/required-actions/VERIFY_EMAIL' $verify
  }
  # Config key from Keycloak UpdateEmail.CONFIG_VERIFY_EMAIL; missing config
  # means false by default, so no configuration needs to be created in that case.
  if ($emailConfig) {
    if (!$emailConfig.config) { Set-Property $emailConfig 'config' ([pscustomobject]@{}) }
    Set-Property $emailConfig.config 'verifyEmail' 'false'
    Write-Kc 'PUT' '/authentication/required-actions/UPDATE_EMAIL/config' $emailConfig
  }
  Write-Kc 'PUT' '' $patch
  Write-Host 'Keycloak is configured. Open http://localhost:5173/login' -ForegroundColor Green
  Write-Host 'Email verification and email password recovery are disabled. Forgotten passwords are reset by an administrator.'
  Write-Host "Previous settings: $backupFolder"
} finally { $headers.Clear(); $login = $null }
