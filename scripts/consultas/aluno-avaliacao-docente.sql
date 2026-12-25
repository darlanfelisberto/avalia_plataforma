-- Prioriza avaliações publicadas. Se só houver rascunhos, mostra um candidato
-- para teste com pode_responder_agora = false. Não publica nem altera dados.
-- Use FALSE em incluir_rascunhos para listar somente avaliações abertas.
WITH parametros AS (
    SELECT TRUE AS incluir_rascunhos
), instrumentos AS (
    SELECT i.*
    FROM avaliacao.instrumento_avaliativo i
    JOIN avaliacao.instrumento_tipo_entidade_avaliada ia USING (instrumento_avaliativo_id)
    JOIN avaliacao.tipo_entidade te USING (tipo_entidade_id)
    CROSS JOIN parametros p
    WHERE te.codigo = 'DOCENTE'
      AND (i.status = 'PUBLICADO' OR (p.incluir_rascunhos AND i.status = 'RASCUNHO'))
      AND now() >= i.inicio_aplicacao AND now() < i.fim_aplicacao
      AND i.consolidado_em IS NULL
      AND EXISTS (
          SELECT 1 FROM avaliacao.instrumento_sessao s
          JOIN avaliacao.sessao_questao sq USING (instrumento_sessao_id)
          WHERE s.instrumento_avaliativo_id = i.instrumento_avaliativo_id
      )
), candidatos AS (
    SELECT i.instrumento_avaliativo_id, i.titulo, i.status, i.ciclo_referencia,
           mv.auth_user_id, a.id AS id_aluno, a.matricula, t.id AS id_turma,
           t.ano, t.periodo, t.codigo_turma, c.nome AS disciplina,
           count(DISTINCT d.id_servidor) AS docentes_pendentes
    FROM instrumentos i
    CROSS JOIN sig.turma t
    JOIN sig.componente_curricular c ON c.id = t.id_componente_curricular
    JOIN sig.docente_turma d ON d.id_turma = t.id
    JOIN sig.servidor s ON s.id = d.id_servidor
    JOIN sig.v_pessoa prof ON prof.id_pessoa = s.id_pessoa
    JOIN sig.matricula m ON m.id_turma = t.id
    JOIN sig.aluno a ON a.id = m.id_aluno
    JOIN avaliacao.mv_pessoa_tipos_entidade mv ON mv.id_pessoa = a.id_pessoa
    JOIN auth.auth_user u ON u.auth_user_id = mv.auth_user_id
    WHERE mv.codigo = 'ALUNO' AND u.inativo IS FALSE
      AND (m.situacao IS NULL OR upper(m.situacao) NOT IN ('CANCELADA','TRANCADA','EXCLUÍDA'))
      AND NOT EXISTS (
          SELECT 1 FROM avaliacao.instrumento_tipo_entidade_avaliada alvo
          WHERE alvo.instrumento_avaliativo_id = i.instrumento_avaliativo_id
            AND NOT EXISTS (
                SELECT 1 FROM avaliacao.tipo_entidade_avaliadora regra
                WHERE regra.tipo_entidade_id = alvo.tipo_entidade_id
                  AND regra.tipo_entidade_avaliadora_id = mv.tipo_entidade_id
            )
      )
      AND NOT EXISTS (
          SELECT 1 FROM avaliacao.participacao p
          WHERE p.auth_user_id = mv.auth_user_id
            AND p.instrumento_avaliativo_id = i.instrumento_avaliativo_id
            AND (p.id_turma IS NULL OR (p.id_turma = t.id AND p.id_servidor = d.id_servidor))
      )
    GROUP BY i.instrumento_avaliativo_id, i.titulo, i.status, i.ciclo_referencia,
             mv.auth_user_id, a.id, a.matricula, t.id, t.codigo_turma, c.nome
)
SELECT status = 'PUBLICADO' AS pode_responder_agora, candidatos.*
FROM candidatos
ORDER BY (status = 'PUBLICADO') DESC, (docentes_pendentes > 1) DESC,
         id_aluno, id_turma, instrumento_avaliativo_id
LIMIT 1;
