BEGIN;

INSERT INTO avaliacao.status (codigo, descricao)
VALUES ('PUBLICADO', 'Publicado')
ON CONFLICT (codigo) DO UPDATE SET descricao = excluded.descricao;

-- Preserva o histórico sem reabrir instrumentos encerrados antes do prazo.
UPDATE avaliacao.instrumento_avaliativo
SET status = CASE
    WHEN status = 'EM_APLICACAO' OR fim_aplicacao <= current_timestamp
         OR consolidado_em IS NOT NULL THEN 'PUBLICADO'
    ELSE 'RASCUNHO'
END
WHERE status IN ('EM_APLICACAO', 'ENCERRADO');

DELETE FROM avaliacao.status WHERE codigo IN ('EM_APLICACAO', 'ENCERRADO');

COMMIT;
