param([string]$Serial = $env:ANDROID_SERIAL)
$ErrorActionPreference = 'Stop'
if (-not $Serial) {
    $targets = @(adb devices | ForEach-Object {
        if ($_ -match '^(\S+)\s+device\s*$') {
            $id = $Matches[1]
            if ((adb -s $id shell getprop ro.product.model) -eq 'V2183A') { $id }
        }
    })
    if ($targets.Count -ne 1) { throw 'Connect one authorized X80 or supply -Serial.' }
    $Serial = $targets[0]
}
if ((adb -s $Serial shell getprop ro.product.model) -ne 'V2183A') {
    throw 'Expected vivo X80 (V2183A).'
}
$Serial
