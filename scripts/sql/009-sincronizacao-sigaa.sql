BEGIN;

CREATE TABLE IF NOT EXISTS academico.unidade (
    id integer PRIMARY KEY,
    codigo text,
    nome text NOT NULL,
    sigla text,
    path text NOT NULL,
    id_pai integer,
    atualizado_em timestamp NOT NULL
);

-- NULL identifica a carga legada, anterior à importação dos códigos do SIGRH.
ALTER TABLE academico.servidor
    ADD COLUMN IF NOT EXISTS id_categoria integer,
    ADD COLUMN IF NOT EXISTS id_ativo integer,
    ADD COLUMN IF NOT EXISTS presente_sig boolean;
ALTER TABLE academico.aluno ADD COLUMN IF NOT EXISTS presente_sig boolean;

ALTER TABLE avaliacao.entidade ADD COLUMN IF NOT EXISTS id_pessoa integer
    REFERENCES academico.pessoa(id_pessoa);
CREATE UNIQUE INDEX IF NOT EXISTS entidade_pessoa_tipo_uk
    ON avaliacao.entidade (id_pessoa, tipo_entidade_id);

CREATE OR REPLACE FUNCTION avaliacao.sincronizar_perfis_academicos()
RETURNS integer LANGUAGE plpgsql AS $$
DECLARE
    total integer;
BEGIN
    IF (SELECT count(DISTINCT codigo) FROM avaliacao.tipo_entidade
        WHERE codigo IN ('DOCENTE', 'SERVIDOR', 'ALUNO', 'EGRESSO')) <> 4 THEN
        RAISE EXCEPTION 'Tipos de entidade acadêmicos incompletos';
    END IF;

    WITH servidores AS (
        SELECT s.id_pessoa,
               CASE WHEN s.id_categoria = 1 THEN 'DOCENTE'
                    WHEN s.id_categoria = 2 THEN 'SERVIDOR'
                    -- Só a carga legada precisa inferir a categoria pelo cargo.
                    WHEN upper(c.denominacao) LIKE 'PROF%' OR upper(s.situacao) LIKE 'PROFESSOR%'
                         OR upper(s.categoria) = 'DOCENTE' THEN 'DOCENTE'
                    ELSE 'SERVIDOR' END AS codigo
        FROM academico.servidor s
        LEFT JOIN academico.cargo c ON c.id = s.id_cargo
        WHERE (s.admissao IS NULL OR s.admissao <= current_date)
          AND (s.data_desligamento IS NULL OR s.data_desligamento > current_date)
          AND ((s.presente_sig AND s.id_ativo IN (1, 7) AND s.id_categoria IN (1, 2))
               OR (s.presente_sig IS NULL AND upper(coalesce(s.situacao, ''))
                   NOT IN ('APOSENTADO', 'INSTITUIDOR DE PENSÃO')))
    ), discentes AS (
        SELECT id_pessoa, CASE WHEN bool_or(id_situacao IN (1, 8, 14))
                              THEN 'ALUNO' ELSE 'EGRESSO' END AS codigo
        FROM academico.aluno
        WHERE presente_sig IS NOT FALSE AND id_situacao IN (1, 8, 14, 3, 9)
        GROUP BY id_pessoa
    ), perfis AS (
        SELECT v.id_pessoa, t.tipo_entidade_id
        FROM (SELECT * FROM servidores UNION SELECT * FROM discentes) v
        JOIN avaliacao.tipo_entidade t USING (codigo)
    ), inativados AS (
        UPDATE avaliacao.entidade e SET ativo = false, sincronizado_em = now()
        WHERE e.ativo AND e.referencia_externa = 'sig:pessoa:' || e.id_pessoa
          AND NOT EXISTS (SELECT 1 FROM perfis v WHERE v.id_pessoa = e.id_pessoa
                          AND v.tipo_entidade_id = e.tipo_entidade_id)
    )
    INSERT INTO avaliacao.entidade AS e
        (entidade_id, id_pessoa, tipo_entidade_id, referencia_externa, rotulo, ativo, sincronizado_em)
    SELECT gen_random_uuid(), v.id_pessoa, v.tipo_entidade_id, 'sig:pessoa:' || v.id_pessoa,
           coalesce(nullif(trim(p.nome_social), ''), p.nome), true, now()
    FROM perfis v JOIN academico.pessoa p USING (id_pessoa)
    ON CONFLICT (id_pessoa, tipo_entidade_id) DO UPDATE
        SET ativo = true, rotulo = excluded.rotulo, sincronizado_em = excluded.sincronizado_em
        WHERE e.referencia_externa = excluded.referencia_externa;
    GET DIAGNOSTICS total = ROW_COUNT;
    RETURN total;
END;
$$;

SELECT avaliacao.sincronizar_perfis_academicos();
COMMIT;
