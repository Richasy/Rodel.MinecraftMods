param(
    [string]$ReleaseTag = 'v0.1.0',
    [string]$ReleaseRepository = 'Richasy/Rodel.MinecraftMods',
    [string]$Java25Home = '',
    [string]$Java21Home = '',
    [switch]$SkipPrimaryTests
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot

function Resolve-Jdk([string]$Requested, [int]$MinMajor, [int]$MaxMajor = 999) {
    $candidates = if ($Requested) { @($Requested) } else {
        @($env:JAVA_HOME) +
        @(Get-Command javac -All -ErrorAction SilentlyContinue | ForEach-Object { Split-Path -Parent (Split-Path -Parent $_.Source) }) +
        @(foreach ($root in @(
            (Join-Path $env:USERPROFILE '.rmcl\dependencies\java'),
            (Join-Path $env:USERPROFILE '.jdks'),
            (Join-Path $env:ProgramFiles 'Java'),
            (Join-Path $env:ProgramFiles 'Eclipse Adoptium'),
            (Join-Path $env:ProgramFiles 'Microsoft')
        )) {
            if (Test-Path -LiteralPath $root -PathType Container) {
                Get-ChildItem -LiteralPath $root -Directory | ForEach-Object {
                    $_.FullName
                    $rt = Join-Path $_.FullName 'runtime'
                    if (Test-Path -LiteralPath $rt -PathType Container) { $rt }
                }
            }
        })
    }
    foreach ($c in ($candidates | Where-Object { $_ } | Select-Object -Unique)) {
        $javac = Join-Path $c 'bin/javac.exe'
        $rel = Join-Path $c 'release'
        if (-not ([IO.File]::Exists($javac) -and [IO.File]::Exists($rel))) { continue }
        $content = [IO.File]::ReadAllText($rel)
        $major = if ($content -match '(?m)^JAVA_VERSION="1\.(\d+)(?:[."]|_)') { [int]$Matches[1] }
            elseif ($content -match '(?m)^JAVA_VERSION="(\d+)(?:[."]|-)') { [int]$Matches[1] }
            else { 0 }
        if ($major -ge $MinMajor -and $major -le $MaxMajor) { return [IO.Path]::GetFullPath($c) }
    }
    throw "Required JDK $MinMajor..$MaxMajor not found. Pass -Java25Home / -Java21Home or set JAVA_HOME."
}

$jdk25 = Resolve-Jdk $Java25Home 25
$jdk21 = Resolve-Jdk $Java21Home 21 24
Write-Output "Using JDK 25: $jdk25"
Write-Output "Using JDK 21: $jdk21"

$stagingRoot = Join-Path $repo 'build/release-staging'
if (Test-Path -LiteralPath $stagingRoot) {
    $resolvedStaging = [IO.Path]::GetFullPath($stagingRoot)
    $expectedPrefix = [IO.Path]::GetFullPath((Join-Path $repo 'build')) + [IO.Path]::DirectorySeparatorChar
    if (-not $resolvedStaging.StartsWith($expectedPrefix, [StringComparison]::OrdinalIgnoreCase)) {
        throw "Unexpected staging directory: $resolvedStaging"
    }
    Remove-Item -LiteralPath $resolvedStaging -Recurse -Force
}
[IO.Directory]::CreateDirectory($stagingRoot) | Out-Null

$env:JAVA_HOME = $jdk25
$gradleNet = @('-Dorg.gradle.internal.http.connectionTimeout=20000', '-Dorg.gradle.internal.http.socketTimeout=20000')
$rootGradlew = Join-Path $repo 'gradlew.bat'

# 1. Primary MC 26.4 Fabric build and the standalone Terra Vista 26.3 target
Push-Location $repo
try {
    [string[]]$primaryTasks = if ($SkipPrimaryTests) { 'stagePrimary264', 'stageTerraVista263' } else { 'verifyAll' }
    & $rootGradlew @primaryTasks @gradleNet --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Fabric monorepo build failed.' }
} finally { Pop-Location }

# 2. Historical & multi-loader targets from launcher-mods/bundled-targets.props
$version = (Get-Content (Join-Path $repo 'launcher-mods/gradle.properties') | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
[xml]$targetConfig = Get-Content (Join-Path $repo 'launcher-mods/bundled-targets.props') -Raw
$artifacts = @($targetConfig.Project.ItemGroup.BundledModAsset | ForEach-Object { $_.Include -split ';' })
$targets = @($artifacts | ForEach-Object {
    if ($_ -notmatch '^(\d+(?:\.\d+)+)/(fabric|quilt|forge|neoforge)/(rodel-ai|world-reroll|bettertools|fabric-api)\.jar$') {
        throw "Invalid matrix target entry: $_"
    }
    [pscustomobject]@{ MinecraftVersion = $Matches[1]; Loader = $Matches[2]; Module = $Matches[3] }
} | Group-Object { $_.MinecraftVersion + '/' + $_.Loader })

function Build-LauncherFabricModule([string]$Module, [string]$GameTarget, [string]$CommonLoader = 'fabric') {
    $projectDir = Join-Path $repo "launcher-mods/$Module"
    Push-Location $projectDir
    try {
        & $rootGradlew assemble "-Pminecraft_target=$GameTarget" "-Pbundled_loader=$CommonLoader" "-Prodel_ui_compat=false" @gradleNet --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Launcher mod build failed: $Module ($GameTarget/$CommonLoader)" }
    } finally { Pop-Location }
}

function Get-LauncherFabricArchive([string]$Module, [string]$GameTarget) {
    $buildDir = if ($GameTarget -eq '26.3') { 'build' } else { "build/targets/$GameTarget" }
    $archiveName = if ($Module -eq 'world-reroll') { "worldreroll-$version.jar" } else { "$Module-$version.jar" }
    return Join-Path $repo "launcher-mods/$Module/$buildDir/libs/$archiveName"
}

foreach ($runtime in $targets) {
    $gameTarget = $runtime.Group[0].MinecraftVersion
    $loader = $runtime.Group[0].Loader
    if ($gameTarget -eq '26.4' -and $loader -eq 'fabric') {
        continue
    }
    $modules = @($runtime.Group.Module | Where-Object { $_ -ne 'fabric-api' })
    $targetDir = Join-Path $stagingRoot "$gameTarget/$loader"
    [IO.Directory]::CreateDirectory($targetDir) | Out-Null

    if ($loader -in @('fabric', 'quilt')) {
        foreach ($module in $modules) {
            Build-LauncherFabricModule $module $gameTarget 'fabric'
            Copy-Item -LiteralPath (Get-LauncherFabricArchive $module $gameTarget) -Destination (Join-Path $targetDir "$module.jar") -Force
        }
    } elseif ($gameTarget -eq '26.3' -and $loader -in @('forge', 'neoforge')) {
        $commonLoader = if ($loader -eq 'forge') { 'forge' } else { 'fabric' }
        foreach ($module in $modules) { Build-LauncherFabricModule $module $gameTarget $commonLoader }
        & $rootGradlew -p (Join-Path $repo "launcher-mods/loader-build/$loader") assemble "-Pminecraft_target=$gameTarget" "-Pbundled_modules=$($modules -join ',')" @gradleNet --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Native loader build failed: $gameTarget/$loader" }
        foreach ($module in $modules) {
            Copy-Item -LiteralPath (Join-Path $repo "launcher-mods/loader-build/$loader/build/libs/$module-$version.jar") -Destination (Join-Path $targetDir "$module.jar") -Force
        }
    } elseif ($gameTarget -eq '1.20.1' -and $loader -eq 'forge') {
        $wrapperDir = Join-Path $repo '.gradle/bundled-gradle8'
        [IO.Directory]::CreateDirectory($wrapperDir) | Out-Null
        Copy-Item -LiteralPath (Join-Path $repo 'gradle/wrapper/gradle-wrapper.jar') -Destination (Join-Path $wrapperDir 'gradle-wrapper.jar') -Force
        Copy-Item -LiteralPath (Join-Path $repo 'launcher-mods/rodel-ai/forge/gradle-wrapper.properties') -Destination (Join-Path $wrapperDir 'gradle-wrapper.properties') -Force
        $env:JAVA_HOME = $jdk21
        try {
            & (Join-Path $jdk21 'bin/java.exe') -classpath (Join-Path $wrapperDir 'gradle-wrapper.jar') org.gradle.wrapper.GradleWrapperMain -p (Join-Path $repo 'launcher-mods/rodel-ai/forge') assemble @gradleNet --no-daemon --console=plain
            if ($LASTEXITCODE -ne 0) { throw 'Forge 1.20.1 rodel-ai build failed.' }
        } finally { $env:JAVA_HOME = $jdk25 }
        Copy-Item -LiteralPath (Join-Path $repo "launcher-mods/rodel-ai/forge/build/libs/rodel-ai-$version.jar") -Destination (Join-Path $targetDir 'rodel-ai.jar') -Force
    } else {
        throw "Unsupported matrix target: $gameTarget/$loader"
    }
}

# 3. Generate release assets + catalog.json
Push-Location $repo
try {
    & $rootGradlew generateCatalog "-PreleaseTag=$ReleaseTag" "-PreleaseRepository=$ReleaseRepository" @gradleNet --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'generateCatalog failed.' }
} finally { Pop-Location }

Write-Output "Release distribution ready in: $(Join-Path $repo 'build/release-dist')"
