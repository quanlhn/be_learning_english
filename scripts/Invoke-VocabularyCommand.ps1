param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('com.learningenglish.vocabulary.VocabularyImportCommand', 'com.learningenglish.vocabulary.VocabularyCollocationImportCommand', 'com.learningenglish.vocabulary.VocabularyLessonGenerationCommand', 'com.learningenglish.vocabulary.VocabularyV1ImportCommand')]
    [string]$MainClass,
    [string[]]$CommandArguments,
    [string]$EnvFile,
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $EnvFile) { $EnvFile = Join-Path $projectRoot '.env' }
$jarPath = Join-Path $projectRoot 'target/be-learning-english-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jarPath)) { throw 'Build the standard artifact first: mvn clean verify' }
$dbNames = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')
$previousValues = @{}
foreach ($dbName in $dbNames) { $previousValues[$dbName] = [Environment]::GetEnvironmentVariable($dbName, 'Process') }
try {
    if (-not $Offline -and (Test-Path -LiteralPath $EnvFile)) {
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
    if (-not $Offline) {
        foreach ($dbName in $dbNames) {
            if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($dbName, 'Process'))) {
                throw ('Set ' + $dbName + ' in the local connection file or process environment; never send passwords in chat.')
            }
        }
    }
    $javaArguments = @(('-Dloader.main=' + $MainClass), '-cp', $jarPath, 'org.springframework.boot.loader.launch.PropertiesLauncher') + $CommandArguments
    & java @javaArguments
    if ($LASTEXITCODE -ne 0) { throw 'Vocabulary command failed. Inspect arguments/schema/access privately; use the request ID to check generation state.' }
} finally {
    foreach ($dbName in $dbNames) { [Environment]::SetEnvironmentVariable($dbName, $previousValues[$dbName], 'Process') }
}
