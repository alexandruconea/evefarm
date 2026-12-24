param(
    [Parameter(Mandatory = $true)][int]$ProcessId,
    [Parameter(Mandatory = $true)][string]$AppName,
    [Parameter(Mandatory = $true)][string]$InstallDir,
    [Parameter(Mandatory = $true)][string]$StagedDir,
    [Parameter(Mandatory = $true)][string]$LogFile,
    [string]$ArchivePath,
    [string]$ArchiveSha256,
    [int]$MoveAttempts = 40,
    [switch]$NoLaunch
)

$ErrorActionPreference = 'Stop'
$previousDir = "$InstallDir.old"
$unpackDir = "$InstallDir.unpack"
$logDir = Split-Path -Parent $LogFile
$failureFile = Join-Path $logDir 'update-failed.txt'
Set-Location -LiteralPath $logDir
[System.IO.Directory]::SetCurrentDirectory($logDir)

function Write-Log([string]$Message) {
    Add-Content -LiteralPath $LogFile -Value ("{0:s} {1}" -f (Get-Date), $Message)
}

function Move-Patiently([string]$From, [string]$To, [int]$Attempts) {
    for ($attempt = 1; $true; $attempt++) {
        try {
            Move-Item -LiteralPath $From -Destination $To
            return
        } catch {
            if ($attempt -ge $Attempts) {
                throw
            }
            Start-Sleep -Milliseconds 500
        }
    }
}

function Move-Children([string]$From, [string]$To, [string[]]$Names) {
    $done = @()
    try {
        foreach ($name in $Names) {
            Move-Item -LiteralPath (Join-Path $From $name) -Destination (Join-Path $To $name)
            $done += $name
        }
    } catch {
        foreach ($name in $done) {
            Move-Item -LiteralPath (Join-Path $To $name) -Destination (Join-Path $From $name) -ErrorAction SilentlyContinue
        }
        throw
    }
}

function Get-Sha256([string]$Path) {
    $stream = [IO.File]::OpenRead($Path)
    try {
        $sha = [Security.Cryptography.SHA256]::Create()
        return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '')
    } finally {
        $stream.Dispose()
    }
}

function Expand-Update([string]$Archive, [string]$Sha256, [string]$Into) {
    foreach ($leftover in $unpackDir, $Into) {
        if (Test-Path -LiteralPath $leftover) {
            Remove-Item -LiteralPath $leftover -Recurse -Force
        }
    }
    New-Item -ItemType Directory -Path $unpackDir | Out-Null
    $copy = Join-Path $unpackDir 'update.zip'
    Copy-Item -LiteralPath $Archive -Destination $copy
    if ((Get-Sha256 $copy) -ne $Sha256) {
        throw "the downloaded update was changed after Isolated Tech checked its signature"
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $files = Join-Path $unpackDir 'files'
    [System.IO.Compression.ZipFile]::ExtractToDirectory($copy, $files)
    $app = Join-Path $files $AppName
    if (-not (Test-Path -LiteralPath (Join-Path $app "$AppName.exe") -PathType Leaf) -or
        -not (Test-Path -LiteralPath (Join-Path $app 'app\evefarm.jar') -PathType Leaf)) {
        throw "the update doesn't contain $AppName.exe"
    }
    Move-Item -LiteralPath $app -Destination $Into
    Remove-Item -LiteralPath $unpackDir -Recurse -Force
}

try {
    Write-Log "waiting for Isolated Tech (pid $ProcessId) to exit"
    $process = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
    if ($process -and -not $process.WaitForExit(120000)) {
        throw "Isolated Tech did not exit"
    }
    $appPrefix = $InstallDir.TrimEnd('\') + '\'
    $deadline = (Get-Date).AddSeconds(60)
    while ((Get-Date) -lt $deadline) {
        $running = Get-Process -ErrorAction SilentlyContinue |
            Where-Object { $_.Path -and $_.Path.StartsWith($appPrefix, [System.StringComparison]::OrdinalIgnoreCase) }
        if (-not $running) { break }
        Start-Sleep -Milliseconds 500
    }
    if ($ArchivePath) {
        Expand-Update $ArchivePath $ArchiveSha256 $StagedDir
    }
    $newNames = @(Get-ChildItem -LiteralPath $StagedDir -Force | ForEach-Object { $_.Name })
    if (Test-Path -LiteralPath $previousDir) {
        Remove-Item -LiteralPath $previousDir -Recurse -Force
    }
    $moved = $false
    $lastError = ''
    try {
        Move-Patiently $InstallDir $previousDir $MoveAttempts
        $moved = $true
    } catch {
        $lastError = $_.Exception.Message
    }
    if ($moved) {
        Move-Item -LiteralPath $StagedDir -Destination $InstallDir
        foreach ($own in Get-ChildItem -LiteralPath $previousDir -Force) {
            $target = Join-Path $InstallDir $own.Name
            if (Test-Path -LiteralPath $target) {
                continue
            }
            try {
                Move-Patiently $own.FullName $target 10
            } catch {
                Write-Log "couldn't move $($own.Name) back into the app folder: $($_.Exception.Message)"
            }
        }
    } else {
        Write-Log "the app folder is open in another program ($lastError); replacing the files inside it instead"
        New-Item -ItemType Directory -Path $previousDir -Force | Out-Null
        $oldNames = @(Get-ChildItem -LiteralPath $InstallDir -Force |
            Where-Object { $newNames -contains $_.Name } | ForEach-Object { $_.Name })
        try {
            Move-Children $InstallDir $previousDir $oldNames
        } catch {
            throw "the current version's files are still in use ($($_.Exception.Message))"
        }
        try {
            Move-Children $StagedDir $InstallDir $newNames
        } catch {
            $reason = $_.Exception.Message
            Move-Children $previousDir $InstallDir $oldNames
            throw "the new version couldn't be put in place ($reason)"
        }
        Remove-Item -LiteralPath $StagedDir -Recurse -Force -ErrorAction SilentlyContinue
    }
    Write-Log "installed the new version in $InstallDir"
    Remove-Item -LiteralPath $failureFile -ErrorAction SilentlyContinue
    if ($ArchivePath) {
        try {
            Remove-Item -LiteralPath $previousDir -Recurse -Force
        } catch {
            Write-Log "couldn't remove the previous version: $($_.Exception.Message)"
        }
    }
} catch {
    $reason = $_.Exception.Message
    Write-Log "update failed: $reason"
    foreach ($leftover in $unpackDir, $(if ($ArchivePath) { $StagedDir })) {
        if ($leftover -and (Test-Path -LiteralPath $leftover)) {
            Remove-Item -LiteralPath $leftover -Recurse -Force -ErrorAction SilentlyContinue
        }
    }
    try {
        Set-Content -LiteralPath $failureFile -Value $reason -Encoding UTF8
    } catch {
        Write-Log "could not record the failure for Isolated Tech"
    }
    if (-not (Test-Path -LiteralPath $InstallDir) -and (Test-Path -LiteralPath $previousDir)) {
        Move-Item -LiteralPath $previousDir -Destination $InstallDir
        Write-Log "restored the previous version"
    }
}

if (-not $NoLaunch) {
    Start-Process -FilePath (Join-Path $InstallDir "$AppName.exe") -WorkingDirectory $InstallDir
}
