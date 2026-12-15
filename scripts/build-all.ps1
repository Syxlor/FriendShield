param(
    [string[]]$Versions = @()
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootDir = Split-Path -Parent $scriptDir
Push-Location $rootDir

try {
    if (-not $Versions -or $Versions.Count -eq 0) {
        $Versions = Get-ChildItem "versions" -Filter "*.properties" |
            ForEach-Object { $_.BaseName } |
            Sort-Object {
                $parts = $_ -split '\.'
                [int]$parts[0] * 1000000 + [int]$parts[1] * 1000 + $(if ($parts.Length -ge 3) { [int]$parts[2] } else { 0 })
            }
    }

    Write-Host "Running :core unit tests..." -ForegroundColor Cyan
    .\gradlew.bat :core:test --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Core unit tests failed." }

    foreach ($v in $Versions) {
        Write-Host "Building FriendShield for Minecraft $v..." -ForegroundColor Cyan
        .\gradlew.bat :mod:build --no-daemon "-PtargetMc=$v"
        if ($LASTEXITCODE -ne 0) { throw "Build failed for Minecraft $v" }
    }

    Write-Host "All requested builds completed cleanly into releases/." -ForegroundColor Green
} finally {
    Pop-Location
}
