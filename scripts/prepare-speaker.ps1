# Imports the Chinese speaker-embedding model used for protagonist enrollment and speaker labels.
# Requires Android Platform-Tools. The default target is the sole ADB device.
[CmdletBinding()]
param(
    [string]$Serial = $env:ANDROID_SERIAL,
    [string]$Adb = "adb",
    [string]$Model,
    [switch]$PrepareOnly
)

$ErrorActionPreference = "Stop"
$name = "3dspeaker_speech_eres2net_base_sv_zh-cn_3dspeaker_16k.onnx"
$digest = "f1ee61be04000b50392a63442e5dd9feaea7e81dddd494d3647cf1c3d88a1498"
if (-not $Model) {
    $Model = Join-Path ([IO.Path]::GetTempPath()) $name
    if (-not (Test-Path -LiteralPath $Model -PathType Leaf)) {
        $download = "$Model.$([guid]::NewGuid()).part"
        try {
            $url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/$name"
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $download
            if ((Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash.ToLower() -ne $digest) {
                throw "Unexpected SHA-256 for downloaded speaker model."
            }
            Move-Item -LiteralPath $download -Destination $Model -Force
        } finally {
            if (Test-Path -LiteralPath $download) { Remove-Item -LiteralPath $download }
        }
    }
}
$Model = (Resolve-Path -LiteralPath $Model).Path
if ((Get-FileHash -LiteralPath $Model -Algorithm SHA256).Hash.ToLower() -ne $digest) {
    throw "Unexpected SHA-256 for $Model."
}
if ($PrepareOnly) {
    Write-Output "Verified $name"
    return
}

$serialArg = @()
if ($Serial) { $serialArg = @("-s", $Serial) }
$transit = "/data/local/tmp/speaker-import-" + [guid]::NewGuid().ToString("N") + ".onnx"
try {
    $ErrorActionPreference = "Continue"
    & $Adb @serialArg push $Model $transit 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "adb push failed." }
    & $Adb @serialArg shell run-as cn.zhujuedepangbai.app mkdir -p files/speaker
    & $Adb @serialArg shell run-as cn.zhujuedepangbai.app cp $transit files/speaker/speaker.onnx
    if ($LASTEXITCODE -ne 0) { throw "Import into app storage failed." }
    $remoteHash = ((& $Adb @serialArg shell run-as cn.zhujuedepangbai.app sha256sum files/speaker/speaker.onnx) -join " ").Split()[0]
    if ($remoteHash -ne $digest) { throw "Device checksum mismatch." }
    Write-Output "Installed $name"
} finally {
    & $Adb @serialArg shell rm -f $transit 2>$null | Out-Null
}
