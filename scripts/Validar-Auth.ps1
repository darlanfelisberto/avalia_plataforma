param([string]$BaseUrl = 'http://localhost:8080/avalia')
$ErrorActionPreference = 'Stop'
$BaseUrl = $BaseUrl.TrimEnd('/')
$issuer = "$BaseUrl/auth/realms/avalia"
$options = @{ TimeoutSec = 15; SkipHttpErrorCheck = $true }

$response = Invoke-WebRequest "$issuer/.well-known/openid-configuration" @options
if ($response.StatusCode -ne 200) { throw "Discovery: HTTP $($response.StatusCode)" }
$discovery = $response.Content | ConvertFrom-Json
if ($discovery.issuer -ne $issuer) { throw "Issuer divergente: $($discovery.issuer)" }
foreach ($endpoint in @('authorization_endpoint', 'token_endpoint', 'userinfo_endpoint', 'jwks_uri', 'end_session_endpoint')) {
    if (-not $discovery.$endpoint.StartsWith("$issuer/")) { throw "Endpoint inválido: $endpoint" }
}

$response = Invoke-WebRequest $discovery.jwks_uri @options
if ($response.StatusCode -ne 200) { throw "JWKS: HTTP $($response.StatusCode)" }
$keys = ($response.Content | ConvertFrom-Json).keys
if ($keys.Count -ne 1 -or $keys[0].kty -ne 'RSA' -or -not $keys[0].n -or -not $keys[0].e) {
    throw 'Chave RSA pública ausente.'
}
foreach ($privatePart in @('d', 'p', 'q', 'dp', 'dq', 'qi', 'oth')) {
    if ($keys[0].PSObject.Properties.Name -contains $privatePart) { throw 'JWKS contém material privado.' }
}

foreach ($path in @('/auth/realms/avalia/account/login', '/auth-ui/css/auth.css', '/auth-ui/js/login.js')) {
    $response = Invoke-WebRequest "$BaseUrl$path" @options
    if ($response.StatusCode -ne 200) { throw "$path : HTTP $($response.StatusCode)" }
}
foreach ($path in @('/', '/instrumento_avaliativo.xhtml', '/instrumento_avaliativo_cadastro.xhtml', '/instrumento_avaliativo_visualizar.xhtml')) {
    $response = Invoke-WebRequest "$BaseUrl$path" -MaximumRedirection 0 -ErrorAction SilentlyContinue @options
    if ($response.StatusCode -notin @(302,303) -or $response.Headers.Location -notlike "$issuer/auth?*") {
        throw "Página desprotegida ou login inválido em $path : HTTP $($response.StatusCode)"
    }
    if ($response.Headers.Location -notmatch 'code_challenge_method=S256') { throw 'PKCE S256 ausente.' }
}
$response = Invoke-WebRequest "$issuer/account/login" -Method Post -ContentType 'application/json' `
    -Body '{"username":"validacaoauthinexistente","password":"invalida","tipo":0}' @options
if ($response.StatusCode -ne 401) { throw "Login inválido: esperado 401, recebido $($response.StatusCode)" }

$response = Invoke-WebRequest $discovery.userinfo_endpoint @options
if ($response.StatusCode -ne 401) { throw "Userinfo anônimo: esperado 401, recebido $($response.StatusCode)" }
$response = Invoke-WebRequest "$issuer/account/me" @options
if ($response.StatusCode -ne 401) { throw "Conta anônima: esperado 401, recebido $($response.StatusCode)" }

Write-Output 'OK: descoberta OIDC, JWKS público, telas, recursos, persistência consultada no login e rejeição de acesso anônimo.'
