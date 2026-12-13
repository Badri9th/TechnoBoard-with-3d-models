param(
    [string]$VersionName,
    [string]$ReleaseNotes
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$gradlePath = Join-Path $root "app\build.gradle.kts"
$versionJsonPath = Join-Path $root "version.json"

$gradle = Get-Content $gradlePath -Raw
if ($gradle -notmatch 'versionCode\s*=\s*overrideVersionCode\s*\?:\s*(\d+)') {
    throw "Could not find versionCode in $gradlePath"
}
$oldCode = [int]$Matches[1]
$newCode = $oldCode + 1

if ($gradle -notmatch 'versionName\s*=\s*overrideVersionName\s*\?:\s*"([^"]+)"') {
    throw "Could not find versionName in $gradlePath"
}
$oldName = $Matches[1]

if ([string]::IsNullOrWhiteSpace($VersionName)) {
    $parts = $oldName.Split('.')
    if ($parts.Length -eq 3 -and ($parts[2] -as [int]) -ne $null) {
        $VersionName = "$($parts[0]).$($parts[1]).$([int]$parts[2] + 1)"
    } else {
        $VersionName = "$oldName.1"
    }
}

$gradle = $gradle -replace '(versionCode\s*=\s*overrideVersionCode\s*\?:\s*)\d+', "`${1}$newCode"
$gradle = $gradle -replace '(versionName\s*=\s*overrideVersionName\s*\?:\s*)"[^"]+"', "`${1}`"$VersionName`""
Set-Content -Path $gradlePath -Value $gradle -NoNewline -Encoding UTF8

$json = Get-Content $versionJsonPath -Raw | ConvertFrom-Json
$json.versionCode = $newCode
$json.versionName = $VersionName
if (-not [string]::IsNullOrWhiteSpace($ReleaseNotes)) {
    $json.releaseNotes = $ReleaseNotes
}
$json | ConvertTo-Json -Depth 4 | Set-Content -Path $versionJsonPath -Encoding UTF8

Write-Host "Bumped version: $oldName ($oldCode) -> $VersionName ($newCode)"
