param([Parameter(Mandatory=$true)][string]$ApkPath,[Parameter(Mandatory=$true)][string]$Destination)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$apk = (Resolve-Path -LiteralPath $ApkPath).Path
New-Item -ItemType Directory -Path $Destination -Force | Out-Null
$siteOutput = (Resolve-Path -LiteralPath $Destination).Path
Copy-Item -Path (Join-Path $project 'site\*') -Destination $siteOutput -Recurse -Force
$downloads = Join-Path $siteOutput 'downloads'
New-Item -ItemType Directory -Path $downloads -Force | Out-Null
Copy-Item -LiteralPath $apk -Destination (Join-Path $downloads 'Nexora-Android-2.0.0-preview.apk') -Force
Write-Output "Site deployment bundle prepared: $siteOutput"
