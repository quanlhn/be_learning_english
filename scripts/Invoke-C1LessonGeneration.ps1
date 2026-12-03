param(
    [string]$EnvFile,
    [string]$PythonPath = 'python',
    [string]$CredentialsFile,
    [string]$OutputDirectory,
    [int]$Port = 18082,
    [string]$RunId = 'c1-mix-v2',
    [int]$Seed = 20261203,
    [int]$LessonsPerSkill = 15,
    [int]$MinQuestions = 15,
    [int]$MaxQuestions = 20,
    [switch]$ApproveSources,
    [switch]$Publish
)
$ErrorActionPreference = 'Stop'
if ($Port -lt 1024 -or $Port -gt 65535) { throw 'Choose a loopback port from 1024 to 65535.' }
if ($RunId -notmatch '^[a-z0-9-]{1,48}$') { throw 'Invalid run ID.' }
if ($MinQuestions -lt 1 -or $MinQuestions -gt $MaxQuestions -or $MaxQuestions -gt 50 -or $LessonsPerSkill -lt 1 -or $LessonsPerSkill -gt 999) { throw 'Invalid lesson count or question-size bounds.' }
$baseUrl = 'http://127.0.0.1:' + $Port
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
if (-not $CredentialsFile) { $CredentialsFile = Join-Path $env:USERPROFILE 'learning-english-backups/question-pack-windows-admin.txt' }
if (-not $OutputDirectory) { $OutputDirectory = Join-Path $projectRoot ('data/c1-mixed-lessons/' + $RunId) }
if ($ApproveSources -and -not $Publish) { throw 'ApproveSources requires Publish.' }
$settings = @{}
foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
    if ($line -match '^\s*(DB_URL|DB_USERNAME|DB_PASSWORD)\s*=(.*)$') {
        $key = $Matches[1]; $value = $Matches[2].Trim()
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) { $value = $value.Substring(1,$value.Length-2) }
        $settings[$key] = $value
    }
}
if ($settings.DB_URL -notmatch '^jdbc:postgresql://(?<DbHost>localhost|127\.0\.0\.1):(?<DbPort>[0-9]+)/learning_english(\?.*)?$') { throw 'Only local Windows learning_english is supported.' }
$dbHost = $Matches.DbHost; $dbPort = $Matches.DbPort
foreach ($key in @('DB_USERNAME','DB_PASSWORD')) { if (-not $settings[$key]) { throw ('Missing '+$key) } }
if (-not (Test-Path -LiteralPath $CredentialsFile)) { throw 'Configure the private existing-admin credential file; no account is created.' }
[void][IO.Directory]::CreateDirectory($OutputDirectory)
$privateDirectory = Join-Path $env:USERPROFILE 'learning-english-backups'
[void][IO.Directory]::CreateDirectory($privateDirectory)
$previous = @{}
$server = $null
$random = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $bytes = New-Object byte[] 32; $random.GetBytes($bytes)
    $settings.JWT_SECRET = [Convert]::ToBase64String($bytes)
    $settings.ADMIN_BOOTSTRAP_SECRET = ''
    $settings.SPRING_PROFILES_ACTIVE = 'prod'
    $settings.PGPASSWORD = $settings.DB_PASSWORD
    foreach ($key in $settings.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
        [Environment]::SetEnvironmentVariable($key,$settings[$key],'Process')
    }
    if ($Publish) {
        $backup = Join-Path $privateDirectory ('before-c1-lessons-'+(Get-Date -Format 'yyyyMMdd-HHmmss')+'.dump')
        & 'C:\Program Files\PostgreSQL\18\bin\pg_dump.exe' -w -h $dbHost -p $dbPort -U $settings.DB_USERNAME -d learning_english -Fc -f $backup
        if ($LASTEXITCODE -ne 0) { throw 'Backup failed; no approvals/publications attempted.' }
        Write-Output ('Backup: '+$backup)
    }
    # An exclusive bind probe can reject a recently closed port in TIME_WAIT.
    # Detect active listeners; Tomcat performs the actual bind itself.
    $busy = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object { $_.Port -eq $Port }
    if ($busy) { throw 'The operator port already has an active listener; select another Port before creating a plan.' }
    $jar = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
    $javaArgs = @('-jar',('"'+$jar+'"'),'--server.address=127.0.0.1',('--server.port='+$Port),
        '--app.telegram.enabled=false','--app.telegram.worker-enabled=false','--app.shadowing.worker-enabled=false',
        '--app.matches.scheduling-enabled=false','--logging.level.root=WARN')
    $javaPath = (Get-Command java).Source
    if ($env:JAVA_HOME) {
        $javaCandidate = Join-Path $env:JAVA_HOME 'bin/java.exe'
        if (Test-Path -LiteralPath $javaCandidate) { $javaPath = $javaCandidate }
    }
    $server = Start-Process -FilePath $javaPath -ArgumentList $javaArgs -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $privateDirectory 'c1-lessons-be-out.log') `
        -RedirectStandardError (Join-Path $privateDirectory 'c1-lessons-be-error.log')
    $ready = $false
    for ($attempt=0; $attempt -lt 45; $attempt++) {
        $server.Refresh()
        if ($server.HasExited) { throw 'Temporary local BE exited; inspect private logs.' }
        try {
            $health=Invoke-RestMethod ($baseUrl+'/actuator/health') -TimeoutSec 2
            if ($health.status -eq 'UP') { $ready=$true; break }
        } catch { }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'Local BE did not become ready.' }
    $cliArgs = @((Join-Path $PSScriptRoot 'generate_c1_lessons.py'),'--base-url',$baseUrl,
        '--email','admin@quanlhn.com','--credentials-file',$CredentialsFile,
        '--plan',(Join-Path $OutputDirectory 'windows-plan.json'),
        '--run-id',$RunId,'--seed',$Seed,'--lessons-per-skill',$LessonsPerSkill,
        '--min-questions',$MinQuestions,'--max-questions',$MaxQuestions)
    if ($Publish) { $cliArgs += '--publish' }
    if ($ApproveSources) { $cliArgs += '--approve-source' }
    & $PythonPath @cliArgs | Tee-Object -FilePath (Join-Path $privateDirectory 'c1-lessons-run.log') | Select-Object -Last 12
    if ($LASTEXITCODE -ne 0) { throw 'Lesson tool stopped; keep plan and inspect the non-secret progress log before resuming.' }
    if ($Publish) {
        & 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -X -w -h $dbHost -p $dbPort -U $settings.DB_USERNAME -d learning_english -v ON_ERROR_STOP=1 -c "SELECT english_level,area,published,COUNT(*) AS lessons FROM learning_lesson WHERE topic_key LIKE '$RunId-%' GROUP BY english_level,area,published ORDER BY area; SELECT english_level,status,COUNT(*) FROM authoring_question WHERE question_key LIKE 'pack:20261202:%' GROUP BY english_level,status ORDER BY english_level,status;"
        if ($LASTEXITCODE -ne 0) { throw 'Post-publication verification failed.' }
    }
} finally {
    if ($server) {
        $server.Refresh()
        if (-not $server.HasExited) {
            # Java launch shims can spawn a child JVM: stop this process tree only.
            & taskkill.exe /PID $server.Id /T /F 2>$null | Out-Null
        }
    }
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process') }
    $random.Dispose()
}
