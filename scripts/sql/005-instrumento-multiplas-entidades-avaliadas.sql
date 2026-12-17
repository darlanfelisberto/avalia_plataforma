BEGIN;

-- Preserva a seleção antiga de cada instrumento antes de retirar o campo único.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema='avaliacao' AND table_name='instrumento_avaliativo'
                 AND column_name='tipo_entidade_avaliada_id') THEN
        INSERT INTO avaliacao.instrumento_tipo_entidade_avaliada
            (instrumento_entidade_avaliada_id, instrumento_avaliativo_id, tipo_entidade_alvo_id)
        SELECT gen_random_uuid(), i.instrumento_avaliativo_id, i.tipo_entidade_avaliada_id
        FROM avaliacao.instrumento_avaliativo i
        WHERE i.tipo_entidade_avaliada_id IS NOT NULL
          AND NOT EXISTS (SELECT 1 FROM avaliacao.instrumento_tipo_entidade_avaliada v
                          WHERE v.instrumento_avaliativo_id=i.instrumento_avaliativo_id
                            AND v.tipo_entidade_alvo_id=i.tipo_entidade_avaliada_id);
        ALTER TABLE avaliacao.instrumento_avaliativo DROP COLUMN tipo_entidade_avaliada_id;
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_instrumento_tipo_entidade_avaliada
    ON avaliacao.instrumento_tipo_entidade_avaliada (instrumento_avaliativo_id, tipo_entidade_alvo_id);

COMMIT;
