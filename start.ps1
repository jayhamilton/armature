# Builds and starts Armature on Windows: the backend (http://localhost:8080) and the React host
# (http://localhost:4200). start.sh does the same on macOS and Linux; change both together.
#
#   .\start.cmd
#
# start.cmd runs this file, whatever the machine's script policy. Ctrl+C stops both. Logs are in .cache\logs\.
# Works with the Windows PowerShell 5.1 that Windows ships.

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$packages = Join-Path $root 'web/packages'
$react = Join-Path $root 'web/hosts/react'
$logs = Join-Path $root '.cache/logs'

# Both ports are fixed: the backend accepts sign in only from the addresses it has registered.
$backendPort = 8080
$reactPort = 4200

function Say($text) { Write-Host "`n==> $text" }

# Runs a program in a folder, and stops this script when the program fails.
function Invoke-In($folder, $program, [string[]]$arguments) {
    Push-Location $folder
    try {
        & $program @arguments
        if ($LASTEXITCODE -ne 0) { throw "$program $arguments failed in $folder" }
    } finally {
        Pop-Location
    }
}

# --- Checks ---------------------------------------------------------------------------------------------------------

# The backend targets Java 25. Use JAVA_HOME if it fits, then the java on the PATH, then the usual install folders.
function Find-Java {
    $homes = @($env:JAVA_HOME)
    $onPath = Get-Command java.exe -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($onPath) { $homes += Split-Path (Split-Path $onPath.Source) }
    $folders = @("$HOME/.jdks/*", "$HOME/.jdks/*/*")
    if ($env:ProgramFiles) {
        $folders += 'Java', 'Eclipse Adoptium', 'Microsoft', 'Amazon Corretto', 'Zulu', 'BellSoft' |
            ForEach-Object { "$env:ProgramFiles/$_/*" }
    }
    $homes += Get-ChildItem -Path $folders -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }

    foreach ($candidate in $homes) {
        if (-not $candidate) { continue }
        $release = Join-Path $candidate 'release' # Every JDK states its version in this file.
        if (-not (Test-Path (Join-Path $candidate 'bin/javac.exe')) -or -not (Test-Path $release)) { continue }
        if ((Get-Content $release -Raw) -match 'JAVA_VERSION="(\d+)' -and [int]$Matches[1] -ge 25) { return $candidate }
    }
}

function Test-PortInUse($port) {
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    return @($listeners | Where-Object { $_.Port -eq $port }).Count -gt 0
}

# --- Build ----------------------------------------------------------------------------------------------------------

function Install-Dependencies($folder) { Invoke-In $folder 'npm.cmd' @('ci', '--no-fund', '--no-audit') }

# True when a folder's dependencies are missing or older than its lock file.
function Test-InstallNeeded($folder) {
    $installed = Join-Path $folder 'node_modules/.package-lock.json'
    if (-not (Test-Path $installed)) { return $true }
    # -Force, because PowerShell on macOS and Linux treats a name that starts with a dot as hidden.
    return (Get-Item (Join-Path $folder 'package-lock.json')).LastWriteTime -gt (Get-Item $installed -Force).LastWriteTime
}

# A folder's files with their contents' hashes, without the tests, which packages are installed without.
function Get-Fingerprint($folder) {
    if (-not (Test-Path $folder)) { return '' }
    $base = (Get-Item $folder).FullName
    $lines = Get-ChildItem $base -Recurse -File |
        Where-Object { $_.Name -notlike '*.test.*' -and $_.Name -notlike '*.test-support.*' } |
        ForEach-Object { $_.FullName.Substring($base.Length) + ' ' + (Get-FileHash $_.FullName).Hash }
    return ($lines | Sort-Object) -join "`n"
}

# The host installs a packed copy of each shared package, not a link, so a rebuilt package has to be installed again.
function Test-PackageCurrent($package) {
    $built = Get-Fingerprint (Join-Path $packages "$package/dist")
    return $built -eq (Get-Fingerprint (Join-Path $react "node_modules/@armature/$package/dist"))
}

# --- Start ----------------------------------------------------------------------------------------------------------

# True when an address answers, even with an HTTP error.
function Test-Answers($url) {
    try {
        Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 3 | Out-Null
        return $true
    } catch {
        return $null -ne $_.Exception.Response
    }
}

# Starts a program in the background. Windows PowerShell needs separate files for its output and its errors.
function Start-Logged($name, $program, $arguments, $folder) {
    return Start-Process $program -ArgumentList $arguments -WorkingDirectory $folder -NoNewWindow -PassThru `
        -RedirectStandardOutput (Join-Path $logs "$name.log") -RedirectStandardError (Join-Path $logs "$name.err.log")
}

# Waits until an address answers; shows the end of the logs if its process stops first.
function Wait-Until-Answers($name, $process, $url) {
    while (-not (Test-Answers $url)) {
        if ($process.HasExited) {
            Get-Content (Join-Path $logs "$name.log") -Tail 30 | Write-Host
            Get-Content (Join-Path $logs "$name.err.log") -Tail 30 | Write-Host
            throw "the $name stopped while starting. Full logs: $logs"
        }
        Start-Sleep -Seconds 1
    }
}

$started = @()
$oldJavaHome = $env:JAVA_HOME
$oldPullStrategy = $env:SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY
$oldBackendUrl = $env:ARMATURE_BACKEND_URL
$exitCode = 0
try {
    $java = Find-Java
    if (-not $java) { throw 'no JDK 25 or later found. Install one, or set JAVA_HOME to it.' }
    $env:JAVA_HOME = $java

    foreach ($tool in 'node', 'npm.cmd') {
        if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "$tool is not installed, or not on the PATH." }
    }
    foreach ($port in $backendPort, $reactPort) {
        if (Test-PortInUse $port) {
            throw "port $port is already in use. See by what: Get-NetTCPConnection -State Listen -LocalPort $port"
        }
    }

    foreach ($package in 'core', 'elements') {
        Say "Building @armature/$package"
        $folder = Join-Path $packages $package
        if (Test-InstallNeeded $folder) { Install-Dependencies $folder }
        Invoke-In $folder 'npm.cmd' @('run', '--silent', 'build')
    }

    Say 'Preparing the React host'
    # Vite is started without npm, so that Ctrl+C meets no batch file. That skips npm's predev step, which is run here.
    $vite = @('node_modules/vite/bin/vite.js', '--port', $reactPort, '--strictPort')
    if (-not (Test-PackageCurrent 'core') -or -not (Test-PackageCurrent 'elements')) {
        Install-Dependencies $react
        $vite += '--force' # Vite keeps a copy of the packages too.
    } elseif (Test-InstallNeeded $react) {
        Install-Dependencies $react
    }
    Invoke-In $react 'npm.cmd' @('run', '--silent', 'help:copy')

    Say 'Building the backend (without its tests)'
    Invoke-In $backend (Join-Path $backend 'mvnw.cmd') @('-q', '-Dmaven.test.skip=true', 'package')
    $jar = Get-ChildItem (Join-Path $backend 'target/armature-ms-*.jar') |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1

    # With no Ollama to download a model from, the backend would stop at startup. Everything but the assistant works
    # without it.
    $ollama = 'http://localhost:11434'
    if ($env:SPRING_AI_OLLAMA_BASE_URL) { $ollama = $env:SPRING_AI_OLLAMA_BASE_URL }
    $usesOllama = -not $env:AGENT_CHAT_MODEL -or $env:AGENT_CHAT_MODEL -eq 'ollama'
    if ($usesOllama -and -not $env:SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY -and -not (Test-Answers "$ollama/api/tags")) {
        Say 'Ollama is not running: starting without the assistant'
        $env:SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY = 'never'
    }

    New-Item $logs -ItemType Directory -Force | Out-Null

    Say 'Starting the backend'
    $backendProcess = Start-Logged 'backend' (Join-Path $java 'bin/java.exe') @('-jar', "target/$($jar.Name)") $backend
    $started += $backendProcess
    Wait-Until-Answers 'backend' $backendProcess "http://localhost:$backendPort/actuator/health"

    Say 'Starting the React host'
    $env:ARMATURE_BACKEND_URL = "http://localhost:$backendPort"
    $reactProcess = Start-Logged 'react' 'node' $vite $react
    $started += $reactProcess
    Wait-Until-Answers 'react' $reactProcess "http://localhost:$reactPort"

    $password = 'armature-demo'
    if ($env:ARMATURE_DEMO_PASSWORD) { $password = $env:ARMATURE_DEMO_PASSWORD }
    Write-Host @"

Armature is running.

  React host   http://localhost:$reactPort
  Backend      http://localhost:$backendPort   (API: /swagger-ui.html)
  Sign in      alice@example.com, password $password
  Logs         $logs

Press Ctrl+C to stop both.
"@

    while (-not $backendProcess.HasExited -and -not $reactProcess.HasExited) { Start-Sleep -Seconds 1 }
    if ($backendProcess.HasExited) { throw "the backend stopped. See $logs" }
    throw "the React host stopped. See $logs"
} catch {
    Write-Host "`nError: $($_.Exception.Message)" -ForegroundColor Red
    $exitCode = 1
} finally {
    # Runs on Ctrl+C too.
    if ($started) { Say 'Stopping' }
    foreach ($process in $started) {
        if (-not $process.HasExited) { Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue }
    }
    $env:JAVA_HOME = $oldJavaHome
    $env:SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY = $oldPullStrategy
    $env:ARMATURE_BACKEND_URL = $oldBackendUrl
}
exit $exitCode
