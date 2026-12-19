-- Vínculo para contas cujo cadastro no provedor ainda está incompleto.
CREATE TABLE IF NOT EXISTS avaliacao.usuario_academico (
    auth_user_id uuid PRIMARY KEY REFERENCES auth.auth_user(auth_user_id) ON DELETE CASCADE,
    id_pessoa integer NOT NULL UNIQUE REFERENCES academico.pessoa(id_pessoa)
);
