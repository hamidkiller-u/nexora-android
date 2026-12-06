param([Parameter(Mandatory=$true)][string]$SigningDirectory, [string]$RepositoryInitScript)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$privateDirectory = (Resolve-Path -LiteralPath $SigningDirectory).Path
$secrets = Get-Content -LiteralPath (Join-Path $privateDirectory 'signing-secrets.json') -Raw | ConvertFrom-Json
$env:NEXORA_KEYSTORE = Join-Path $privateDirectory $secrets.keystore
$env:NEXORA_STORE_PASSWORD = $secrets.storePassword
$env:NEXORA_KEY_PASSWORD = $secrets.keyPassword
$env:NEXORA_KEY_ALIAS = $secrets.alias
try {
    Push-Location $project
    $buildArguments = @('--max-workers=2', 'assembleRelease', 'testDebugUnitTest', 'lintDebug')
    if ($RepositoryInitScript) { $buildArguments += @('--offline', '-I', $RepositoryInitScript) }
    & .\gradlew.bat @buildArguments
    if ($LASTEXITCODE -ne 0) { throw 'Release build failed.' }
} finally {
    Pop-Location
    Remove-Item Env:NEXORA_KEYSTORE, Env:NEXORA_STORE_PASSWORD, Env:NEXORA_KEY_PASSWORD, Env:NEXORA_KEY_ALIAS -ErrorAction SilentlyContinue
}
