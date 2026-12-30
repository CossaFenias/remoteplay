# Device-only acceptance. Inputs are prebuilt APKs from one verified Actions run.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$AppApk,
    [Parameter(Mandatory)][string]$TestApk,
    [Parameter(Mandatory)][ValidateSet('armeabi-v7a','arm64-v8a')][string]$Abi
)
$ErrorActionPreference = 'Stop'
$application = (Resolve-Path -LiteralPath $AppApk).Path
$instrumentation = (Resolve-Path -LiteralPath $TestApk).Path
$devices = @(adb devices | Where-Object { $_ -match '\sdevice$' })
if ($devices.Count -ne 1) { throw 'Connect exactly one authorised Android device.' }
$deviceId = ($devices[0] -split '\s+')[0]

function Invoke-BridgeAdb {
    $result = & adb -s $deviceId @args
    if ($LASTEXITCODE -ne 0) { throw "ADB failed during $($args[0])" }
    return $result
}

$abis = (Invoke-BridgeAdb shell getprop ro.product.cpu.abilist) -split ','
$api = [int](Invoke-BridgeAdb shell getprop ro.build.version.sdk)
if ($api -lt 21 -or $abis -notcontains $Abi) { throw 'Unsupported API level or ABI.' }
$bits = if ($Abi -eq 'armeabi-v7a') { 32 } else { 64 }
$installed = Invoke-BridgeAdb shell pm list packages com.cossa.remoteplay.dev
if ($installed -match '^package:com\.cossa\.remoteplay\.dev(\.test)?$') {
    throw 'Development package already installed. Refusing to replace it.'
}
foreach ($apk in @($application, $instrumentation)) {
    $output = Invoke-BridgeAdb install -t $apk
    if ($output -notcontains 'Success') { throw "Installation failed: $output" }
}
$runner = 'com.cossa.remoteplay.dev.test/com.cossa.remoteplay.BridgeInstrumentation'
$result = Invoke-BridgeAdb shell am instrument -w -r -e expectedBits $bits $runner
$result | Write-Output
if ($result -notcontains 'INSTRUMENTATION_CODE: -1' -or
    $result -notcontains 'INSTRUMENTATION_RESULT: result=PASS 1000 cycles' -or
    $result -notcontains "INSTRUMENTATION_RESULT: bits=$bits" -or
    $result -notcontains "INSTRUMENTATION_RESULT: api=$api") {
    throw 'Device bridge test failed or returned an incomplete result.'
}
