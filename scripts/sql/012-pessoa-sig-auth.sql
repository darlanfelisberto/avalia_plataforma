-- Aplicar uma vez após 011. Os IDs do SIG continuam sendo a chave das tabelas acadêmicas.
BEGIN;
SET LOCAL lock_timeout = '10s';
SELECT pg_advisory_xact_lock(81725, 1);
LOCK TABLE sig.pessoa, auth.pessoas, avaliacao.usuario_academico IN SHARE ROW EXCLUSIVE MODE;

ALTER TABLE sig.pessoa
    ADD COLUMN pessoa_id uuid UNIQUE REFERENCES auth.pessoas(pessoa_id) ON DELETE RESTRICT,
    ADD COLUMN cpf_provisorio boolean NOT NULL DEFAULT false,
    ADD COLUMN nascimento_provisorio boolean NOT NULL DEFAULT false;

-- A carga inicial mantém os vínculos por CPF já utilizados pelo sistema.
-- Não escolher arbitrariamente entre duas pessoas ou dois usuários.
CREATE TEMP TABLE vinculos_iniciais ON COMMIT DROP AS
SELECT s.id_pessoa, coalesce(a.pessoa_id, gen_random_uuid()) AS pessoa_id,
       a.pessoa_id IS NULL AS nova, coalesce(v.auth_user_id, a.auth_user_id) AS auth_user_id
FROM sig.pessoa s
LEFT JOIN auth.pessoas a ON length(s.cpf_cnpj) = 11
     AND regexp_replace(a.cpf, '[^0-9]', '', 'g') = s.cpf_cnpj
LEFT JOIN avaliacao.usuario_academico v USING (id_pessoa);

ALTER TABLE vinculos_iniciais ADD PRIMARY KEY (id_pessoa), ADD UNIQUE (pessoa_id);

DO $$
BEGIN
    IF EXISTS (SELECT FROM vinculos_iniciais v JOIN auth.pessoas a USING (pessoa_id)
               WHERE v.auth_user_id IS NOT NULL AND a.auth_user_id IS DISTINCT FROM v.auth_user_id) THEN
        RAISE EXCEPTION 'Vínculo manual incompatível com o cadastro de autenticação';
    END IF;
END $$;

-- Identificadores fictícios sem formato de CPF. Não entram em buscas por documento.
INSERT INTO auth.pessoas (pessoa_id, nome, cpf, dt_nasc, sexo, auth_user_id)
SELECT v.pessoa_id, s.nome, coalesce(nullif(s.cpf_cnpj, ''), 'SIG-PENDENTE-' || s.id_pessoa),
       coalesce(s.data_nascimento, DATE '1900-01-01'), coalesce(s.sexo, 'N'), v.auth_user_id
FROM vinculos_iniciais v JOIN sig.pessoa s USING (id_pessoa)
WHERE v.nova;

UPDATE sig.pessoa s SET pessoa_id = v.pessoa_id,
    cpf_provisorio = v.nova AND nullif(s.cpf_cnpj, '') IS NULL,
    nascimento_provisorio = v.nova AND s.data_nascimento IS NULL
FROM vinculos_iniciais v WHERE v.id_pessoa = s.id_pessoa;
ALTER TABLE sig.pessoa ALTER COLUMN pessoa_id SET NOT NULL;

DO $$
BEGIN
    IF EXISTS (SELECT id_pessoa, auth_user_id FROM vinculos_iniciais
               EXCEPT
               SELECT s.id_pessoa, a.auth_user_id FROM sig.pessoa s JOIN auth.pessoas a USING (pessoa_id)) THEN
        RAISE EXCEPTION 'A migração não preservou todos os vínculos de usuário';
    END IF;
END $$;

-- Projeção para os relatórios e a carga. Nunca exportar dados provisórios como reais.
CREATE VIEW sig.v_pessoa AS
SELECT s.id_pessoa, a.nome, s.nome_social,
       CASE WHEN NOT s.cpf_provisorio THEN regexp_replace(a.cpf, '[^0-9]', '', 'g')::varchar(14) END AS cpf_cnpj,
       s.email, s.telefone, s.celular,
       CASE WHEN NOT s.nascimento_provisorio THEN a.dt_nasc END AS data_nascimento,
       a.sexo, s.data_cadastro, s.atualizado_em
FROM sig.pessoa s JOIN auth.pessoas a USING (pessoa_id);

-- Reutiliza as definições instaladas, mantendo as regras de classificação e os índices.
DO $$
DECLARE
    resumo text := pg_get_viewdef('sig.v_turma_resumo'::regclass, true);
    perfis text := pg_get_functiondef('avaliacao.sincronizar_perfis_academicos()'::regprocedure);
    tipos text := pg_get_viewdef('avaliacao.mv_pessoa_tipos_entidade'::regclass, true);
    indices text[] := ARRAY(SELECT indexdef FROM pg_indexes
        WHERE schemaname = 'avaliacao' AND tablename = 'mv_pessoa_tipos_entidade');
    ddl text;
BEGIN
    EXECUTE 'CREATE OR REPLACE VIEW sig.v_turma_resumo AS ' || replace(resumo, 'sig.pessoa ', 'sig.v_pessoa ');
    EXECUTE replace(perfis, 'sig.pessoa ', 'sig.v_pessoa ');
    DROP MATERIALIZED VIEW avaliacao.mv_pessoa_tipos_entidade;
    EXECUTE 'CREATE MATERIALIZED VIEW avaliacao.mv_pessoa_tipos_entidade AS '
        || replace(tipos, 'sig.pessoa ', 'sig.v_pessoa ');
    FOREACH ddl IN ARRAY indices LOOP EXECUTE ddl; END LOOP;
END $$;

ALTER TABLE sig.pessoa DROP COLUMN nome, DROP COLUMN cpf_cnpj,
    DROP COLUMN data_nascimento, DROP COLUMN sexo;
DROP TABLE avaliacao.usuario_academico;

-- A rotina recebe o lote na tabela temporária carga_pessoa da própria conexão JDBC.
CREATE FUNCTION sig.aplicar_carga_pessoa() RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    LOCK TABLE auth.pessoas IN SHARE ROW EXCLUSIVE MODE;

    -- Os vínculos existentes são estáveis. O CPF só identifica novos registros.
    CREATE TEMP TABLE vinculos_sig ON COMMIT DROP AS
    SELECT c.id_pessoa, coalesce(s.pessoa_id, a.pessoa_id, gen_random_uuid()) AS pessoa_id,
           s.pessoa_id IS NULL AND a.pessoa_id IS NULL AS nova,
           s.cpf_provisorio, s.nascimento_provisorio, a.tenantid
    FROM pg_temp.carga_pessoa c
    LEFT JOIN sig.pessoa s USING (id_pessoa)
    LEFT JOIN auth.pessoas a ON s.pessoa_id IS NULL AND c.cpf_cnpj ~ '^[0-9]{11}$'
        AND a.cpf NOT LIKE 'SIG-PENDENTE-%'
        AND regexp_replace(a.cpf, '[^0-9]', '', 'g') = c.cpf_cnpj;

    -- A origem não fornece tenant. Recusar correspondências ambíguas ou de outro tenant.
    IF EXISTS (SELECT FROM pg_temp.vinculos_sig WHERE tenantid IS NOT NULL)
        OR EXISTS (SELECT FROM pg_temp.carga_pessoa WHERE cpf_cnpj ~ '^[0-9]{11}$'
                   GROUP BY cpf_cnpj HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Pessoa sem correspondência unívoca no tenant padrão';
    END IF;
    ALTER TABLE pg_temp.vinculos_sig ADD PRIMARY KEY (id_pessoa), ADD UNIQUE (pessoa_id);

    INSERT INTO auth.pessoas (pessoa_id, nome, cpf, dt_nasc, sexo)
    SELECT v.pessoa_id, c.nome, coalesce(c.cpf_cnpj, 'SIG-PENDENTE-' || c.id_pessoa),
           coalesce(c.data_nascimento, DATE '1900-01-01'), coalesce(c.sexo, 'N')
    FROM pg_temp.carga_pessoa c JOIN pg_temp.vinculos_sig v USING (id_pessoa)
    WHERE v.nova;

    IF EXISTS (SELECT FROM pg_temp.vinculos_sig v JOIN pg_temp.carga_pessoa c USING (id_pessoa)
               JOIN auth.pessoas a ON a.pessoa_id <> v.pessoa_id AND a.cpf NOT LIKE 'SIG-PENDENTE-%'
                   AND regexp_replace(a.cpf, '[^0-9]', '', 'g') = c.cpf_cnpj
               WHERE v.cpf_provisorio AND c.cpf_cnpj IS NOT NULL) THEN
        RAISE EXCEPTION 'Documento informado já vinculado a outra pessoa';
    END IF;

    -- Dados definitivos do auth nunca são sobrescritos por uma carga.
    UPDATE auth.pessoas a SET
        cpf = CASE WHEN v.cpf_provisorio AND c.cpf_cnpj IS NOT NULL THEN c.cpf_cnpj ELSE a.cpf END,
        dt_nasc = CASE WHEN v.nascimento_provisorio AND c.data_nascimento IS NOT NULL
                       THEN c.data_nascimento ELSE a.dt_nasc END
    FROM pg_temp.vinculos_sig v JOIN pg_temp.carga_pessoa c USING (id_pessoa)
    WHERE a.pessoa_id = v.pessoa_id
      AND ((v.cpf_provisorio AND c.cpf_cnpj IS NOT NULL)
        OR (v.nascimento_provisorio AND c.data_nascimento IS NOT NULL));

    INSERT INTO sig.pessoa (id_pessoa, pessoa_id, nome_social, email, telefone, celular,
                            data_cadastro, atualizado_em, cpf_provisorio, nascimento_provisorio)
    SELECT c.id_pessoa, v.pessoa_id, c.nome_social, c.email, c.telefone, c.celular,
           c.data_cadastro, c.atualizado_em,
           (v.nova OR coalesce(v.cpf_provisorio, false)) AND c.cpf_cnpj IS NULL,
           (v.nova OR coalesce(v.nascimento_provisorio, false)) AND c.data_nascimento IS NULL
    FROM pg_temp.carga_pessoa c JOIN pg_temp.vinculos_sig v USING (id_pessoa)
    ON CONFLICT (id_pessoa) DO UPDATE SET
        nome_social = excluded.nome_social, email = excluded.email,
        telefone = excluded.telefone, celular = excluded.celular,
        atualizado_em = excluded.atualizado_em, cpf_provisorio = excluded.cpf_provisorio,
        nascimento_provisorio = excluded.nascimento_provisorio;
END $$;
COMMIT;
