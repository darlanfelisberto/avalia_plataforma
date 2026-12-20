-- Executado apenas na base descartável criada por Validar-SincronizacaoSigaa.ps1.
CREATE SCHEMA avaliacao;
-- Reconstrói o formato anterior à 012 somente na base descartável.
DROP FUNCTION IF EXISTS academico.aplicar_carga_pessoa();
ALTER TABLE academico.pessoa DROP COLUMN IF EXISTS pessoa_id,
    DROP COLUMN IF EXISTS cpf_provisorio, DROP COLUMN IF EXISTS nascimento_provisorio,
    ADD COLUMN IF NOT EXISTS nome varchar(200) NOT NULL,
    ADD COLUMN IF NOT EXISTS cpf_cnpj varchar(14),
    ADD COLUMN IF NOT EXISTS data_nascimento date, ADD COLUMN IF NOT EXISTS sexo char(1);
CREATE TABLE avaliacao.tipo_entidade (tipo_entidade_id uuid PRIMARY KEY DEFAULT gen_random_uuid(), codigo text UNIQUE);
INSERT INTO avaliacao.tipo_entidade (codigo) VALUES ('ALUNO'), ('EGRESSO'), ('DOCENTE'), ('SERVIDOR');
CREATE TABLE avaliacao.entidade (
    entidade_id uuid PRIMARY KEY, tipo_entidade_id uuid NOT NULL REFERENCES avaliacao.tipo_entidade,
    referencia_externa varchar(60) NOT NULL, rotulo varchar(300) NOT NULL, ativo boolean NOT NULL,
    sincronizado_em timestamptz NOT NULL
);
INSERT INTO academico.status_discente (id, descricao) VALUES (1,'ATIVO'),(3,'CONCLUÍDO'),(8,'FORMANDO'),
    (9,'FORMADO'),(14,'ATIVO EM DEPENDÊNCIA'),(5,'TRANCADO');
CREATE SCHEMA comum;
CREATE SCHEMA rh;
CREATE SCHEMA ensino;
CREATE TABLE comum.pessoa AS
    SELECT i id_pessoa, 'Pessoa ' || i nome, null::text nome_oficial, i::bigint cpf_cnpj, null::text email,
           null::text telefone, null::text celular, date '1998-08-07' data_nascimento, 'F'::char sexo, now() data_cadastro
    FROM generate_series(1, 1010) i;
CREATE TABLE comum.unidade AS SELECT 1 id_unidade, 1 codigo_unidade, 'Unidade' nome, 'U' sigla,
    '.1.' hierarquia, 1 unidade_responsavel UNION ALL SELECT 2, 2, 'Setor', 'S', '.1.2.', 1;
CREATE TABLE rh.cargo AS SELECT 1 id, 'PROFESSOR' denominacao, 'PROF' sigla, false inativo;
CREATE TABLE rh.situacao_servidor AS SELECT 1 id_situacao, 'ATIVO' descricao;
CREATE TABLE rh.servidor AS
    SELECT i id_servidor, i id_pessoa, i siape, 1 id_cargo, 1 id_unidade_lotacao, 1 id_unidade_exercicio,
           1 id_situacao, current_date admissao, case when i=5 then current_date end data_desligamento,
           case i when 2 then 2 when 4 then 99 else 1 end id_categoria,
           case i when 2 then 7 when 3 then 2 else 1 end id_ativo
    FROM generate_series(1,5) i;
CREATE TABLE rh.designacao AS SELECT 1 id_designacao, 1 id_servidor, 1 id_unidade, 'Direção' observacoes,
    current_date inicio, null::date fim;
CREATE TABLE public.curso AS SELECT 1 id_curso, 1 codigo, 'Curso' nome, 'G' nivel, 1 id_unidade, true ativo;
CREATE TABLE public.discente AS
    SELECT i id_discente, i id_pessoa, i::bigint matricula, 1 id_curso, 'G' nivel,
           case i when 1 then 14 when 6 then 9 when 7 then 8 when 8 then 1 else 5 end status,
           case when i=1 then 2018 else 2025 end ano_ingresso, 1 periodo_ingresso
    FROM generate_series(1,1010) i;
INSERT INTO public.discente VALUES (1011,1,1011,1,'G',3,2020,2);
CREATE TABLE ensino.componente_curricular AS SELECT 1 id_disciplina, 'ABC' codigo, 1 id_unidade, 'G' nivel, 1 id_detalhe;
CREATE TABLE ensino.componente_curricular_detalhes AS SELECT 1 id_componente_detalhes, 'Disciplina' nome,
    60 ch_total, 40 ch_teorico, 20 ch_pratico, 'Texto' ementa;
CREATE TABLE ensino.coordenacao_curso AS SELECT 1 id_coordenacao_curso, 1 id_servidor, 1 id_curso,
    current_date data_inicio_mandato, null::date data_fim_mandato, true ativo;
CREATE TABLE ensino.situacao_turma AS SELECT 1 id_situacao_turma, 'ATIVA' descricao;
CREATE TABLE ensino.turma AS SELECT i id_turma, 1 id_disciplina, i codigo, case when i=3 then 2024 else 2025 end ano,
    case when i=2 then 2 else 1 end periodo, 30 capacidade_aluno, 1 id_situacao_turma FROM generate_series(1,3) i;
CREATE TABLE ensino.docente_turma AS SELECT 1 id_docente_turma, 1 id_docente, 1 id_turma, 30 ch_dedicada_periodo;
CREATE TABLE ensino.matricula_componente AS SELECT 1 id_matricula_componente, 1 id_discente, 1 id_turma,
    7.5 media_final, 3 numero_faltas, 2025 ano, 1 periodo, now() data_cadastro;
