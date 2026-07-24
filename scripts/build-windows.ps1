$ErrorActionPreference = 'Stop'

$GradleVersion = '9.6.1'
$GradleSha256 = '9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$BootstrapRoot = Join-Path $ProjectRoot '.gradle-bootstrap'
$Archive = Join-Path $BootstrapRoot "gradle-$GradleVersion-bin.zip"
$GradleHome = Join-Path $BootstrapRoot "gradle-$GradleVersion"
$GradleBat = Join-Path $GradleHome 'bin\gradle.bat'

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw 'Java was not found in PATH. Install Java 25 and reopen the terminal.'
}

#$JavaVersionOutput = (& java -version 2>&1 | Out-String)
#if ($JavaVersionOutput -notmatch 'version "25[\.]') {
#    throw "Java 25 is required. Current output:`n$JavaVersionOutput"
#}

New-Item -ItemType Directory -Force -Path $BootstrapRoot | Out-Null

if (-not (Test-Path $GradleBat)) {
    if (-not (Test-Path $Archive)) {
        Write-Host "Downloading Gradle $GradleVersion..."
        Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-$GradleVersion-bin.zip" -OutFile $Archive
    }

    $ActualHash = (Get-FileHash -Path $Archive -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($ActualHash -ne $GradleSha256) {
        Remove-Item -Force $Archive
        throw "Gradle archive checksum mismatch. Expected $GradleSha256 but received $ActualHash."
    }

    Write-Host "Extracting Gradle $GradleVersion..."
    Expand-Archive -Path $Archive -DestinationPath $BootstrapRoot -Force
}

Push-Location $ProjectRoot
try {
    & $GradleBat clean build --stacktrace
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}

Write-Host "Build complete: $ProjectRoot\build\libs"
