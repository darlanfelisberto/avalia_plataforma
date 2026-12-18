BEGIN;

-- Os registros anteriores ao controle de envio podem não ter autor conhecido.
ALTER TABLE avaliacao.participacao
    ADD COLUMN IF NOT EXISTS auth_user_id uuid REFERENCES auth.auth_user(auth_user_id);

CREATE UNIQUE INDEX IF NOT EXISTS uk_participacao_usuario_instrumento
    ON avaliacao.participacao (auth_user_id, instrumento_avaliativo_id);

COMMIT;
