BEGIN;
SET LOCAL lock_timeout = '10s';
LOCK TABLE avaliacao.questao, avaliacao.conjunto_opcao IN SHARE ROW EXCLUSIVE MODE;

ALTER TABLE avaliacao.opcao_questao ALTER COLUMN conjunto_opcao_id DROP NOT NULL;

-- Só desfaz o vínculo criado pelo cadastro antigo. Se um conjunto tiver sido
-- reutilizado em uma escala, a restrição abaixo abortará a migração inteira.
UPDATE avaliacao.opcao_questao o
   SET conjunto_opcao_id = NULL
  FROM avaliacao.questao q, avaliacao.conjunto_opcao c
 WHERE o.questao_id = q.questao_id
   AND q.tipo IN ('UNICA_ESCOLHA', 'MULTIPLA_ESCOLHA')
   AND o.conjunto_opcao_id = c.conjunto_opcao_id
   AND c.nome = 'Questão ' || q.questao_id::text
   AND NOT EXISTS (SELECT 1 FROM avaliacao.questao outra
                    WHERE outra.conjunto_opcao_id = c.conjunto_opcao_id
                      AND outra.questao_id <> q.questao_id);

UPDATE avaliacao.questao
   SET conjunto_opcao_id = NULL
 WHERE tipo IN ('UNICA_ESCOLHA', 'MULTIPLA_ESCOLHA')
   AND conjunto_opcao_id IS NOT NULL;

ALTER TABLE avaliacao.opcao_questao ADD CONSTRAINT ck_opcao_questao_origem
    CHECK (num_nonnulls(questao_id, conjunto_opcao_id) = 1);

DELETE FROM avaliacao.conjunto_opcao c
 WHERE c.nome ~ '^Questão [0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
   AND NOT EXISTS (SELECT 1 FROM avaliacao.questao q WHERE q.conjunto_opcao_id = c.conjunto_opcao_id)
   AND NOT EXISTS (SELECT 1 FROM avaliacao.opcao_questao o WHERE o.conjunto_opcao_id = c.conjunto_opcao_id);
COMMIT;
