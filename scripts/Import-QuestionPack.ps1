param(
    [string]$EnvFile,
    [string]$PsqlPath = 'C:\Program Files\PostgreSQL\18\bin\psql.exe',
    [string]$ExpectedDatabase = 'learning_english',
    [string]$AdminEmail,
    [switch]$Inspect,
    [switch]$Migrate
)
$ErrorActionPreference = 'Stop'
if ($Inspect -and $Migrate) { throw 'Inspect cannot apply migrations.' }
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
$settings = @{}
foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')) {
    $settings[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}
if (Test-Path -LiteralPath $EnvFile) {
    foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
        if ($line -match '^\s*(DB_URL|DB_USERNAME|DB_PASSWORD)\s*=(.*)$') {
            $name = $Matches[1]; $value = $Matches[2].Trim()
            if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            $settings[$name] = $value
        }
    }
}
foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')) {
    if ([string]::IsNullOrWhiteSpace($settings[$name])) { throw ('Missing ' + $name + '; configure it privately in the local env file.') }
}
if ($settings.DB_URL -notmatch '^jdbc:postgresql://(?<DbHost>127\.0\.0\.1|localhost):(?<DbPort>\d+)/(?<DbName>[^?]+)(?:\?.*)?$') {
    throw 'This helper only accepts local Windows PostgreSQL. Use the documented psql import on Ubuntu.'
}
$dbHost = $Matches.DbHost; $dbPort = $Matches.DbPort; $dbName = $Matches.DbName
if ($dbName -ne $ExpectedDatabase) { throw 'Database differs from ExpectedDatabase; inspect the configuration before importing.' }
$arguments = @('-X', '-w', '-h', $dbHost, '-p', $dbPort, '-U', $settings.DB_USERNAME, '-d', $dbName, '-v', 'ON_ERROR_STOP=1')
if ($AdminEmail) { $arguments += @('-v', ('admin_email=' + $AdminEmail)) }
$previousPassword = $env:PGPASSWORD
$previousEncoding = $env:PGCLIENTENCODING
try {
    $env:PGPASSWORD = $settings.DB_PASSWORD
    $env:PGCLIENTENCODING = 'UTF8'
    if ($Inspect) {
        & $PsqlPath @arguments -c "SELECT current_database(), current_user; SELECT version,success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 5; SELECT to_regclass('public.authoring_question') AS authoring_question, to_regclass('public.account_role') AS account_role;"
        if ($LASTEXITCODE -ne 0) { throw 'Database inspection failed.' }
        if ($AdminEmail) {
            $escapedEmail = $AdminEmail.Replace("'", "''")
            & $PsqlPath @arguments -c "SELECT COUNT(DISTINCT a.id) AS matching_accounts, COUNT(r.account_id) AS admin_roles FROM learner_account a LEFT JOIN account_role r ON r.account_id=a.id AND r.role='ADMIN' WHERE a.email=lower('$escapedEmail');"
            if ($LASTEXITCODE -ne 0) { throw 'Administrator inspection failed.' }
            & $PsqlPath @arguments -c "SELECT english_level,area,status,COUNT(*) AS questions FROM authoring_question WHERE question_key LIKE 'pack:20261202:%' GROUP BY english_level,area,status ORDER BY english_level,area,status; SELECT COUNT(*) AS audio_with_payload FROM shadowing_media m JOIN (SELECT DISTINCT (body_json::jsonb->>'mediaId')::uuid AS id FROM authoring_question WHERE question_key LIKE 'pack:20261202:%' AND body_json::jsonb->>'mediaId' IS NOT NULL) p ON p.id=m.id WHERE m.payload IS NOT NULL AND m.deleted_at IS NULL;"
        }
    } else {
        $pack = Join-Path $projectRoot 'data/question-pack-b2-c1-800'
        $report = Get-Content (Join-Path $pack 'validation.json') -Raw | ConvertFrom-Json
        foreach ($property in $report.files.PSObject.Properties) {
            $actual = (Get-FileHash -LiteralPath (Join-Path $pack $property.Name) -Algorithm SHA256).Hash.ToLowerInvariant()
            if ($actual -ne $property.Value) { throw ('Pack checksum mismatch: ' + $property.Name) }
        }
        # Back up the target before any writes. The dump is kept outside Git.
        $backupDirectory = Join-Path $env:USERPROFILE 'learning-english-backups'
        [void][IO.Directory]::CreateDirectory($backupDirectory)
        $dumpPath = Join-Path $backupDirectory ('before-question-pack-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.dump')
        $dumpProgram = Join-Path (Split-Path $PsqlPath -Parent) 'pg_dump.exe'
        & $dumpProgram -w -h $dbHost -p $dbPort -U $settings.DB_USERNAME -d $dbName -Fc -f $dumpPath
        if ($LASTEXITCODE -ne 0) { throw 'Backup failed; no import was attempted.' }
        Write-Output ('Backup saved outside repository: ' + $dumpPath)
        if ($Migrate) {
            $previousDb = @{}
            try {
                foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')) {
                    $previousDb[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
                    [Environment]::SetEnvironmentVariable($name, $settings[$name], 'Process')
                }
                $jar = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
                & java '-Dloader.main=com.learningenglish.authoring.QuestionPackSchemaCommand' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher --migrate
                if ($LASTEXITCODE -ne 0) { throw 'Schema preparation failed; content import was not attempted.' }
            } finally {
                foreach ($name in $previousDb.Keys) { [Environment]::SetEnvironmentVariable($name, $previousDb[$name], 'Process') }
            }
        }
        # Quiet mode suppresses thousands of individual INSERT acknowledgements.
        & $PsqlPath @arguments -q -f (Join-Path $pack 'import.sql')
    }
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL command failed; the import transaction was not committed.' }
} finally {
    $env:PGPASSWORD = $previousPassword
    $env:PGCLIENTENCODING = $previousEncoding
}
