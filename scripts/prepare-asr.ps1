# Requires Python 3 and Android Platform-Tools. The default target is the sole ADB device.
[CmdletBinding()]
param(
    [string]$Serial = $env:ANDROID_SERIAL,
    [string]$Adb = "adb",
    [string]$Archive,
    [switch]$IncludeTestAudio,
    [switch]$PrepareOnly
)

$ErrorActionPreference = "Stop"
$model = "sherpa-onnx-streaming-zipformer-zh-14M-2023-02-23-mobile"
$digest = "d394cab72b17f788b8b09ffc610f5f070e610fecf022eedca2eae9e38be4f20a"
if (-not $Archive) {
    $Archive = Join-Path ([IO.Path]::GetTempPath()) "$model.tar.bz2"
    if (-not (Test-Path -LiteralPath $Archive -PathType Leaf)) {
        $download = "$Archive.$([guid]::NewGuid()).part"
        try {
            $url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/$model.tar.bz2"
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $download
            if ((Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash -ne $digest) {
                throw "Unexpected SHA-256 for downloaded speech model."
            }
            Move-Item -LiteralPath $download -Destination $Archive -Force
        } finally {
            if (Test-Path -LiteralPath $download) { Remove-Item -LiteralPath $download }
        }
    }
}
$Archive = (Resolve-Path -LiteralPath $Archive).Path
if ((Get-FileHash -LiteralPath $Archive -Algorithm SHA256).Hash -ne $digest) {
    throw "Unexpected SHA-256 for $Archive."
}

# Python's standard library handles bzip2 and preserves binary PCM/ONNX data on Windows.
$importer = @'
import hashlib
import io
import os
import subprocess
import sys
import tarfile
import tempfile
import uuid
import wave

archive, model, adb, serial, test_audio, prepare_only = sys.argv[1:]
device = [adb] + (["-s", serial] if serial != "-" else [])
run_as = device + ["shell", "-T", "run-as", "cn.zhujuedepangbai.app"]
destination = "files/asr"
staging = "cache/asr-import-" + uuid.uuid4().hex
install = prepare_only != "True"
members = {
    "encoder-epoch-99-avg-1.int8.onnx": "encoder-epoch-99-avg-1.int8.onnx",
    "decoder-epoch-99-avg-1.onnx": "decoder-epoch-99-avg-1.onnx",
    "joiner-epoch-99-avg-1.int8.onnx": "joiner-epoch-99-avg-1.int8.onnx",
    "tokens.txt": "tokens.txt",
}
if test_audio == "True":
    members["test_wavs/0.wav"] = "fixture-0.pcm"

if install:
    subprocess.run(run_as + ["mkdir", "-p", staging, destination], check=True)
verified = set()
try:
    with tarfile.open(archive, "r|bz2") as package:
        for entry in package:
            prefix = model + "/"
            path = entry.name[len(prefix):] if entry.name.startswith(prefix) else ""
            if not entry.isfile() or path not in members:
                continue
            payload = package.extractfile(entry).read()
            filename = members[path]
            if path.endswith(".wav"):
                with wave.open(io.BytesIO(payload)) as audio:
                    if (audio.getnchannels(), audio.getsampwidth(), audio.getframerate()) != (1, 2, 16000):
                        raise ValueError("Unexpected sample format")
                    payload = audio.readframes(audio.getnframes())
            if install:
                remote = staging + "/" + filename
                # Windows adb "shell -T" stdin is text-mode (0x1A truncates, CRLF
                # expands), and shell-v2 stdin streaming can drop large payloads.
                # Push to /data/local/tmp, then copy into the sandbox via run-as.
                with tempfile.NamedTemporaryFile(delete=False) as staged:
                    staged.write(payload)
                transit = "/data/local/tmp/asr-import-" + uuid.uuid4().hex
                try:
                    subprocess.run(device + ["push", staged.name, transit], check=True,
                                   stdout=subprocess.DEVNULL)
                    subprocess.run(run_as + ["dd", "if=" + transit, "of=" + remote,
                                             "bs=65536"], check=True, stdout=subprocess.DEVNULL)
                finally:
                    os.unlink(staged.name)
                    subprocess.run(device + ["shell", "rm", "-f", transit], check=False)
                result = subprocess.check_output(run_as + ["sha256sum", remote]).decode().split()
                if not result or result[0] != hashlib.sha256(payload).hexdigest():
                    raise ValueError("Device checksum mismatch for " + filename)
            verified.add(filename)
    if verified != set(members.values()):
        raise ValueError("Incomplete model archive")
    if install:
        # Each file has fixed, verified contents. Readers cannot open a partly written file.
        for filename in sorted(verified):
            subprocess.run(run_as + ["mv", staging + "/" + filename, destination + "/" + filename], check=True)
    print(("Installed" if install else "Verified") + " " + ", ".join(sorted(verified)))
finally:
    if install:
        subprocess.run(run_as + ["rm", "-rf", staging], check=False)
'@

if (-not $Serial) { $Serial = "-" }
$importer | & python - $Archive $model $Adb $Serial $IncludeTestAudio.IsPresent $PrepareOnly.IsPresent
if ($LASTEXITCODE -ne 0) { throw "ASR preparation failed (exit $LASTEXITCODE)." }
