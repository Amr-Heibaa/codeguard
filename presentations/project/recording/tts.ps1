param([string]$Dir)
# Renders each narration\NN.txt to NN.wav with the installed Windows voice.
Add-Type -AssemblyName System.Speech
$s = New-Object System.Speech.Synthesis.SpeechSynthesizer
$s.SelectVoice('Microsoft Zira Desktop')
$s.Rate = 0
Get-ChildItem "$Dir\narration\*.txt" | Sort-Object Name | ForEach-Object {
  $wav = Join-Path $Dir ("narration\" + $_.BaseName + ".wav")
  $s.SetOutputToWaveFile($wav)
  $s.Speak((Get-Content $_.FullName -Raw))
  $s.SetOutputToNull()
}
$s.Dispose()
# durations.json drives how long record.cjs holds each segment (WAV byte rate is at header offset 28).
$d = [ordered]@{}
Get-ChildItem "$Dir\narration\*.wav" | Sort-Object Name | ForEach-Object {
  $b = [IO.File]::ReadAllBytes($_.FullName)
  $d[$_.BaseName] = ($b.Length - 44) / [BitConverter]::ToInt32($b, 28)
}
$d | ConvertTo-Json | Set-Content "$Dir\durations.json" -Encoding ascii
