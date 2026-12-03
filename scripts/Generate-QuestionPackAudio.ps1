param([string]$PackDirectory)
$ErrorActionPreference = 'Stop'
if (-not $PackDirectory) { $PackDirectory = Join-Path (Split-Path $PSScriptRoot -Parent) 'data/question-pack-b2-c1-800' }
Add-Type -AssemblyName System.Speech
$speaker = New-Object System.Speech.Synthesis.SpeechSynthesizer
try {
    $speaker.SelectVoice('Microsoft Zira Desktop')
    $format = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
    $audioDirectory = Join-Path $PackDirectory 'audio'
    [void][IO.Directory]::CreateDirectory($audioDirectory)
    $manifest = Get-Content (Join-Path $PackDirectory 'audio-manifest.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    foreach ($item in $manifest) {
        $target = Join-Path $audioDirectory ($item.key + '.wav')
        if (Test-Path -LiteralPath $target) { continue }
        $speaker.Rate = 0
        if ($item.kind -eq 'PRONUNCIATION' -or $item.level -eq 'B2') { $speaker.Rate = -1 }
        try {
            $speaker.SetOutputToWaveFile($target, $format)
            $speaker.Speak($item.text)
        } finally { $speaker.SetOutputToNull() }
    }
    Write-Output ('Audio files ready: ' + $manifest.Count)
} finally { $speaker.Dispose() }
