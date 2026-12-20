INSERT INTO sig.pessoa (id_pessoa,nome,cpf_cnpj,data_nascimento,sexo) VALUES
    (1,'Nome importado','00000000001','1990-01-01','F'),
    (2,'Sem nascimento','00000000002',null,'F'),
    (3,'Sem documento',null,'1990-01-01','F');
INSERT INTO avaliacao.usuario_academico SELECT auth_user_id, 2 FROM auth.auth_user;
CREATE VIEW sig.v_turma_resumo AS SELECT p.nome::text AS docentes FROM sig.pessoa p;
CREATE MATERIALIZED VIEW avaliacao.mv_pessoa_tipos_entidade AS
    SELECT p.id_pessoa, p.cpf_cnpj FROM sig.pessoa p;
CREATE UNIQUE INDEX idx_mv_pessoa_tipos_entidade ON avaliacao.mv_pessoa_tipos_entidade(id_pessoa);
