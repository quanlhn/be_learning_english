param(
    [string]$CsvDirectory,
    [string]$EnvFile,
    [switch]$CheckOnly,
    [switch]$Migrate
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $CsvDirectory) { $CsvDirectory = Join-Path $projectRoot 'data' }
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
if ($CheckOnly -and $Migrate) { throw 'Choose CheckOnly or Migrate.' }
$jarPath = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jarPath)) { throw 'Build the standard artifact first: mvn clean verify' }

$dbNames = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')
$previousValues = @{}
foreach ($dbName in $dbNames) { $previousValues[$dbName] = [Environment]::GetEnvironmentVariable($dbName, 'Process') }
try {
    if (-not $CheckOnly -and (Test-Path -LiteralPath $EnvFile)) {
        $seen = @{}
        foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
            if ($line -match '^\s*(DB_URL|DB_USERNAME|DB_PASSWORD)\s*=(.*)$') {
                $dbName = $Matches[1]
                $dbValue = $Matches[2].Trim()
                if ($seen.ContainsKey($dbName)) { throw ('Duplicate key in connection file: ' + $dbName) }
                $seen[$dbName] = $true
                if ($dbValue.Length -ge 2 -and (($dbValue.StartsWith('"') -and $dbValue.EndsWith('"')) -or ($dbValue.StartsWith("'") -and $dbValue.EndsWith("'")))) {
                    $dbValue = $dbValue.Substring(1, $dbValue.Length - 2)
                }
                [Environment]::SetEnvironmentVariable($dbName, $dbValue, 'Process')
            }
        }
    }
    if (-not $CheckOnly) {
        foreach ($dbName in $dbNames) {
            if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($dbName, 'Process'))) {
                throw ('Set ' + $dbName + ' in the local connection file or process environment; never send passwords in chat.')
            }
        }
    }
    $commandArgs = @('-Dloader.main=com.learningenglish.vocabulary.VocabularyImportCommand', '-cp', $jarPath,
        'org.springframework.boot.loader.launch.PropertiesLauncher', $CsvDirectory)
    if ($CheckOnly) { $commandArgs += '--check' }
    if ($Migrate) { $commandArgs += '--migrate' }
    & java @commandArgs
    if ($LASTEXITCODE -ne 0) { throw 'Vocabulary command failed; no partial data batch was committed. Inspect input/schema/access privately.' }
} finally {
    foreach ($dbName in $dbNames) { [Environment]::SetEnvironmentVariable($dbName, $previousValues[$dbName], 'Process') }
}
