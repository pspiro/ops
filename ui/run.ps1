# Compile and launch the read-only Ops Dashboard (Java/Swing).
# Reads the ops/ data dir (this script's parent) — never writes to it.

$ErrorActionPreference = 'Stop'
$here   = $PSScriptRoot
$src    = Join-Path $here 'src\opsui\OpsDashboard.java'
$out    = Join-Path $here 'out'
$opsDir = (Resolve-Path (Join-Path $here '..')).Path   # ops/

New-Item -ItemType Directory -Force -Path $out | Out-Null

Write-Host "Compiling..." -ForegroundColor Cyan
& javac -encoding UTF-8 -d $out $src
if ($LASTEXITCODE -ne 0) { Write-Host "Compile failed." -ForegroundColor Red; exit 1 }

Write-Host "Launching Ops Dashboard (ops dir: $opsDir)" -ForegroundColor Green
& java -cp $out opsui.OpsDashboard $opsDir
