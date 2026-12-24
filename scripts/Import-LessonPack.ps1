param(
    [string]$PackDirectory,
    [string]$EnvFile,
    [string]$PostgresBin = 'C:\Program Files\PostgreSQL\18\bin',
    [string]$ExpectedDatabase = 'learning_english',
    [switch]$HidePrevious,
    # After a rebuilt pack: hides lessons of the same families that the pack no longer has.
    [switch]$HideMissing
)
# Imports a lesson pack into the local database. A backup is taken before anything is written.
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
if (-not $PackDirectory) { $PackDirectory = Join-Path $projectRoot 'data/lesson-pack-v1' }
$PackDirectory = (Resolve-Path -LiteralPath $PackDirectory).Path
$jar = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the application jar first: ./mvnw.cmd -DskipTests package' }
$usesAudio = Get-ChildItem -LiteralPath (Join-Path $PackDirectory 'lessons') -Filter '*.json' | Select-String -Pattern '"audio"\s*:\s*"' -List | Select-Object -First 1
if ($usesAudio -and -not (Get-ChildItem -LiteralPath (Join-Path $PackDirectory 'audio') -Filter '*.wav' -ErrorAction SilentlyContinue)) {
    throw 'The pack has no audio. Build it first with scripts/build_lesson_pack.py.'
}
$settings = @{}
foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
    if ($line -match '^\s*([A-Z][A-Z0-9_]*)\s*=(.*)$') {
        $name = $Matches[1]; $value = $Matches[2].Trim()
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $settings[$name] = $value
    }
}
foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')) {
    if ([string]::IsNullOrWhiteSpace($settings[$name])) { throw ('Missing ' + $name + '; configure it privately in the local env file.') }
}
if ($settings.DB_URL -notmatch '^jdbc:postgresql://(?<DbHost>127\.0\.0\.1|localhost):(?<DbPort>\d+)/(?<DbName>[^?]+)(?:\?.*)?$') {
    throw 'This helper only accepts a PostgreSQL database on this computer.'
}
$dbHost = $Matches.DbHost; $dbPort = $Matches.DbPort; $dbName = $Matches.DbName
if ($dbName -ne $ExpectedDatabase) { throw 'Database differs from ExpectedDatabase; inspect the configuration before importing.' }
$previous = @{ PGPASSWORD = $env:PGPASSWORD }
try {
    $env:PGPASSWORD = $settings.DB_PASSWORD
    $backupDirectory = Join-Path $env:USERPROFILE 'learning-english-backups'
    [void][IO.Directory]::CreateDirectory($backupDirectory)
    $dumpPath = Join-Path $backupDirectory ('before-lesson-pack-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.dump')
    & (Join-Path $PostgresBin 'pg_dump.exe') -w -h $dbHost -p $dbPort -U $settings.DB_USERNAME -d $dbName -Fc -f $dumpPath
    if ($LASTEXITCODE -ne 0) { throw 'Backup failed; no import was attempted.' }
    Write-Output ('Backup saved outside the repository: ' + $dumpPath)
    foreach ($name in $settings.Keys) {
        $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        [Environment]::SetEnvironmentVariable($name, $settings[$name], 'Process')
    }
    $arguments = @('-Dloader.main=com.learningenglish.authoring.LessonPackImportCommand', '-cp', $jar,
        'org.springframework.boot.loader.launch.PropertiesLauncher', $PackDirectory)
    if ($HidePrevious) { $arguments += '--hide-previous' }
    if ($HideMissing) { $arguments += '--hide-missing' }
    Push-Location $projectRoot
    try { & java @arguments } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { throw 'Some lessons were not imported; see the messages above.' }
} finally {
    foreach ($name in $previous.Keys) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
}
