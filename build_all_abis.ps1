# Builds 4 per-ABI APKs + 1 universal APK, then prints a ready-to-use version.json.
# Usage:  powershell -ExecutionPolicy Bypass -File build_all_abis.ps1
# NOTE: keep this file ASCII-only. PowerShell 5 decodes BOM-less files as GBK,
#       which corrupts the quotes around any non-ASCII text and breaks parsing.

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$props = @{}
Get-Content 'gradle.properties' | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)\s*$') {
        $props[$matches[1]] = $matches[2].Trim()
    }
}

$baseVersionCode = [int]$props['APP_VERSION_CODE']
$versionName = $props['APP_VERSION_NAME']
# The "afat" flavor always uses versionCode digit 9, see TelegramBuildAppPlugin.kt ABI_VERSION_CODES.
# All 5 APKs must share this exact value: version.json publishes a single version_code for every ABI.
$apkVersionCode = $baseVersionCode * 10 + 9

$outDir = Join-Path $PSScriptRoot 'apk_out'
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir | Out-Null
}

$wrapperJar = Join-Path $PSScriptRoot 'gradle\wrapper\gradle-wrapper.jar'
$abis = @('arm64-v8a', 'armeabi-v7a', 'x86_64', 'x86', '')

$built = @{}
foreach ($abi in $abis) {
    if ($abi -eq '') {
        $label = 'universal'
        $gradleArgs = @('-PABI=')
    } else {
        $label = $abi
        $gradleArgs = @("-PABI=$abi")
    }

    Write-Output ''
    Write-Output "===== building $label ====="

    & java -classpath $wrapperJar org.gradle.wrapper.GradleWrapperMain `
        ':TMessagesProj_App:assembleAfatRelease' @gradleArgs

    if ($LASTEXITCODE -ne 0) {
        Write-Output "!! build failed for $label -- aborting"
        exit 1
    }

    $apkName = "HtsGram-$label.apk"
    $src = Join-Path $PSScriptRoot "TMessagesProj_App\build\outputs\apk\afat\release\$apkName"
    if (-not (Test-Path $src)) {
        Write-Output "!! artifact not found: $src"
        exit 1
    }

    $dst = Join-Path $outDir $apkName
    Copy-Item $src $dst -Force
    $sizeMb = [math]::Round((Get-Item $dst).Length / 1MB, 1)
    Write-Output "   -> $dst  ($sizeMb MB)"
    $built[$label] = $apkName
}

Write-Output ''
Write-Output "===== version.json -- replace the host in each url (version_code is $apkVersionCode) ====="
$host0 = 'https://htsgram.haotis.top/apk'
@{
    version      = $versionName
    version_code = $apkVersionCode
    changelog    = ''
    files        = @{
        'arm64-v8a'   = "$host0/$($built['arm64-v8a'])"
        'armeabi-v7a' = "$host0/$($built['armeabi-v7a'])"
        'x86_64'      = "$host0/$($built['x86_64'])"
        'x86'         = "$host0/$($built['x86'])"
        'universal'   = "$host0/$($built['universal'])"
    }
} | ConvertTo-Json -Depth 5
