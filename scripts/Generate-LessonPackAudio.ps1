param([Parameter(Mandatory)][string]$Manifest)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Speech
$speaker = New-Object System.Speech.Synthesis.SpeechSynthesizer
try {
    $format = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
    $speaker.Rate = -1
    foreach ($item in (Get-Content -LiteralPath $Manifest -Raw -Encoding UTF8 | ConvertFrom-Json)) {
        $speaker.SelectVoice('Microsoft ' + $item.voice + ' Desktop')
        try {
            $speaker.SetOutputToWaveFile($item.file, $format)
            if ($item.ipa) {
                $prompt = New-Object System.Speech.Synthesis.PromptBuilder
                $prompt.AppendTextWithPronunciation($item.text, $item.ipa)
                $speaker.Speak($prompt)
            } else { $speaker.Speak($item.text) }
        } finally { $speaker.SetOutputToNull() }
    }
} finally { $speaker.Dispose() }
