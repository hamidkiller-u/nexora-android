param([string]$Go = 'go')
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$oldGoos = $env:GOOS; $oldGoarch = $env:GOARCH; $oldCgo = $env:CGO_ENABLED; $oldGoarm = $env:GOARM
try {
  Push-Location (Join-Path $project 'native/dnstt')
  $env:GOOS = 'linux'; $env:CGO_ENABLED = '0'
  # Android executes this static ELF from nativeLibraryDir. No JNI or libc dependency.
  foreach ($spec in @(@('arm64-v8a','arm64'), @('armeabi-v7a','arm'))) {
    $env:GOARCH = $spec[1]; $env:GOARM = '7'
    $dest = Join-Path $project ('app/src/main/jniLibs/' + $spec[0] + '/libdnstt.so')
    & $Go build -trimpath -buildvcs=false -ldflags='-s -w' -o $dest ./dnstt-client
    if ($LASTEXITCODE -ne 0) { throw 'DNSTT build failed' }
  }
} finally {
  Pop-Location
  $env:GOOS = $oldGoos; $env:GOARCH = $oldGoarch; $env:CGO_ENABLED = $oldCgo; $env:GOARM = $oldGoarm
}
