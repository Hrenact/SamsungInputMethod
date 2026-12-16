# 本地构建与安装

从仓库根目录运行 PowerShell 命令。实测环境为 Windows、PowerShell 7、JDK 17、Python 3.14、Android SDK Platform 36 和 Build Tools 36.1.0。将 `python`、`java`、`javac`、`keytool` 和 `adb` 加入 PATH。

## 1. 准备构建工具

把以下三个文件保存在本地 `tools/` 目录。构建脚本会按 [输入文件清单](../scripts/inputs.sha256) 验证 SHA-256。

| 工具 | 保存为 |
| --- | --- |
| [Apktool 2.12.1](https://github.com/iBotPeaches/Apktool/releases/download/v2.12.1/apktool_2.12.1.jar) | `tools/apktool.jar` |
| [dexlib2 2.5.2](https://repo.maven.apache.org/maven2/org/smali/dexlib2/2.5.2/dexlib2-2.5.2.jar) | `tools/dexlib2.jar` |
| [Guava 33.3.1-jre](https://repo.maven.apache.org/maven2/com/google/guava/guava/33.3.1-jre/guava-33.3.1-jre.jar) | `tools/guava.jar` |

先设置实际 SDK 路径。也可以将路径单独写入仓库根目录的 `.android-sdk`，该文件已被 Git 忽略。

~~~powershell
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$android = Join-Path $env:ANDROID_HOME 'platforms\android-36\android.jar'
$bt = Join-Path $env:ANDROID_HOME 'build-tools\36.1.0'
adb devices -l
~~~

## 2. 准备本地素材

使用自己有权使用的原包和配套资源。版本与 [校验值](../scripts/inputs.sha256) 不一致时，先检查固件差异。版本不匹配可能导致补丁定位到错误的类。只需系统自带资源，无需导出用户词库、账号或剪贴板。

~~~text
original/
├── SamsungKeyboard.apk                 # com.samsung.android.honeyboard 5.9.31.3
├── OneUISans-VF.ttf                    # /system/fonts/
├── libSDKRecognitionText.spensdk.samsung.so  # /system/lib64/
├── HWRDB/data/
│   ├── hwr_zh_CN.dat
│   └── hwr_en_US.dat
├── sipdb/                              # 来自 /prism/sipdb/
│   ├── SOGOUDB/
│   └── SwiftKey/
│       ├── en_us_tf/
│       └── ko/
└── icons.zip                           # 见下一步
~~~

在已授权的 S24+ 上可用以下命令定位原包和手写模型。将占位符换为 `adb devices -l` 中对应设备的序列号。只使用与源机匹配的路径。

~~~powershell
$source = '<S24+ 序列号>'
adb -s $source shell getprop ro.product.model
adb -s $source shell pm path com.samsung.android.honeyboard
adb -s $source shell 'find /prism /system /product -name hwr_zh_CN.dat -o -name hwr_en_US.dat 2>/dev/null'
~~~

使用 `adb -s $source pull` 把上表中的文件放至本地对应位置。保留词库的子目录和隐藏文件。不要将其他应用或备份文件放进 `sipdb/`，该目录会整体打包。

## 3. 渲染 SPR 图标

已有配套的 `icons.zip` 可直接跳到第 4 步。原包中的 78 个 BMP 路径实际对应 SPR 资源。[Render.java](../src/Render.java) 调用三星绘制类，将图标渲染成 PNG，压缩包内保留原路径。以下命令在源机临时目录运行渲染器，不安装应用。

~~~powershell
$pkg = 'com.samsung.android.honeyboard'
$apk = ((adb -s $source shell pm path $pkg | Select-Object -First 1) -replace '^package:', '').Trim()
if (!$apk.EndsWith('.apk')) { throw 'Missing keyboard APK' }
New-Item -ItemType Directory -Force build/spr | Out-Null
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $android -d build/spr src/Render.java
& "$bt/d8.bat" --min-api 33 --lib $android --output build/spr build/spr/Render.class
$tmp = '/data/local/tmp/x80-spr-' + [guid]::NewGuid().ToString('N')
adb -s $source shell mkdir $tmp
try {
    adb -s $source push build/spr/classes.dex "$tmp/classes.dex"
    adb -s $source shell "chmod 444 $tmp/classes.dex && CLASSPATH=$tmp/classes.dex:$apk app_process /system/bin Render $apk $tmp/icons.zip"
    if ($LASTEXITCODE) { throw 'Icon rendering failed' }
    adb -s $source pull "$tmp/icons.zip" original/icons.zip
} finally {
    adb -s $source shell "rm -f $tmp/classes.dex $tmp/icons.zip && rmdir $tmp"
}
~~~

## 4. 构建和签名

首次构建使用下方脚本。它会核验输入、解析 DEX、调用 Apktool、索引 Smali、合并补丁并签名。请预留数 GB 磁盘空间。

~~~powershell
./scripts/build.ps1
& "$bt/apksigner.bat" verify --verbose dist/HoneyBoard-X80.apk
~~~

已有同版本的 `build/decoded` 和索引时，运行 `python src/build.py full` 重新打包。首次签名会在用户目录的 `.android/honeyboard-x80/` 生成密钥和口令文件。妥善保管两者，覆盖升级必须沿用同一密钥。不同时间生成的 APK 哈希可能不同。

## 5. 安装、切换和核验

以下命令只针对已测试的 vivo X80（V2183A）。请保留可用的备用输入法。遇到签名不匹配时请检查密钥，不要直接卸载已有版本，卸载会清除设置和历史。

~~~powershell
$target = '<X80 序列号>'
adb -s $target shell getprop ro.product.model
adb -s $target install -r dist/HoneyBoard-X80.apk
./switch-keyboard.ps1 Samsung -Serial $target
./verify.ps1 -Serial $target
~~~

核验脚本比较本机和手机上的 APK 哈希，检查启用状态、默认输入法、部分权限和当前可读的崩溃缓冲区。仅连接一台已授权的 V2183A 时可以省略 `-Serial`。若保留了 vivo 百度输入法定制版，可运行 `./switch-keyboard.ps1 Baidu -Serial $target` 切回。

[返回项目说明](../README.md) · [查看实测范围](TESTING.md)
