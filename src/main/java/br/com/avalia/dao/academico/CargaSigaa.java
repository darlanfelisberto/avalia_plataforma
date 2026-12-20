package br.com.avalia.dao.academico;

import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.stream.Collectors;

/** Uma leitura consistente do SIG e uma única transação de escrita no Avalia. */
record CargaSigaa(Connection origem, Connection destino) {
    private static final int LOTE = 1000;
    // Preserva o recorte histórico sem excluir quem continua estudando.
    private static final String DISCENTES = """
            select * from public.discente where ano_ingresso >= 2020 or status in (1, 8, 14)
            """;
    private static final String FILTRO_TURMAS = """
            where t.ano >= ? and (cast(? as integer) is null or t.periodo = ?)
              and t.id_disciplina > 0 and exists (
                  select 1 from ensino.componente_curricular c
                  join ensino.componente_curricular_detalhes d on d.id_componente_detalhes = c.id_detalhe
                  where c.id_disciplina = t.id_disciplina)
            """;

    int executar(int ano, Integer periodo, boolean estrutura, boolean turmas) throws SQLException {
        if (!estrutura && !turmas) throw new IllegalArgumentException("Selecione ao menos uma etapa.");
        origem.setReadOnly(true);
        origem.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        origem.setAutoCommit(false);
        destino.setAutoCommit(false);
        try (var st = destino.createStatement()) {
            try (var lock = st.executeQuery("select pg_try_advisory_xact_lock(81725, 1)")) {
                lock.next();
                if (!lock.getBoolean(1)) throw new SQLException("Sincronização já em andamento.", "55P03");
            }
            int registros = 0;
            if (estrutura) registros += importarEstrutura();
            if (turmas) registros += importarTurmas(ano, periodo);
            origem.rollback(); // encerra o snapshot somente leitura
            destino.commit();
            return registros;
        } catch (SQLException | RuntimeException e) {
            destino.rollback();
            origem.rollback();
            throw e;
        }
    }

    private int importarEstrutura() throws SQLException {
        // A identidade fica em auth.pessoas. Resolva todo o lote antes de gravar os vínculos.
        try (var st = destino.createStatement()) {
            st.execute("create temporary table carga_pessoa (like sig.v_pessoa, primary key (id_pessoa)) on commit drop");
        }
        int total = copiar("pessoa", """
                select id_pessoa, nome, nome_oficial as nome_social,
                       case when cpf_cnpj > 0 then lpad(cpf_cnpj::text, greatest(11, length(cpf_cnpj::text)), '0') end as cpf_cnpj,
                       email, telefone, celular, data_nascimento, sexo, data_cadastro, localtimestamp as atualizado_em
                from comum.pessoa where id_pessoa in (
                    select id_pessoa from rh.servidor union select id_pessoa from (%s) d)
                """.formatted(DISCENTES));
        try (var st = destino.createStatement()) {
            st.execute("select sig.aplicar_carga_pessoa()");
        }
        total += copiar("unidade", """
                select id_unidade as id, codigo_unidade::text as codigo, nome, sigla,
                       coalesce(nullif(trim(both '.' from hierarquia::text), ''), id_unidade::text) as path,
                       case when unidade_responsavel > 0 and unidade_responsavel <> id_unidade
                            then unidade_responsavel end as id_pai, localtimestamp as atualizado_em
                from comum.unidade
                """);
        try (var st = destino.createStatement()) {
            st.executeUpdate("delete from sig.unidade_closure");
            st.executeUpdate("""
                    insert into sig.unidade_closure (id_ancestral, id_descendente, profundidade)
                    select a.id, u.id, min(cardinality(string_to_array(u.path, '.')) - item.pos)
                    from sig.unidade u
                    cross join lateral unnest(string_to_array(u.path, '.')) with ordinality item(id, pos)
                    join sig.unidade a on a.id = item.id::integer
                    group by a.id, u.id
                    """);
        }
        total += copiar("cargo", "select id, denominacao, sigla, inativo from rh.cargo");
        total += copiar("situacao_servidor", """
                select id_situacao, descricao, localtimestamp as atualizado_em from rh.situacao_servidor
                """);
        // IDs negativos são registros locais. Os ausentes na nova carga ficam históricos.
        try (var st = destino.createStatement()) {
            st.executeUpdate("update sig.servidor set presente_sig = false where id > 0");
            st.executeUpdate("update sig.aluno set presente_sig = false where id > 0");
        }
        total += copiar("servidor", """
                select s.id_servidor as id, s.id_pessoa, s.siape::text as siape, s.id_cargo,
                       s.id_unidade_lotacao, s.id_unidade_exercicio, s.id_situacao, sit.descricao as situacao,
                       s.admissao, s.data_desligamento, s.id_categoria, s.id_ativo,
                       case s.id_categoria when 1 then 'DOCENTE' when 2 then 'SERVIDOR' end as categoria,
                       true as presente_sig, localtimestamp as atualizado_em
                from rh.servidor s left join rh.situacao_servidor sit using (id_situacao)
                """);
        total += copiar("designacao", """
                select id_designacao as id, id_servidor, id_unidade, left(observacoes, 200) as funcao,
                       true as chefia, inicio as data_inicio, fim as data_fim, localtimestamp as atualizado_em
                from rh.designacao
                """);
        total += copiar("curso", """
                select id_curso as id, codigo::text as codigo, nome, nivel, id_unidade, ativo,
                       localtimestamp as atualizado_em from public.curso
                """);
        total += copiar("aluno", """
                select id_discente as id, id_pessoa, matricula::text as matricula, id_curso, nivel,
                       case when status between 1 and 16 then status end as id_situacao,
                       ano_ingresso, periodo_ingresso, true as presente_sig, localtimestamp as atualizado_em
                from (%s) d
                """.formatted(DISCENTES));
        try (var st = destino.createStatement()) {
            st.executeUpdate("""
                    update sig.aluno a set situacao =
                        (select descricao from sig.status_discente where id = a.id_situacao)
                    where presente_sig
                    """);
            st.execute("select avaliacao.sincronizar_perfis_academicos()");
        }
        total += copiar("componente_curricular", """
                select c.id_disciplina as id, c.codigo, d.nome, c.id_unidade, c.nivel, d.ch_total,
                       d.ch_teorico as ch_teorica, d.ch_pratico as ch_pratica, d.ementa, localtimestamp as atualizado_em
                from ensino.componente_curricular c join ensino.componente_curricular_detalhes d
                    on d.id_componente_detalhes = c.id_detalhe
                """);
        total += copiar("coordenacao_curso", """
                select id_coordenacao_curso as id, id_servidor, id_curso, data_inicio_mandato as data_inicio,
                       data_fim_mandato as data_fim, ativo, localtimestamp as atualizado_em
                from ensino.coordenacao_curso
                """);
        return total;
    }

    private int importarTurmas(int ano, Integer periodo) throws SQLException {
        int total = copiar("turma", """
                select t.id_turma as id, t.id_disciplina as id_componente_curricular, t.codigo::text as codigo_turma,
                       t.ano, t.periodo, t.capacidade_aluno as capacidade, st.descricao as situacao,
                       localtimestamp as atualizado_em
                from ensino.turma t left join ensino.situacao_turma st using (id_situacao_turma)
                """ + FILTRO_TURMAS, ano, periodo, periodo);
        total += copiar("docente_turma", """
                select d.id_docente_turma as id, d.id_docente as id_servidor, d.id_turma,
                       d.ch_dedicada_periodo as ch_dedicada, localtimestamp as atualizado_em
                from ensino.docente_turma d join ensino.turma t using (id_turma)
                """ + FILTRO_TURMAS + """
                and (d.id_docente is null or d.id_docente in (select id_servidor from rh.servidor))
                """, ano, periodo, periodo);
        total += copiar("matricula", """
                select m.id_matricula_componente as id, m.id_discente as id_aluno, m.id_turma,
                       m.media_final, m.numero_faltas, m.ano, m.periodo, m.data_cadastro as data_matricula,
                       localtimestamp as atualizado_em
                from ensino.matricula_componente m join ensino.turma t using (id_turma)
                """ + FILTRO_TURMAS + """
                and (m.id_discente is null or m.id_discente in (select id_discente from (%s) d))
                """.formatted(DISCENTES), ano, periodo, periodo);
        return total;
    }

    private int copiar(String tabela, String consulta, Integer... filtros) throws SQLException {
        try (var leitura = origem.prepareStatement(consulta)) {
            leitura.setFetchSize(LOTE);
            for (int i = 0; i < filtros.length; i++) leitura.setObject(i + 1, filtros[i]);
            try (var linhas = leitura.executeQuery();
                 var escrita = destino.prepareStatement(upsert(tabela, linhas.getMetaData()))) {
                int n = 0;
                int colunas = linhas.getMetaData().getColumnCount();
                while (linhas.next()) {
                    if (Thread.currentThread().isInterrupted()) throw new SQLException("Carga interrompida.", "57014");
                    for (int i = 1; i <= colunas; i++) escrita.setObject(i, linhas.getObject(i));
                    escrita.addBatch();
                    if (++n % LOTE == 0) escrita.executeBatch();
                }
                if (n % LOTE != 0) escrita.executeBatch();
                if (n == 0 && (tabela.equals("aluno") || tabela.equals("servidor") || tabela.equals("unidade"))) {
                    throw new SQLException("Origem vazia para " + tabela, "02000");
                }
                try (var log = destino.prepareStatement("""
                        insert into sig.etl_log (entidade, inicio, fim, registros_importados, status)
                        values (?, now(), clock_timestamp(), ?, 'SUCESSO')
                        """)) {
                    log.setString(1, tabela);
                    log.setInt(2, n);
                    log.executeUpdate();
                }
                return n;
            }
        } catch (SQLException e) {
            // Identifica a etapa sem expor o registro rejeitado pelo PostgreSQL.
            throw new SQLException("Carga de sig." + tabela, e.getSQLState(), e);
        }
    }

    // Consultas internas: a primeira coluna é a chave e os aliases são as colunas de destino.
    private static String upsert(String tabela, ResultSetMetaData meta) throws SQLException {
        var nomes = new ArrayList<String>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            String nome = meta.getColumnLabel(i);
            if (!nome.matches("[a-z_]+")) throw new SQLException("Coluna inválida em " + tabela);
            nomes.add(nome);
        }
        String valores = String.join(", ", Collections.nCopies(nomes.size(), "?"));
        String atualizar = nomes.stream().skip(1).map(c -> c + " = excluded." + c).collect(Collectors.joining(", "));
        String alvo = tabela.equals("pessoa") ? "pg_temp.carga_pessoa" : "sig." + tabela;
        return "insert into " + alvo + " (" + String.join(", ", nomes) + ") values (" + valores
                + ") on conflict (" + nomes.getFirst() + ") do update set " + atualizar;
    }
}
