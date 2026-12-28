param(
    [string]$GameDir = 'C:\Program Files (x86)\Fractal Softworks\Starsector',
    [string]$LunaLibDir
)

$ErrorActionPreference = 'Stop'
$core = Join-Path $GameDir 'starsector-core'
$javaBin = Join-Path $GameDir 'jre\bin'
if (-not $LunaLibDir) {
    $lunaLibCandidates = @(Get-ChildItem -LiteralPath (Join-Path $GameDir 'mods') -Directory |
        Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'jars\LunaLib.jar') })
    if ($lunaLibCandidates.Count -ne 1) {
        throw 'Pass -LunaLibDir with the path to the LunaLib mod folder.'
    }
    $LunaLibDir = $lunaLibCandidates[0].FullName
}

$lunaJar = Join-Path $LunaLibDir 'jars\LunaLib.jar'
$javac = Join-Path $javaBin 'javac.exe'
$jar = Join-Path $javaBin 'jar.exe'
foreach ($path in @($javac, $jar, (Join-Path $core 'starfarer.api.jar'), $lunaJar)) {
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
        throw "Required build file is missing at $path"
    }
}

$modDir = Join-Path $PSScriptRoot 'mod\ConfigurableControls'
$jarDir = Join-Path $modDir 'jars'
$distDir = Join-Path $PSScriptRoot 'dist'
$classes = Join-Path ([System.IO.Path]::GetTempPath()) ('ConfigurableControls-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $classes, $jarDir, $distDir -Force | Out-Null
try {
    $sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Filter '*.java' -File -Recurse |
        Select-Object -ExpandProperty FullName)
    $classPath = (Join-Path $core '*') + [IO.Path]::PathSeparator + $lunaJar
    & $javac --release 17 -encoding UTF-8 -Xlint:all,-classfile -classpath $classPath -d $classes @sources
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

    $modJar = Join-Path $jarDir 'ConfigurableControls.jar'
    & $jar --create --file $modJar -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }

    $archive = Join-Path $distDir 'ConfigurableControls-0.1.0.zip'
    Compress-Archive -LiteralPath $modDir -DestinationPath $archive -Force
    Write-Output $archive
} finally {
    # Only remove the temporary directory created by this run.
    [IO.Directory]::Delete($classes, $true)
}
