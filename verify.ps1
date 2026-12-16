param([string]$Serial = $env:ANDROID_SERIAL)
$ErrorActionPreference = 'Stop'
$phone = & "$PSScriptRoot/scripts/resolve-x80.ps1" -Serial $Serial
$package = 'local.vivo.honeyboard'
$component = "$package/com.samsung.android.honeyboard.service.HoneyBoardService"
$apkPath = Join-Path $PSScriptRoot 'dist\HoneyBoard-X80.apk'
$devicePath = (adb -s $phone shell pm path $package | Select-Object -First 1) -replace '^package:',''
if (!$devicePath -or !$devicePath.StartsWith('/data/app/')) { throw 'Keyboard APK not found on the X80.' }
$localHash = (Get-FileHash -LiteralPath $apkPath -Algorithm SHA256).Hash.ToLowerInvariant()
$remoteHash = ((adb -s $phone shell sha256sum $devicePath.Trim()) -split ' ')[0]
$details = adb -s $phone shell dumpsys package $package
$update = (($details | Select-String 'lastUpdateTime=' | Select-Object -First 1).Line -split '=')[1].Trim()
$uidKeyboard = ((adb -s $phone shell pm list packages -U $package) -replace '.*uid:','').Trim()
$since = $update.Substring(5) + '.000'
$messages = adb -s $phone logcat --uid=$uidKeyboard -b crash -d -T "$since"
if ($LASTEXITCODE -ne 0) { throw 'Unable to read logcat.' }
$crashes = @($messages | Select-String 'FATAL EXCEPTION|Fatal signal|>>> local.vivo.honeyboard <<<')
$enabled = (adb -s $phone shell settings get secure enabled_input_methods).Trim()
$active = (adb -s $phone shell settings get secure default_input_method).Trim()
$bound = adb -s $phone shell dumpsys input_method | Select-String '^\s*mCurId=|^ language.json  :|^buttonAndSymbolLayout :|^useAlternativeChar :|^keyboardSwipeType :|^useKeyTapFeedback|^useAutoCaps :|^useAutoPunctuate :|^useNumberKeyFirstLine :|^useToolbar :' | ForEach-Object { $_.Line.Trim() }
$guarded = $details | Select-String '^\s+android.permission.(INTERNET|RECORD_AUDIO|READ_CONTACTS|READ_PHONE_STATE|CAMERA|READ_MEDIA_IMAGES)\s*$'
"Checked on device $(adb -s $phone shell date)"
"Package updated $update"
"Local   $localHash"
"Device  $remoteHash"
"Enabled $enabled"
"Default $active"
$bound
"Fatal log entries for the app UID since the last APK update in available crash buffer: $($crashes.Count)"
"Internet, mic, contacts, phone state, camera or photo permissions declared: $(@($guarded).Count)"
if ($active -ne $component -or !$enabled.Contains($component) -or $localHash -ne $remoteHash -or $crashes.Count -gt 0 -or $guarded) { throw 'Verification failed.' }
