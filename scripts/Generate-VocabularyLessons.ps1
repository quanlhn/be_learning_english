param(
    [ValidateSet('topics', 'preview', 'generate', 'show', 'publish')]
    [string]$Action = 'preview',
    [ValidateSet('B1', 'B2', 'C1', 'C2')]
    [string]$Level = 'B1',
    [string]$TopicId,
    [int]$Limit = 20,
    [int]$LessonSize = 10,
    [string]$RequestId,
    [string]$ReviewedHash,
    [string]$OutputFile,
    [string]$EnvFile,
    [switch]$Migrate
)

$ErrorActionPreference = 'Stop'
$commandArgs = @($Action)
if ($Action -in @('topics', 'preview', 'generate')) { $commandArgs += @('--level', $Level) }
if ($Action -in @('preview', 'generate')) {
    $commandArgs += @('--limit', $Limit.ToString(), '--lesson-size', $LessonSize.ToString())
    if ($TopicId) { $commandArgs += @('--topic-id', $TopicId) }
}
if ($Action -in @('generate', 'show', 'publish')) {
    if (-not $RequestId) { throw 'Specify RequestId; reuse it to retry the same generation.' }
    $commandArgs += @('--request-id', $RequestId)
}
if ($Action -eq 'publish') {
    if (-not $ReviewedHash) { throw 'Review the full report and supply its contentHash as ReviewedHash.' }
    $commandArgs += @('--reviewed-hash', $ReviewedHash)
}
if ($OutputFile) { $commandArgs += @('--output', $OutputFile) }
if ($Migrate) { $commandArgs += '--migrate' }
& (Join-Path $PSScriptRoot 'Invoke-VocabularyCommand.ps1') `
    -MainClass 'com.learningenglish.vocabulary.VocabularyLessonGenerationCommand' `
    -CommandArguments $commandArgs -EnvFile $EnvFile
