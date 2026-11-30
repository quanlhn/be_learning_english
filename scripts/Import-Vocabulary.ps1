param(
    [string]$CsvDirectory,
    [string]$EnvFile,
    [switch]$CheckOnly,
    [switch]$Migrate
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $CsvDirectory) { $CsvDirectory = Join-Path $projectRoot 'data' }
if ($CheckOnly -and $Migrate) { throw 'Choose CheckOnly or Migrate.' }
$commandArgs = @($CsvDirectory)
if ($CheckOnly) { $commandArgs += '--check' }
if ($Migrate) { $commandArgs += '--migrate' }
& (Join-Path $PSScriptRoot 'Invoke-VocabularyCommand.ps1') `
    -MainClass 'com.learningenglish.vocabulary.VocabularyImportCommand' `
    -CommandArguments $commandArgs -EnvFile $EnvFile -Offline:$CheckOnly
