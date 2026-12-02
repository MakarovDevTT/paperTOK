# PowerShell, Windows: embeds the paperTOK module into a TikTok APK with LSPatch.
# Usage (PowerShell, from the paperTOK folder):
#   .\tools\patch.ps1 -Tiktok C:\path\tiktok.apk -LsPatch C:\path\lspatch.jar
# Split APKs: pass several paths, -Tiktok a.apk,b.apk
# LSPatch flags below are from memory of its CLI (-m embed module, -l 2 signature bypass, -f overwrite, -o out dir):
# confirm with: java -jar lspatch.jar --help
param(
    [Parameter(Mandatory = $true)][string[]]$Tiktok,
    [Parameter(Mandatory = $true)][string]$LsPatch,
    [string]$Module = "app\build\outputs\apk\debug\app-debug.apk",
    [string]$Out = "out"
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw "java not found in PATH (Android Studio ships a JDK: use its terminal)" }
foreach ($p in $Tiktok + @($LsPatch, $Module)) {
    if (-not (Test-Path $p)) { throw "missing file: $p" }
}

New-Item -ItemType Directory -Force -Path $Out | Out-Null
& java -jar $LsPatch @Tiktok -m $Module -l 2 -f -o $Out
if ($LASTEXITCODE -ne 0) { throw "lspatch failed, exit code $LASTEXITCODE" }

Write-Host "done, patched APK(s) in $Out"
