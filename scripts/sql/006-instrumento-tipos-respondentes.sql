BEGIN;

CREATE UNIQUE INDEX IF NOT EXISTS uk_instrumento_tipo_entidade_respondente
    ON avaliacao.instrumento_tipo_entidade_respondente (instrumento_avaliativo_id, tipo_entidade_id);

-- Migra seleções do formulário anterior somente quando o tipo pode responder
-- e o instrumento ainda não tem uma seleção de respondentes.
INSERT INTO avaliacao.instrumento_tipo_entidade_respondente
    (instrumento_tipo_entidade_respondente_id, instrumento_avaliativo_id, tipo_entidade_id)
SELECT gen_random_uuid(), vinculo.instrumento_avaliativo_id, vinculo.tipo_entidade_alvo_id
FROM avaliacao.instrumento_tipo_entidade_avaliada vinculo
JOIN avaliacao.tipo_entidade tipo ON tipo.tipo_entidade_id = vinculo.tipo_entidade_alvo_id
WHERE tipo.pode_responder IS TRUE
  AND NOT EXISTS (
      SELECT 1 FROM avaliacao.instrumento_tipo_entidade_respondente respondente
      WHERE respondente.instrumento_avaliativo_id = vinculo.instrumento_avaliativo_id
  )
ON CONFLICT (instrumento_avaliativo_id, tipo_entidade_id) DO NOTHING;

COMMIT;
