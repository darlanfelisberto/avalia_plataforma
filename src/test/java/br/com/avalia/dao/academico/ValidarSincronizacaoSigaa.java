package br.com.avalia.dao.academico;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ValidarSincronizacaoSigaa {
    private static final String PERFIS = """
            select string_agg(id_pessoa || codigo, ',' order by id_pessoa, codigo)
            from avaliacao.entidade join avaliacao.tipo_entidade using (tipo_entidade_id) where ativo
            """;

    public static void main(String[] args) throws SQLException {
        if (!args[0].matches("avalia_teste_sig_[0-9a-f]{32}")) throw new IllegalArgumentException();
        String url = "jdbc:postgresql://localhost/" + args[0] + "?reWriteBatchedInserts=true";
        String usuario = System.getenv("PGUSER");
        String senha = System.getenv("PGPASSWORD");
        try (var origem = DriverManager.getConnection(url, usuario, senha);
             var destino = DriverManager.getConnection(url, usuario, senha);
             var controle = DriverManager.getConnection(url, usuario, senha);
             var st = controle.createStatement()) {
            var carga = new CargaSigaa(origem, destino);
            conferir(controle, "select count(*) from sig.pessoa where cpf_provisorio or nascimento_provisorio", "2");
            conferir(controle, "select count(*) from sig.v_pessoa where cpf_cnpj is null", "1");
            conferir(controle, "select count(*) from sig.pessoa join auth.pessoas using(pessoa_id) where id_pessoa=2 and auth_user_id is not null", "1");
            st.execute("create temporary table ids_antes as select id_pessoa, pessoa_id from sig.pessoa");
            carga.executar(2025, 1, true, true);
            String inicio = "1ALUNO,1DOCENTE,2SERVIDOR,6EGRESSO,7ALUNO,8ALUNO";
            conferir(controle, PERFIS, inicio);
            conferir(controle, "select cpf_cnpj from sig.v_pessoa where id_pessoa=1", "00000000001");
            conferir(controle, "select nome from sig.v_pessoa where id_pessoa=1", "Nome principal");
            conferir(controle, "select nome from sig.v_pessoa where id_pessoa=4", "Cadastro prévio");
            conferir(controle, "select count(*) from sig.pessoa where cpf_provisorio or nascimento_provisorio", "0");
            conferir(controle, "select count(*) from sig.pessoa join ids_antes using(id_pessoa,pessoa_id)", "3");
            conferir(controle, "select cpf_cnpj from sig.v_pessoa where id_pessoa=3", "00000000003");
            conferir(controle, "select data_nascimento from sig.v_pessoa where id_pessoa=2", "1998-08-07");
            conferir(controle, "select count(*) from auth.auth_user", "1");
            conferir(controle, "select count(*) from sig.turma", "1");
            conferir(controle, "select count(*) from sig.matricula", "1");
            conferir(controle, "select count(*) from sig.unidade_closure", "3");
            conferir(controle, "select count(*) from sig.aluno", "1011");
            st.execute("create temporary table anteriores as select entidade_id from avaliacao.entidade");
            st.execute("update comum.pessoa set cpf_cnpj=77777777777 where id_pessoa=1");
            carga.executar(2025, null, true, true);
            conferir(controle, "select cpf_cnpj from sig.v_pessoa where id_pessoa=1", "00000000001");
            conferir(controle, "select count(*) from auth.pessoas", "1010");
            conferir(controle, "select count(*) from sig.turma", "2");
            conferir(controle, "select count(*) from avaliacao.entidade join anteriores using (entidade_id)", "6");
            conferir(controle, PERFIS, inicio);

            st.execute("delete from rh.servidor where id_servidor=2");
            st.execute("update public.discente set status=5 where id_discente=1");
            carga.executar(2025, 1, false, true);
            conferir(controle, PERFIS, inicio);
            carga.executar(2025, null, true, false);
            String alterados = "1DOCENTE,1EGRESSO,6EGRESSO,7ALUNO,8ALUNO";
            conferir(controle, PERFIS, alterados);
            conferir(controle, "select count(*) from avaliacao.entidade where not ativo", "2");

            st.execute("update rh.servidor set id_ativo=2");
            // O aluno 1 já saiu do recorte de 2020. A matrícula inválida deve alcançar a escrita.
            st.execute("update ensino.matricula_componente set id_discente=8, id_matricula_componente=null");
            try {
                carga.executar(2025, null, true, true);
                throw new AssertionError("A carga inválida deveria falhar.");
            } catch (SQLException e) {
                if (!"23502".equals(e.getSQLState())) throw e;
            }
            conferir(controle, PERFIS, alterados);
            conferir(controle, "select id_ativo from sig.servidor where id=1", "1");
            st.execute("delete from rh.servidor");
            try {
                carga.executar(2025, null, true, false);
                throw new AssertionError("Uma origem vazia deveria cancelar a carga.");
            } catch (SQLException e) {
                if (!"02000".equals(e.getSQLState())) throw e;
            }
            conferir(controle, PERFIS, alterados);
            controle.setAutoCommit(false);
            st.execute("select pg_advisory_xact_lock(81725, 1)");
            try {
                carga.executar(2025, null, false, true);
                throw new AssertionError("Duas cargas simultâneas foram permitidas.");
            } catch (SQLException e) {
                if (!"55P03".equals(e.getSQLState())) throw e;
            } finally {
                controle.rollback();
            }
            System.out.println("OK: lotes, perfis, turmas, repetição, desativação, rollback, origem vazia e concorrência.");
        }
    }

    private static void conferir(Connection banco, String sql, String esperado) throws SQLException {
        try (var st = banco.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            if (!esperado.equals(rs.getString(1))) throw new AssertionError(sql + " -> " + rs.getString(1));
        }
    }
}
