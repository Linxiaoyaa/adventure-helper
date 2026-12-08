param(
    [Parameter(Mandatory = $true)] [string] $Minecraft,
    [Parameter(Mandatory = $true)] [string] $Version,
    [Parameter(Mandatory = $true)] [string] $Jdk
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$metadata = Get-Content -LiteralPath (Join-Path $root 'src/main/resources/META-INF/mods.toml') -Raw -Encoding UTF8
$modVersion = [regex]::Match($metadata, '(?m)^version="([0-9][0-9A-Za-z.+-]*)"').Groups[1].Value
if (-not $modVersion) { throw 'Missing or invalid version in mods.toml' }
$libraries = Join-Path (Resolve-Path -LiteralPath $Minecraft).Path 'libraries'
$mods = Join-Path $Minecraft "versions/$Version/mods"
$java = Join-Path (Resolve-Path -LiteralPath $Jdk).Path 'bin/java.exe'
$javac = Join-Path $Jdk 'bin/javac.exe'
$jar = Join-Path $Jdk 'bin/jar.exe'
$output = Join-Path $root 'build'
$run = Join-Path $output ([guid]::NewGuid().ToString('N'))
$classes = Join-Path $run 'classes'
$toolClasses = Join-Path $run 'tools'
$generated = Join-Path $run 'generated'
$null = New-Item -ItemType Directory -Path $classes,$toolClasses,$generated -Force

$relative = @(
    'net/minecraftforge/forge/1.20.1-47.3.22/forge-1.20.1-47.3.22-client.jar',
    'net/minecraft/client/1.20.1-20230612.114412/client-1.20.1-20230612.114412-srg.jar',
    'net/minecraftforge/forge/1.20.1-47.3.22/forge-1.20.1-47.3.22-universal.jar',
    'net/minecraftforge/javafmllanguage/1.20.1-47.3.22/javafmllanguage-1.20.1-47.3.22.jar',
    'net/minecraftforge/fmlcore/1.20.1-47.3.22/fmlcore-1.20.1-47.3.22.jar',
    'net/minecraftforge/fmlloader/1.20.1-47.3.22/fmlloader-1.20.1-47.3.22.jar',
    'net/minecraftforge/forgespi/7.0.1/forgespi-7.0.1.jar',
    'net/minecraftforge/eventbus/6.0.5/eventbus-6.0.5.jar',
    'net/minecraftforge/mergetool/1.1.5/mergetool-1.1.5-api.jar',
    'org/spongepowered/mixin/0.8.5/mixin-0.8.5.jar',
    'cpw/mods/modlauncher/10.0.9/modlauncher-10.0.9.jar',
    'org/ow2/asm/asm/9.7.1/asm-9.7.1.jar',
    'org/ow2/asm/asm-tree/9.7.1/asm-tree-9.7.1.jar',
    'org/ow2/asm/asm-analysis/9.7.1/asm-analysis-9.7.1.jar',
    'org/apache/logging/log4j/log4j-api/2.19.0/log4j-api-2.19.0.jar',
    'org/apache/logging/log4j/log4j-core/2.19.0/log4j-core-2.19.0.jar',
    'org/apache/maven/maven-artifact/3.8.5/maven-artifact-3.8.5.jar',
    'com/google/code/gson/gson/2.10/gson-2.10.jar',
    'com/google/guava/guava/31.1-jre/guava-31.1-jre.jar',
    'com/mojang/datafixerupper/6.0.8/datafixerupper-6.0.8.jar',
    'com/mojang/brigadier/1.1.8/brigadier-1.1.8.jar',
    'org/joml/joml/1.10.5/joml-1.10.5.jar',
    'it/unimi/dsi/fastutil/8.5.9/fastutil-8.5.9.jar',
    'io/netty/netty-buffer/4.1.82.Final/netty-buffer-4.1.82.Final.jar',
    'io/netty/netty-common/4.1.82.Final/netty-common-4.1.82.Final.jar',
    'io/netty/netty-codec/4.1.82.Final/netty-codec-4.1.82.Final.jar'
)
$paths = @($relative | ForEach-Object {
    $path = Join-Path $libraries $_
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing library: $path" }
    $path
})
$classpath = $paths -join ';'
$minecraftJar = $paths[1]
$patcher = Join-Path $root 'src/main/java/dev/luomuqu/bossdamage/transform/DamagePatcher.java'
& $javac '-J-Dfile.encoding=UTF-8' --release 17 -encoding UTF-8 -proc:none -cp $classpath -d $toolClasses $patcher (Join-Path $root 'tools/ScanTargets.java')
if ($LASTEXITCODE -ne 0) { throw 'Target scanner compilation failed' }
& $java '-Xmx1G' -cp "$toolClasses;$classpath" ScanTargets $minecraftJar $mods $generated
if ($LASTEXITCODE -ne 0) { throw 'Target scanner failed' }

$sources = @(Get-ChildItem -LiteralPath (Join-Path $root 'src/main/java') -Filter '*.java' -Recurse -File | ForEach-Object FullName)
$sources += Join-Path $generated 'EntityDamageMixin.java'
& $javac '-J-Dfile.encoding=UTF-8' --release 17 -encoding UTF-8 -proc:none -cp $classpath -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw 'Mod compilation failed' }
Copy-Item -Path (Join-Path $root 'src/main/resources/*') -Destination $classes -Recurse
Copy-Item -LiteralPath (Join-Path $root 'LICENSE') -Destination (Join-Path $classes 'META-INF/LICENSE')
Copy-Item -LiteralPath (Join-Path $generated 'damage-targets.tsv') -Destination (Join-Path $classes 'damage-targets.tsv')
$manifest = Join-Path $run 'MANIFEST.MF'
[IO.File]::WriteAllText($manifest, "Manifest-Version: 1.0`nMixinConfigs: luomuqu_boss_damage.mixins.json`nImplementation-Title: Adventure Helper`nImplementation-Version: $modVersion`n`n", [Text.UTF8Encoding]::new($false))
$artifact = Join-Path $output "adventure-helper-$modVersion.jar"
& $jar --create --file $artifact --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed' }
Copy-Item -LiteralPath (Join-Path $generated 'damage-targets.tsv') -Destination (Join-Path $output 'damage-targets.tsv')

$tests = @(Get-ChildItem -LiteralPath (Join-Path $root 'src/test/java') -Filter '*.java' -Recurse -File | ForEach-Object FullName)
Copy-Item -Path (Join-Path $root 'src/test/resources/*') -Destination $toolClasses -Recurse
& $javac '-J-Dfile.encoding=UTF-8' --release 17 -encoding UTF-8 -proc:none -cp "$classes;$classpath" -d $toolClasses @tests
if ($LASTEXITCODE -ne 0) { throw 'Focused test compilation failed' }
& $java -cp "$toolClasses;$classes;$classpath" dev.luomuqu.bossdamage.transform.MixinPluginCompatibilityTest $minecraftJar $mods
if ($LASTEXITCODE -ne 0) { throw 'Mixin/ModLauncher compatibility verification failed' }
& $java -cp "$toolClasses;$classes;$classpath" dev.luomuqu.bossdamage.DamageCompatibilityTest $minecraftJar $mods (Join-Path $output 'damage-targets.tsv')
if ($LASTEXITCODE -ne 0) { throw 'Focused verification failed' }
& $java -cp "$toolClasses;$classes;$classpath" dev.luomuqu.bossdamage.HudBehaviorTest $output
if ($LASTEXITCODE -ne 0) { throw 'HUD verification failed' }
& $java -cp "$toolClasses;$classes;$classpath" dev.luomuqu.bossdamage.CompassTeleportTest $mods $output
if ($LASTEXITCODE -ne 0) { throw 'Compass teleport verification failed' }
Get-Item -LiteralPath $artifact | Select-Object FullName,Length
