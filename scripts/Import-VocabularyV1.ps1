param(
    [string]$Directory,
    [string]$EnvFile,
    [switch]$CheckOnly,
    [switch]$Migrate
)
# Imports the topic map and the vocab-v1__*.csv files prepared by scripts/prepare_vocabulary_import.py.
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not $Directory) { $Directory = Join-Path $projectRoot 'data/vocabulary-v1' }
if ($CheckOnly -and $Migrate) { throw 'Choose CheckOnly or Migrate.' }
$commandArgs = @((Resolve-Path -LiteralPath $Directory).Path)
if ($CheckOnly) { $commandArgs += '--check' }
if ($Migrate) { $commandArgs += '--migrate' }
& (Join-Path $PSScriptRoot 'Invoke-VocabularyCommand.ps1') `
    -MainClass 'com.learningenglish.vocabulary.VocabularyV1ImportCommand' `
    -CommandArguments $commandArgs -EnvFile $EnvFile -Offline:$CheckOnly
