$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$pom = [xml](Get-Content (Join-Path $projectRoot 'pom.xml') -Raw)
$driverVersion = $pom.project.properties.'postgresql.version'
$driver = Join-Path $projectRoot ".m2/repository/org/postgresql/postgresql/$driverVersion/postgresql-$driverVersion.jar"
if (-not (Test-Path $driver)) { throw 'Execute primeiro .\scripts\mvn.ps1 package para obter o driver PostgreSQL.' }
& (Join-Path $projectRoot '.tools/jdk-25/bin/java.exe') -cp $driver `
    (Join-Path $PSScriptRoot 'java/ConfigurarClienteOidc.java') (Join-Path $projectRoot '.runtime')
exit $LASTEXITCODE
