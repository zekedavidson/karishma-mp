param([Parameter(Mandatory=$true)][string]$MySqlBin, [int]$Port=3307)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$dataPath=Join-Path $projectRoot '.mysql\data'
$serverPath=Join-Path $MySqlBin 'mysqld.exe'
$basePath=Split-Path -Parent $MySqlBin
New-Item -ItemType Directory -Force (Join-Path $projectRoot '.mysql') | Out-Null
if (-not (Test-Path -LiteralPath $dataPath)) {
    & $serverPath --no-defaults --initialize-insecure "--basedir=$basePath" "--datadir=$dataPath"
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed' }
}
$arguments=@('--no-defaults',"--basedir=`"$basePath`"","--datadir=`"$dataPath`"","--port=$Port",'--bind-address=127.0.0.1','--mysqlx=OFF',"--log-error=`"$(Join-Path $projectRoot '.mysql\server.log')`"")
Start-Process -FilePath $serverPath -ArgumentList $arguments -WindowStyle Hidden
Write-Host "Project-local MySQL starting on 127.0.0.1:$Port. This development instance initially has a passwordless root account; keep it bound to loopback."
