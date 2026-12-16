param(
    [Parameter(Mandatory)][ValidateSet('Samsung','Baidu')][string]$Keyboard,
    [string]$Serial = $env:ANDROID_SERIAL
)
$ErrorActionPreference='Stop'
$phone = & "$PSScriptRoot/scripts/resolve-x80.ps1" -Serial $Serial
$target = if ($Keyboard -eq 'Samsung') {
    'local.vivo.honeyboard/com.samsung.android.honeyboard.service.HoneyBoardService'
} else {
    'com.baidu.input_vivo/.ImeVivoService'
}
if ((adb -s $phone shell getprop ro.product.model) -ne 'V2183A') { throw 'Connect the authorized Vivo X80.' }
if ((adb -s $phone shell ime list -a -s) -notcontains $target) { throw 'Keyboard is not installed.' }
adb -s $phone shell ime enable $target
if ($LASTEXITCODE -ne 0) { throw 'Unable to enable keyboard.' }
adb -s $phone shell ime set $target
if ($LASTEXITCODE -ne 0) { throw 'Unable to select keyboard.' }
Start-Sleep -Milliseconds 900
if ((adb -s $phone shell settings get secure default_input_method) -ne $target) { throw 'Keyboard selection did not persist.' }
"Default keyboard: $target"
