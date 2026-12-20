param([string]$PgBin = 'C:/Program Files/PostgreSQL/18/bin')
$ErrorActionPreference = 'Stop'
if (-not $env:PGUSER -or -not $env:PGPASSWORD) { throw 'Defina PGUSER e PGPASSWORD para o PostgreSQL local.' }
$teste = 'avalia_teste_sig_' + [guid]::NewGuid().ToString('N')
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    & ./scripts/mvn.ps1 -o -B test-compile
    if ($LASTEXITCODE) { throw 'A compilação falhou.' }
    & "$PgBin/createdb.exe" -h localhost $teste
    if ($LASTEXITCODE) { throw 'Não foi possível criar a base de teste.' }
    try {
        & "$PgBin/psql.exe" -X -q -h localhost -d $teste -v ON_ERROR_STOP=1 -f src/test/resources/auth-sig-teste.sql
        if ($LASTEXITCODE) { throw 'Falha ao preparar o cadastro de pessoas.' }
        & "$PgBin/pg_dump.exe" -h localhost -d avalia --schema-only --no-owner -n sig -T sig.v_pessoa -T sig.v_turma_resumo |
            & "$PgBin/psql.exe" -X -q -h localhost -d $teste -v ON_ERROR_STOP=1
        if ($LASTEXITCODE) { throw 'Falha ao copiar o esquema acadêmico.' }
        # Reconstitui o nome anterior apenas na base descartável para exercitar a migração 011.
        & "$PgBin/psql.exe" -X -q -h localhost -d $teste -v ON_ERROR_STOP=1 -c 'ALTER SCHEMA sig RENAME TO academico' -f src/test/resources/sigaa-teste.sql -f scripts/sql/008-vinculo-usuario-academico.sql -f scripts/sql/009-sincronizacao-sigaa.sql -f scripts/sql/011-renomear-schema-academico-sig.sql -f src/test/resources/vinculos-sig-teste.sql -f scripts/sql/012-pessoa-sig-auth.sql
        if ($LASTEXITCODE) { throw 'Falha ao preparar os dados fictícios.' }
        $cp = 'target/classes;target/test-classes;target/liberty/wlp/usr/shared/resources/postgresql/*'
        & ./.tools/jdk-25/bin/java.exe -cp $cp br.com.avalia.dao.academico.ValidarSincronizacaoSigaa $teste
        if ($LASTEXITCODE) { throw 'Falha no teste de integração.' }
    } finally {
        & "$PgBin/dropdb.exe" -h localhost $teste
        if ($LASTEXITCODE) { throw "Não foi possível excluir a base de teste $teste." }
    }
} finally { Pop-Location }
