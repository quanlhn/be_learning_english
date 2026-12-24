param(
    [Parameter(Mandatory = $true)]
    [string]$CsvFile,
    [string]$EnvFile,
    [switch]$CheckOnly,
    [switch]$Migrate
)

$ErrorActionPreference = 'Stop'
if ($CheckOnly -and $Migrate) { throw 'Choose CheckOnly or Migrate.' }
$commandArgs = @((Resolve-Path -LiteralPath $CsvFile).Path)
if ($CheckOnly) { $commandArgs += '--check' }
if ($Migrate) { $commandArgs += '--migrate' }
& (Join-Path $PSScriptRoot 'Invoke-VocabularyCommand.ps1') `
    -MainClass 'com.learningenglish.vocabulary.VocabularyCollocationImportCommand' `
    -CommandArguments $commandArgs -EnvFile $EnvFile -Offline:$CheckOnly
