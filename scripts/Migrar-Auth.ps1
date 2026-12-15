param([string]$Bibliotecas = 'E:\git\libs')
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$defaults = @{ AUTH_DB_IP='localhost'; AUTH_DB_DATABASE='avalia'; AUTH_DB_USER='postgres'; AUTH_DB_PASSWORD='postgres' }
$previousEnvironment = @{}
try {
    foreach ($name in $defaults.Keys) {
        $previousEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        if (-not $previousEnvironment[$name]) { [Environment]::SetEnvironmentVariable($name, $defaults[$name], 'Process') }
    }
    & (Join-Path $PSScriptRoot 'mvn.ps1') -B -f (Join-Path $Bibliotecas 'web/pom.xml') `
        flyway:migrate flyway:validate flyway:info '-DmigrateTo=latest' `
        "-Dmaven.repo.local=$projectRoot/.m2/repository"
    $migrationExitCode = $LASTEXITCODE
} finally {
    foreach ($name in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previousEnvironment[$name], 'Process')
    }
}
exit $migrationExitCode
