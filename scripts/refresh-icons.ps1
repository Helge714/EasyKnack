param(
    [string]$CoreRoot = (Join-Path (Split-Path -Parent $PSScriptRoot) '../GLSwing'),
    [string]$JdkHome,
    [string]$Maven,
    [switch]$CheckTools
)

# Development helper only: EasyKnack still consumes the installed Maven artifact.
$ErrorActionPreference = 'Stop'
try {
    $root = Split-Path -Parent $PSScriptRoot
    $CoreRoot = (Resolve-Path -LiteralPath $CoreRoot).Path
    if (!(Test-Path -LiteralPath "$CoreRoot/glswing-core/pom.xml")) {
        throw 'GLSwing checkout not found. Set -CoreRoot to the GLSwing parent project.'
    }
    if (!$JdkHome) {
        $compiler = Get-Command javac.exe -ErrorAction SilentlyContinue
        $candidates = @($env:JAVA_HOME)
        $candidates += @(Get-ChildItem "$env:USERPROFILE/.jdks" -Directory -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending | ForEach-Object FullName)
        if ($compiler) { $candidates += Split-Path -Parent (Split-Path -Parent $compiler.Source) }
        foreach ($candidate in $candidates) {
            if (!$candidate -or !(Test-Path -LiteralPath "$candidate/bin/javac.exe")) { continue }
            $version = & "$candidate/bin/javac.exe" -version 2>&1 | Out-String
            if ($LASTEXITCODE -eq 0 -and $version -match 'javac (\d+)' -and [int]$Matches[1] -ge 17) {
                $JdkHome = $candidate
                break
            }
        }
    }
    if (!$JdkHome -or !(Test-Path -LiteralPath "$JdkHome/bin/javac.exe")) {
        throw 'JDK 17 or newer is required. Set -JdkHome to its installation directory.'
    }
    if (!$Maven) {
        $command = Get-Command mvn.cmd -ErrorAction SilentlyContinue
        if ($command) { $Maven = $command.Source }
        else {
            $Maven = Get-ChildItem "$env:USERPROFILE/.m2/wrapper/dists" -Recurse -File -Filter mvn.cmd -ErrorAction SilentlyContinue |
                Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
        }
    }
    if (!$Maven -or !(Test-Path -LiteralPath $Maven -PathType Leaf)) {
        throw 'Maven not found. Install it on PATH or supply -Maven with the path to mvn.cmd.'
    }
    Write-Host "GLSwing: $CoreRoot"
    Write-Host "JDK: $JdkHome"
    Write-Host "Maven: $Maven"
    if ($CheckTools) { Write-Host 'Tools found. No files were rebuilt.'; exit 0 }

    $running = Get-CimInstance Win32_Process | Where-Object {
        $_.Name -ieq 'EasyKnack.exe' -or
        ($_.Name -in @('java.exe', 'javaw.exe') -and
            $_.CommandLine -match 'com\.vin\.easyknack\.EasyKnack|easy-knack-[^\s"]+\.jar')
    }
    if ($running) { throw 'Close all EasyKnack windows first, then run Refresh Icons again. Eclipse can stay open.' }

    $env:JAVA_HOME = $JdkHome
    $env:PATH = "$JdkHome/bin;$env:PATH"
    Write-Host '[1/2] Updating GLSwing resources and installing its Maven artifact...'
    & $Maven -B -f "$CoreRoot/pom.xml" -pl glswing-core -am '-Dmaven.test.skip=true' install
    if ($LASTEXITCODE -ne 0) { throw 'GLSwing build failed. See the Maven output above.' }
    Write-Host '[2/2] Updating EasyKnack resources for the Eclipse launch...'
    & $Maven -B -f "$root/pom.xml" -Peclipse-output resources:resources
    if ($LASTEXITCODE -ne 0) { throw 'EasyKnack resource update failed. See the Maven output above.' }
    Write-Host 'Icons refreshed. Start EasyKnack with its normal launch configuration.' -ForegroundColor Green
} catch {
    Write-Error "Icon refresh failed: $($_.Exception.Message)" -ErrorAction Continue
    exit 1
}
