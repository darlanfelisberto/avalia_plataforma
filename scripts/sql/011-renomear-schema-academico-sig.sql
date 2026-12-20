-- Executar após a 010. O PostgreSQL mantém as dependências das views e FKs por OID.
BEGIN;

SET LOCAL lock_timeout = '10s';
ALTER SCHEMA academico RENAME TO sig;

-- Referências textuais no corpo PL/pgSQL não acompanham o ALTER SCHEMA.
DO $migration$
DECLARE
    definicao text := pg_get_functiondef('avaliacao.sincronizar_perfis_academicos()'::regprocedure);
BEGIN
    EXECUTE replace(definicao, 'academico.', 'sig.');
END;
$migration$;

COMMIT;
