param([switch]$SkipBuild,[switch]$BackendOnly)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
if (-not (Test-Path -LiteralPath '.env')) { throw 'Copy .env.example to .env and set secrets and database credentials first.' }
foreach ($line in Get-Content -LiteralPath '.env') {
    if ($line -match '^([A-Z_]+)=(.*)$') { [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim('"'), 'Process') }
}
$pythonPath = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'
if (-not (Test-Path -LiteralPath $pythonPath)) { throw 'Create .venv and install ml-service/requirements.txt first.' }
if (-not $SkipBuild) {
    $mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    $mavenPath = if ($mavenCommand) { $mavenCommand.Source } elseif (Test-Path 'D:\programs\apache-maven-3.9.9\bin\mvn.cmd') { 'D:\programs\apache-maven-3.9.9\bin\mvn.cmd' } else { throw 'Add Maven bin to PATH.' }
    & $mavenPath -q -f backend/pom.xml package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
}
New-Item -ItemType Directory -Force '.tools' | Out-Null
$mlPort=([uri]$env:ML_SERVICE_URL).Port
$portsToCheck=if($BackendOnly){@([int]$env:SERVER_PORT)}else{@([int]$env:SERVER_PORT,$mlPort)}
foreach($servicePort in $portsToCheck) {
    $listener=[System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,$servicePort)
    try { $listener.Start() } catch { throw "Port $servicePort is already in use. Set a free port in .env." } finally { $listener.Stop() }
}
$mlId=0
if(-not $BackendOnly){
    $mlProcess = Start-Process -FilePath $pythonPath -ArgumentList '-m','uvicorn','app:app','--host','127.0.0.1','--port',"$mlPort",'--no-access-log' -WorkingDirectory (Join-Path $PSScriptRoot 'ml-service') -WindowStyle Hidden -RedirectStandardOutput '.tools/ml.log' -RedirectStandardError '.tools/ml-error.log' -PassThru
    $mlId=$mlProcess.Id
}elseif(Test-Path -LiteralPath '.tools/processes.json'){$mlId=(Get-Content -LiteralPath '.tools/processes.json' -Raw | ConvertFrom-Json).ml}
$javaProcess = Start-Process -FilePath (Get-Command java).Source -ArgumentList '-jar','backend/target/spp-1.0.0.jar' -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -RedirectStandardOutput '.tools/backend.log' -RedirectStandardError '.tools/backend-error.log' -PassThru
@{ml=$mlId;backend=$javaProcess.Id} | ConvertTo-Json | Set-Content -LiteralPath '.tools/processes.json'
Write-Host "Started backend ($($javaProcess.Id)); ML process $mlId. Open http://127.0.0.1:$env:SERVER_PORT"
Write-Host 'Logs: .tools/backend.log, .tools/backend-error.log, .tools/ml-error.log'
