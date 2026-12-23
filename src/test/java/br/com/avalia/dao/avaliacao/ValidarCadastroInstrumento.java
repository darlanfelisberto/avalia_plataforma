package br.com.avalia.dao.avaliacao;

import br.com.avalia.modelo.avaliacao.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hibernate.Session;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;

/** Testa gravações reais em uma transação revertida ao final. */
public final class ValidarCadastroInstrumento {
    public static void main(String[] args) throws Exception {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.type.json_format_mapper", "jsonb")
                .applySetting("hibernate.connection.url", "jdbc:postgresql://localhost:5432/avalia?connectTimeout=10&socketTimeout=30")
                .applySetting("hibernate.connection.username", "postgres")
                .applySetting("hibernate.connection.password", "postgres")
                .applySetting("hibernate.hbm2ddl.auto", "validate").build();
        try {
            var sources = new MetadataSources(registry);
            var parser = DocumentBuilderFactory.newInstance(); parser.setNamespaceAware(true);
            parser.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            try (var xml = ValidarCadastroInstrumento.class.getClassLoader().getResourceAsStream("META-INF/persistence.xml")) {
                var nodes = parser.newDocumentBuilder().parse(xml).getElementsByTagNameNS("https://jakarta.ee/xml/ns/persistence", "class");
                for (int i=0;i<nodes.getLength();i++) sources.addAnnotatedClass(Class.forName(nodes.item(i).getTextContent().strip()));
            }
            try (var factory = sources.buildMetadata().buildSessionFactory(); var session = factory.openSession()) {
                long totalAntes = session.createQuery("select count(i) from InstrumentoAvaliativo i", Long.class).getSingleResult();
                var tx = session.beginTransaction();
                UUID id;
                try {
                    var pessoasSig = session.createQuery("select count(s) from PessoaSig s", Long.class)
                            .getSingleResult();
                    var vinculadas = session.createQuery(
                            "select count(distinct p.pessoaId) from PessoaSig s join s.pessoa p", Long.class)
                            .getSingleResult();
                    check(pessoasSig.equals(vinculadas), "Cada pessoa SIG deve ter um cadastro auth distinto");
                    session.createQuery("select s from PessoaSig s join fetch s.pessoa p left join fetch p.authUser",
                            br.com.avalia.modelo.academico.PessoaSig.class).setMaxResults(1).getResultList();
                    session.clear();
                    var dao = new DAOTeste(session);
                    var dados = novo();
                    invalido(() -> dao.gravar(dados, "RASCUNHO", null, Set.of()));
                    invalido(() -> dao.gravar(dados, "RASCUNHO", null, Set.of(new TipoEntidade())));
                    validarOpcoesDoConjunto(session);
                    var avaliaveis = dao.tiposAvaliados();
                    validarPermissoes(session, dao);
                    var avaliados = Set.of(avaliaveis.get(0), avaliaveis.get(1));
                    var instrumento = dao.gravar(dados, "RASCUNHO", null, avaliados);
                    id = instrumento.getId();
                    check(id!=null && dados.getId()==null, "ID deve ser atribuído só ao resultado persistido");
                    var usuario = session.createQuery("from AuthUser u where u.inativo = false",
                            br.com.feliva.auth.models.AuthUser.class).setMaxResults(1).getSingleResult();
                    var participacao = new Participacao(usuario, instrumento, null);
                    session.persist(participacao);
                    session.flush();
                    session.clear();
                    var registrada = session.createQuery("""
                            select p from Participacao p join fetch p.authUser
                            where p.participacaoId = :id and p.authUser.authUserId = :usuario
                            """, Participacao.class).setParameter("id", participacao.getId())
                            .setParameter("usuario", usuario.getMMId()).getSingleResult();
                    check(registrada.getAuthUser().getMMId().equals(usuario.getMMId()),
                            "Participação deve recuperar o usuário autenticado");
                    var salvo = dao.buscar(id);
                    check(Set.copyOf(dao.avaliadosDoInstrumento(id)).equals(avaliados), "Tipos avaliados do instrumento");
                    check(salvo!=null && salvo.getStatus().getCodigo().equals("RASCUNHO"), "Gravação de instrumento");
                    check(salvo.getCriadoEm()!=null && salvo.getAtualizadoEm()!=null, "Auditoria gerada");
                    session.detach(salvo); salvo.setTitulo("[TESTE ROLLBACK] Editado");
                    dao.gravar(salvo, "PUBLICADO", null, Set.of(avaliaveis.get(1)));
                    session.clear();
                    check("PUBLICADO".equals(dao.buscar(id).getStatus().getCodigo()), "Publicação do instrumento");
                    check(dao.avaliadosDoInstrumento(id).equals(List.of(avaliaveis.get(1))), "Remoção de tipo avaliado");
                    check(dao.buscar(id).getTitulo().endsWith("Editado"), "Atualização do instrumento");
                    var sessao = new InstrumentoSessao(); sessao.setTitulo("Sessão de teste"); sessao.setOrdem(1); sessao.setTipo("SESSAO");
                    invalido(() -> dao.gravarSessao(null, sessao));
                    var salva = dao.gravarSessao(id, sessao);
                    UUID sessaoId = salva.getId();
                    var segunda = new InstrumentoSessao();
                    segunda.setTitulo("Segunda sessão");
                    segunda.setOrdem(2);
                    segunda.setTipo("SESSAO");
                    var segundaId = dao.gravarSessao(id, segunda).getId();
                    session.flush();
                    session.clear();
                    var recarregado = dao.buscar(id);
                    var sessoes = recarregado.getListInstrumentoSessao();
                    check(sessoes.stream().map(InstrumentoSessao::getId).toList().equals(List.of(sessaoId, segundaId)),
                            "Sessões do instrumento na ordem do cadastro");
                    check(sessoes.stream().allMatch(s -> s.getInstrumentoAvaliativo() == recarregado),
                            "Vínculo bidirecional das sessões");
                    var questao = new SessaoQuestao(); var q = new Questao(); q.setEnunciado("Como você avalia?"); q.setTipo("DESCRITIVA");
                    questao.setQuestao(q); questao.setOrdem(1); questao.setObrigatoria(true); questao.setPeso(new BigDecimal("1.50"));
                    invalido(() -> dao.gravarQuestao(id, null, questao, null));
                    var outra = dao.gravar(novo(), "RASCUNHO", null, avaliados);
                    invalido(() -> dao.gravarQuestao(outra.getId(), sessaoId, questao, null));
                    var vinculada = dao.gravarQuestao(id, sessaoId, questao, null);
                    UUID vinculoId = vinculada.getId(); session.clear();
                    var sessaoLida = session.find(InstrumentoSessao.class, sessaoId);
                    var vinculos = sessaoLida.getListSessaoQuestao();
                    check(vinculos.size() == 1 && vinculos.getFirst().getId().equals(vinculoId)
                            && vinculos.getFirst().getInstrumentoSessao() == sessaoLida
                            && vinculos.getFirst().getQuestao().getEnunciado().equals(q.getEnunciado()),
                            "Sessão deve recuperar a questão pelo vínculo bidirecional");
                    check(session.find(InstrumentoSessao.class, segundaId).getListSessaoQuestao().isEmpty(),
                            "Outra sessão não deve listar a questão");
                    var lista = dao.questoes(id, sessaoId);
                    check(lista.getFirst().getQuestao().getAlinhamento()==2, "Alinhamento padrão deve ser horizontal");
                    check(dao.questoesDoInstrumento(id).size()==1
                            && dao.questoesDoInstrumento(id).getFirst().getInstrumentoSessao().getId().equals(sessaoId),
                            "Visão completa deve agrupar a questão na sessão correta");
                    check(dao.questoesDoInstrumento(outra.getId()).isEmpty(), "Visão completa deve isolar os instrumentos");
                    check(lista.size()==1 && lista.getFirst().getQuestao().getCriadoPor().equals("validacao_rollback"), "Questão e vínculo gravados atomicamente");
                    var editar = new SessaoQuestao(); editar.setSessaoQuestaoId(vinculoId); editar.setQuestao(new Questao());
                    editar.getQuestao().setTipo("DESCRITIVA"); editar.getQuestao().setEnunciado("Questão editada");
                    editar.setOrdem(2); editar.setObrigatoria(false);
                    editar.getQuestao().setAlinhamento(1);
                    dao.gravarQuestao(id, sessaoId, editar, null); session.clear();
                    check(dao.questoes(id, sessaoId).getFirst().getQuestao().getEnunciado().equals("Questão editada"), "Edição da questão");
                    check(dao.questoes(id, sessaoId).getFirst().getQuestao().getAlinhamento()==1, "Alinhamento vertical deve ser preservado");
                    editar.getQuestao().setTipo("UNICA_ESCOLHA");
                    int conjuntosAntes = dao.conjuntos().size();
                    var a = new OpcaoQuestao(); a.setTexto("Sim"); a.setOrdem(2); a.setCorreta(true); a.setValor(new BigDecimal("2.50"));
                    var b = new OpcaoQuestao(); b.setTexto("Não"); b.setOrdem(1); b.setCorreta(false); b.setValor(new BigDecimal("-1.00"));
                    invalido(() -> dao.gravarQuestao(id, sessaoId, editar, null, java.util.List.of(a)));
                    var comOpcoes = dao.gravarQuestao(id, sessaoId, editar, null, java.util.List.of(a,b));
                    UUID questaoId = comOpcoes.getQuestao().getId(); session.clear();
                    check(dao.opcoes(questaoId).size()==2, "Opções devem ser gravadas com a questão");
                    var questaoLida = session.find(Questao.class, questaoId);
                    check(dao.opcoes(questaoId).equals(questaoLida.getListOpcaoQuestao()),
                            "A lista da questão deve seguir a ordem das opções do cadastro");
                    check(questaoLida.getConjuntoOpcao() == null && dao.conjuntos().size() == conjuntosAntes
                            && questaoLida.getListOpcaoQuestao().stream().allMatch(o ->
                                o.getQuestao() == questaoLida && o.getConjuntoOpcao() == null),
                            "Escolha única deve gravar alternativas diretamente na questão, sem criar conjunto");
                    check(dao.opcoesDoInstrumento(id).size()==2 && dao.opcoesDoInstrumento(outra.getId()).isEmpty(),
                            "Visualização deve carregar apenas as opções do instrumento");
                    check(dao.opcoes(questaoId).getFirst().getTexto().equals("Não"), "Ordem informada deve ser preservada");
                    var opcaoCorreta = dao.opcoes(questaoId).get(1);
                    check(opcaoCorreta.getCorreta() && opcaoCorreta.getValor().compareTo(new BigDecimal("2.50"))==0
                            && opcaoCorreta.getQuestao().getId().equals(questaoId), "Correta, valor e relacionamento direto devem ser persistidos");
                    var existentes = dao.opcoes(questaoId);
                    existentes.getFirst().setTexto("Concordo");
                    var c = new OpcaoQuestao(); c.setTexto("Indiferente"); c.setOrdem(3);
                    editar.getQuestao().setTipo("MULTIPLA_ESCOLHA");
                    dao.gravarQuestao(id, sessaoId, editar, null, java.util.List.of(existentes.getFirst(),c)); session.clear();
                    var opcoesPorQuestao = dao.opcoesPorQuestao(id, dao.questoesDoInstrumento(id));
                    check(dao.conjuntos().size() == conjuntosAntes
                            && opcoesPorQuestao.get(questaoId).equals(dao.opcoes(questaoId))
                            && opcoesPorQuestao.get(questaoId).stream().allMatch(o -> o.getConjuntoOpcao() == null),
                            "Múltipla escolha deve recuperar as alternativas sem conjunto");
                    check(dao.opcoes(questaoId).size()==2 && dao.opcoes(questaoId).getFirst().getTexto().equals("Concordo"), "Edição e remoção de alternativas");
                    check(dao.opcoes(questaoId).equals(session.find(Questao.class, questaoId).getListOpcaoQuestao()),
                            "A lista recarregada deve refletir a edição e a remoção de opções");
                    invalido(() -> dao.removerQuestaoDaSessao(outra.getId(), sessaoId, vinculoId));
                    dao.removerQuestaoDaSessao(id, sessaoId, vinculoId); session.clear();
                    check(dao.questoes(id, sessaoId).isEmpty(), "Remoção deve retirar o vínculo da sessão");
                    check(session.find(InstrumentoSessao.class, sessaoId).getListSessaoQuestao().isEmpty(),
                            "Lista da sessão recarregada deve refletir a remoção");
                    check(session.find(Questao.class, questaoId)!=null && dao.opcoes(questaoId).size()==2,
                            "Remoção da sessão deve preservar a questão e suas opções");
                    var periodoInvalido = novo(); periodoInvalido.setFimAplicacao(periodoInvalido.getInicioAplicacao());
                    invalido(() -> dao.gravar(periodoInvalido, "RASCUNHO", null, avaliados));
                    invalido(() -> dao.gravar(novo(), "INEXISTENTE", null, avaliados));
                    System.out.println("Cadastro, edição, auditoria, sessões, questões, validações e vínculos OK.");
                } finally { tx.rollback(); }
                session.clear();
                check(totalAntes==session.createQuery("select count(i) from InstrumentoAvaliativo i", Long.class).getSingleResult(), "Rollback deve preservar os dados existentes");
                System.out.println("Rollback confirmado: nenhum instrumento de teste mantido na base.");
            }
        } finally { StandardServiceRegistryBuilder.destroy(registry); }
    }

    private static void validarOpcoesDoConjunto(Session session) {
        var conjunto = new ConjuntoOpcao();
        conjunto.setNome("Escala de teste " + UUID.randomUUID());
        conjunto.setExclusivo(false);
        session.persist(conjunto);
        for (int ordem : List.of(2, 1)) {
            var opcao = new OpcaoQuestao();
            opcao.setConjuntoOpcao(conjunto);
            opcao.setOrdem(ordem);
            opcao.setTexto("Nível " + ordem);
            opcao.setCorreta(false);
            session.persist(opcao);
        }
        session.flush();
        session.clear();
        var escala = session.find(ConjuntoOpcao.class, conjunto.getId());
        var opcoes = escala.getListOpcaoQuestao();
        check(opcoes.stream().map(OpcaoQuestao::getOrdem).toList().equals(List.of(1, 2)),
                "A escala deve listar as opções em ordem mesmo sem questão vinculada");
        check(opcoes.stream().allMatch(o -> o.getConjuntoOpcao() == escala && o.getQuestao() == null),
                "Cada opção deve referenciar o conjunto correto");
    }

    private static void validarPermissoes(Session session, InstrumentoCadastroDAO cadastro) {
        var perfil = session.createQuery("""
                select mv from MvPessoaTiposEntidade mv join fetch mv.tipoEntidade t
                where mv.authUserId is not null and t.podeResponder = true
                """, MvPessoaTiposEntidade.class).setMaxResults(1).getSingleResult();
        var usuario = session.find(br.com.feliva.auth.models.AuthUser.class, perfil.getAuthUserId());
        var avaliador = perfil.getTipoEntidade();
        var consulta = new AvaliacaoDAOTeste(session);
        var dados = novo();
        dados.setInicioAplicacao(OffsetDateTime.now().minusHours(1));
        var primeiro = alvoTemporario(session);
        var segundo = alvoTemporario(session);
        var id = cadastro.gravar(dados, "PUBLICADO", null, Set.of(primeiro, segundo)).getId();
        java.util.function.LongSupplier ocorrencias = () -> consulta.listDisponiveis(usuario).stream()
                .filter(a -> id.equals(a.instrumento().getId())).count();
        primeiro.getListEntidadeAvaliadora().add(avaliador);
        session.flush();
        check(ocorrencias.getAsLong() == 0, "Permissão parcial deve bloquear o instrumento");
        segundo.getListEntidadeAvaliadora().add(avaliador);
        session.flush();
        check(ocorrencias.getAsLong() == 1, "Permissões completas devem liberar o instrumento uma única vez");
        primeiro.getListEntidadeAvaliadora().remove(avaliador);
        session.flush();
        check(ocorrencias.getAsLong() == 0, "Revogação deve bloquear o instrumento");
    }

    private static TipoEntidade alvoTemporario(Session session) {
        var alvo = new TipoEntidade();
        alvo.setCodigo("TESTE_" + UUID.randomUUID().toString().substring(0, 12));
        alvo.setNome(alvo.getCodigo());
        alvo.setPodeResponder(false);
        alvo.setPodeSerAvaliada(true);
        session.persist(alvo);
        return alvo;
    }

    private static final class AvaliacaoDAOTeste extends AvaliacaoDAO {
        AvaliacaoDAOTeste(Session session) { entityManager = session; }
    }

    private static InstrumentoAvaliativo novo() {
        var i = new InstrumentoAvaliativo(); i.setTitulo("[TESTE ROLLBACK] Cadastro"); i.setCicloReferencia("2026.2");
        i.setCriadoPor("validacao_rollback"); i.setAnonimo(true); i.setPermiteEdicao(true);
        i.setInicioAplicacao(OffsetDateTime.now()); i.setFimAplicacao(OffsetDateTime.now().plusDays(1)); return i;
    }
    private static void check(boolean valor, String mensagem) { if (!valor) throw new AssertionError(mensagem); }
    private static void invalido(Runnable acao) { try { acao.run(); } catch (IllegalArgumentException esperado) { return; } throw new AssertionError("Operação inválida deve ser recusada"); }
    private static final class DAOTeste extends InstrumentoCadastroDAO { DAOTeste(Session s) { entityManager=s; } }
}
