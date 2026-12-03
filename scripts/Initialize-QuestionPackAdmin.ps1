param([Parameter(Mandatory=$true)][string]$Email, [string]$EnvFile)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
$settings = @{}
foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
    if ($line -match '^\s*(DB_URL|DB_USERNAME|DB_PASSWORD)\s*=(.*)$') {
        $key = $Matches[1]; $value = $Matches[2].Trim()
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $settings[$key] = $value
    }
}
if ($settings.DB_URL -notmatch '^jdbc:postgresql://(localhost|127\.0\.0\.1):[0-9]+/learning_english(\?.*)?$') { throw 'Only the local Windows learning_english database is supported.' }
foreach ($key in @('DB_USERNAME','DB_PASSWORD')) { if (-not $settings[$key]) { throw ('Missing ' + $key) } }
$privateDirectory = Join-Path $env:USERPROFILE 'learning-english-backups'
[void][IO.Directory]::CreateDirectory($privateDirectory)
$credentialPath = Join-Path $privateDirectory 'question-pack-windows-admin.txt'
if (Test-Path -LiteralPath $credentialPath) { throw 'Private credential file already exists. Inspect it locally; this helper will not overwrite it or reset any password.' }
$random = [Security.Cryptography.RandomNumberGenerator]::Create()
function New-PrivateRandom {
    $bytes = New-Object byte[] 32
    $random.GetBytes($bytes)
    return [Convert]::ToBase64String($bytes)
}
$password = New-PrivateRandom
$settings.JWT_SECRET = New-PrivateRandom
$settings.ADMIN_BOOTSTRAP_SECRET = New-PrivateRandom
$settings.SPRING_PROFILES_ACTIVE = 'prod'
$previous = @{}
$server = $null
try {
    # Create and restrict the file before putting a password in it.
    [IO.File]::WriteAllText($credentialPath, '')
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().Name
    $acl = Get-Acl -LiteralPath $credentialPath
    $acl.SetAccessRuleProtection($true, $false)
    $acl.SetAccessRule((New-Object Security.AccessControl.FileSystemAccessRule($identity,'FullControl','Allow')))
    Set-Acl -LiteralPath $credentialPath -AclObject $acl
    [IO.File]::WriteAllText($credentialPath, "Local Windows PostgreSQL only`r`nEmail: $Email`r`nPassword: $password`r`nDoes not change the Ubuntu account.`r`n")
    foreach ($key in $settings.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
        [Environment]::SetEnvironmentVariable($key, $settings[$key], 'Process')
    }
    $jar = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
    # Fail rather than accidentally bootstrap a different process on this port.
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,18081)
    try { $listener.Start() } finally { $listener.Stop() }
    $javaArgs = @('-jar', $jar, '--server.address=127.0.0.1', '--server.port=18081',
        '--app.telegram.enabled=false', '--app.telegram.worker-enabled=false',
        '--app.shadowing.worker-enabled=false', '--app.matches.scheduling-enabled=false',
        '--logging.level.root=WARN')
    $server = Start-Process -FilePath (Get-Command java).Source -ArgumentList $javaArgs -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $privateDirectory 'question-pack-bootstrap-out.log') `
        -RedirectStandardError (Join-Path $privateDirectory 'question-pack-bootstrap-error.log')
    $ready = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        $server.Refresh()
        if ($server.HasExited) { throw 'Temporary local BE exited. Inspect the private bootstrap logs locally.' }
        try {
            $health = Invoke-RestMethod -Uri 'http://127.0.0.1:18081/actuator/health' -TimeoutSec 2
            if ($health.status -eq 'UP') { $ready = $true; break }
        } catch { }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'Temporary local BE did not become healthy.' }
    $body = @{email=$Email;password=$password} | ConvertTo-Json -Compress
    try {
        $profile = Invoke-RestMethod -Uri 'http://127.0.0.1:18081/api/auth/admin/bootstrap' -Method Post `
            -ContentType 'application/json' -Headers @{'X-Admin-Bootstrap-Secret'=$settings.ADMIN_BOOTSTRAP_SECRET} -Body $body
    } catch { throw 'Bootstrap API failed. No existing account/password is modified by this helper. Inspect account/role state locally before retrying.' }
    if ($profile.roles -notcontains 'ADMIN') { throw 'Bootstrap did not return ADMIN.' }
    Write-Output ('Created local administrator; private credentials: ' + $credentialPath)
} finally {
    if ($server) {
        $server.Refresh()
        if (-not $server.HasExited) { Stop-Process -Id $server.Id }
    }
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process') }
    $password = $null
    $random.Dispose()
}
