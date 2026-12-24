param(
    [Parameter(Mandatory = $true)][int]$ProcessId,
    [Parameter(Mandatory = $true)][string]$AppName,
    [Parameter(Mandatory = $true)][string]$InstallDir,
    [Parameter(Mandatory = $true)][string]$SwapCommand,
    [Parameter(Mandatory = $true)][string]$LogFile,
    [Parameter(Mandatory = $true)][string]$ResultFile,
    [switch]$NoLaunch
)

$ErrorActionPreference = 'Stop'

function Write-Log([string]$Message) {
    Add-Content -LiteralPath $LogFile -Value ("{0:s} {1}" -f (Get-Date), $Message)
}

try {
    Write-Log "asking Windows to allow the update of $InstallDir"
    $swap = Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -Verb RunAs -WindowStyle Hidden -PassThru `
        -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-WindowStyle', 'Hidden', '-EncodedCommand', $SwapCommand
} catch {
    Write-Log "Windows didn't allow the update: $($_.Exception.Message)"
    Set-Content -LiteralPath $ResultFile -Value 'declined' -Encoding ASCII
    exit
}
Set-Content -LiteralPath $ResultFile -Value 'allowed' -Encoding ASCII
$swap.WaitForExit()
$app = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
if ($app) {
    $app.WaitForExit(120000) | Out-Null
}
if (-not $NoLaunch) {
    Write-Log "starting Isolated Tech again, as you"
    Start-Process -FilePath (Join-Path $InstallDir "$AppName.exe") -WorkingDirectory $InstallDir
}
