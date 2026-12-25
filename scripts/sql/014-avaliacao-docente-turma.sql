BEGIN;
SET LOCAL lock_timeout = '5s';

-- O SIG pode ter várias linhas de dedicação para o mesmo professor na mesma turma.
ALTER TABLE avaliacao.participacao
    ADD COLUMN IF NOT EXISTS id_turma integer,
    ADD COLUMN IF NOT EXISTS id_servidor integer,
    ADD FOREIGN KEY (id_turma) REFERENCES sig.turma(id),
    ADD FOREIGN KEY (id_servidor) REFERENCES sig.servidor(id),
    ADD CONSTRAINT ck_participacao_docente CHECK ((id_turma IS NULL) = (id_servidor IS NULL));

ALTER TABLE avaliacao.resposta_instrumento
    ADD COLUMN IF NOT EXISTS id_turma integer,
    ADD COLUMN IF NOT EXISTS id_servidor integer,
    ADD FOREIGN KEY (id_turma) REFERENCES sig.turma(id),
    ADD FOREIGN KEY (id_servidor) REFERENCES sig.servidor(id),
    ADD CONSTRAINT ck_resposta_instrumento_docente CHECK ((id_turma IS NULL) = (id_servidor IS NULL));

DROP INDEX avaliacao.uk_participacao_usuario_instrumento;
CREATE UNIQUE INDEX uk_participacao_usuario_instrumento
    ON avaliacao.participacao (auth_user_id, instrumento_avaliativo_id)
    WHERE id_turma IS NULL;
CREATE UNIQUE INDEX uk_participacao_docente_turma
    ON avaliacao.participacao (auth_user_id, instrumento_avaliativo_id, id_turma, id_servidor)
    WHERE id_turma IS NOT NULL;
COMMIT;
