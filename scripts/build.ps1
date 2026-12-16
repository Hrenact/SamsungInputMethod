# Run from an offline workspace with the matching source APK and assets.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    foreach ($line in Get-Content -LiteralPath 'scripts/inputs.sha256') {
        if (!$line.Trim()) { continue }
        $digest, $file = $line -split '  ',2
        if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing build input: $file" }
        if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $digest) {
            throw "Unexpected version or corrupt input: $file"
        }
    }
    foreach ($folder in 'original/sipdb/SOGOUDB','original/sipdb/SwiftKey/en_us_tf','original/sipdb/SwiftKey/ko') {
        if (!(Test-Path -LiteralPath $folder -PathType Container)) { throw "Missing language data: $folder" }
    }
    if (!(Test-Path 'original/icons.zip')) { throw 'Render the SPR icons on the Samsung device first. See docs/BUILD.md.' }
    if (Test-Path 'build/decoded') {
        throw 'Use a fresh checkout for a full build. For an indexed workspace run python src/build.py full.'
    }
    python src/inspect_dex.py
    if ($LASTEXITCODE) { throw 'DEX inspection failed.' }
    java -Xmx4g -jar tools/apktool.jar d -r original/SamsungKeyboard.apk -o build/decoded
    if ($LASTEXITCODE) { throw 'APK decomposition failed.' }
    python src/index.py
    if ($LASTEXITCODE) { throw 'Smali indexing failed.' }
    python src/build.py full
    if ($LASTEXITCODE) { throw 'Packaging failed.' }
} finally {
    Pop-Location
}
