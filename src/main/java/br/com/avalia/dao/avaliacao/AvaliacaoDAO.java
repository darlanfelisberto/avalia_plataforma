package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.academico.Servidor;
import br.com.avalia.modelo.academico.Turma;
import br.com.avalia.modelo.avaliacao.*;
import br.com.feliva.auth.models.AuthUser;
import com.google.common.collect.ListMultimap;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@RequestScoped
public class AvaliacaoDAO extends InjectEntityDAO<RespostaInstrumento> {
    private InstrumentoCadastroDAO cadastro;

    @Inject
    void setCadastro(InstrumentoCadastroDAO cadastro) { this.cadastro = cadastro; }

    public AvaliacaoDAO() {
        super(RespostaInstrumento.class);
    }

    public record TurmaOpcao(DocenteAvaliado alvo, String disciplina, String codigo, int ano,
                        int periodo, String professor) implements Serializable {}

    public record Opcao(TurmaOpcao turma, Participacao participacao) implements Serializable {}

    public record Avaliacao(InstrumentoAvaliativo instrumento, Participacao participacao,
                            boolean docente, List<Opcao> opcoes) implements Serializable {

        public Opcao localizar(DocenteAvaliado alvo) {
            return opcoes.stream().filter(o -> o.turma().alvo().equals(alvo)).findFirst().orElse(null);
        }
    }

    private List<TurmaOpcao> turmas(UUID usuario) {
        var linhas = entityManager.unwrap(org.hibernate.Session.class).createNativeQuery("""
                select distinct t.id, s.id, c.nome, coalesce(t.codigo_turma, cast(t.id as text)),
                       t.ano, t.periodo, coalesce(nullif(trim(p.nome_social), ''), p.nome)
                from avaliacao.mv_pessoa_tipos_entidade mv
                join sig.aluno a on a.id_pessoa = mv.id_pessoa
                join sig.matricula m on m.id_aluno = a.id
                join sig.turma t on t.id = m.id_turma
                join sig.componente_curricular c on c.id = t.id_componente_curricular
                left join sig.docente_turma d on d.id_turma = t.id and d.id_servidor is not null
                left join sig.servidor s on s.id = d.id_servidor
                left join sig.v_pessoa p on p.id_pessoa = s.id_pessoa
                where mv.auth_user_id = :usuario and mv.codigo = 'ALUNO'
                  and (m.situacao is null or upper(m.situacao) not in ('CANCELADA','TRANCADA','EXCLUÍDA'))
                order by 5 desc, 6 desc, 3, 4, 7, 1, 2
                """, Object[].class).setParameter("usuario", usuario).getResultList();
        return linhas.stream().map(r -> new TurmaOpcao(r[1] == null ? null : new DocenteAvaliado((Integer) r[0], (Integer) r[1]),
                (String) r[2], (String) r[3], (Integer) r[4], (Integer) r[5], (String) r[6])).toList();
    }

    private boolean disponivel(InstrumentoAvaliativo i, Participacao p) {
        return p == null || (i.getPermiteEdicao() && !i.getAnonimo() && p.getRespostaInstrumento() != null);
    }

    public List<Avaliacao> listDisponiveis(AuthUser usuario) {
        return consultar(usuario, null);
    }

    public Avaliacao disponivel(AuthUser usuario, UUID id) {
        return consultar(usuario, Objects.requireNonNull(id)).stream().findFirst().orElse(null);
    }

    private List<Avaliacao> consultar(AuthUser usuario, UUID id) {
        var linhas = entityManager.createQuery("""
               select i, p, exists (select 1 from InstrumentoAvaliativo x
                   join x.listTiposEntidadeAvaliada tipo where x = i and tipo.codigo = 'DOCENTE'),
                   p.turma.id, p.servidor.id
               from InstrumentoAvaliativo i
               left join Participacao p on p.instrumentoAvaliativo = i and p.authUser.authUserId = :usuario
               left join fetch p.respostaInstrumento
               where (:id is null or i.instrumentoAvaliativoId = :id)
               and i.status.codigo = 'PUBLICADO'
               and i.inicioAplicacao <= :agora and :agora < i.fimAplicacao
               and i.consolidadoEm is null
               and exists (
                   select ea.tipoEntidadeId
                   from InstrumentoAvaliativo i2
                   join i2.listTiposEntidadeAvaliada tea
                   join tea.listEntidadeAvaliadora ea
                   where i2 = i
                   and ea in (
                       select perfil
                       from MvPessoaTiposEntidade mv
                       join mv.tipoEntidade perfil
                       where mv.authUserId = :usuario
                   )
                   group by ea.tipoEntidadeId
                   having count(distinct tea.tipoEntidadeId) = size(i.listTiposEntidadeAvaliada)
               )
               order by i.fimAplicacao, i.titulo
                """, Object[].class)
                .setParameter("id", id)
                .setParameter("usuario", usuario.getMMId())
                .setParameter("agora", OffsetDateTime.now())
                .getResultList();
        var porInstrumento = linhas.stream().collect(Collectors.groupingBy(
                r -> (InstrumentoAvaliativo) r[0], LinkedHashMap::new, Collectors.toList()));
        var resultado = new ArrayList<Avaliacao>();
        List<TurmaOpcao> turmas = null;
        for (var grupo : porInstrumento.entrySet()) {
            var i = grupo.getKey();
            var envios = new HashMap<DocenteAvaliado, Participacao>();
            for (var linha : grupo.getValue()) {
                if (linha[1] instanceof Participacao p) {
                    var chave = linha[3] == null ? null : new DocenteAvaliado((Integer) linha[3], (Integer) linha[4]);
                    envios.put(chave, p);
                }
            }
            var geral = envios.get(null);
            if (!(boolean) grupo.getValue().getFirst()[2]) {
                if (disponivel(i, geral)) resultado.add(new Avaliacao(i, geral, false, List.of()));
                continue;
            }
            // Uma participação antiga sem turma não pode ser atribuída a um docente.
            if (geral != null) continue;
            if (turmas == null) turmas = turmas(usuario.getMMId());
            // O ciclo identifica o instrumento. A matrícula determina as turmas.
            var opcoes = turmas.stream().filter(t -> t.alvo() != null)
                    .map(t -> new Opcao(t, envios.get(t.alvo())))
                    .filter(o -> disponivel(i, o.participacao())).toList();
            if (!opcoes.isEmpty() || (!turmas.isEmpty() && turmas.stream().allMatch(t -> t.alvo() == null))) {
                resultado.add(new Avaliacao(i, null, true, opcoes));
            }
        }
        return resultado;
    }

    @Transactional
    public void enviar(AuthUser usuario, InstrumentoAvaliativo exibido, Participacao anterior,
                       RespostaInstrumento resposta, DocenteAvaliado alvo) {
        var id = exibido.getId();
        entityManager.find(InstrumentoAvaliativo.class, id, LockModeType.PESSIMISTIC_WRITE);
        var atual = disponivel(usuario, id);
        if (atual == null || !Objects.equals(atual.instrumento().getAnonimo(), exibido.getAnonimo())) {
            throw new IllegalArgumentException("Avaliação indisponível ou alterada. Consulte a lista de avaliações.");
        }
        var opcao = atual.localizar(alvo);
        if (atual.docente() ? opcao == null : alvo != null) {
            throw new IllegalArgumentException("Turma ou docente indisponível. Consulte as avaliações novamente.");
        }
        var participacao = opcao == null ? atual.participacao() : opcao.participacao();
        var envio = participacao == null ? null : participacao.getRespostaInstrumento();
        if (!Objects.equals(participacao, anterior)
                || (participacao != null && !participacao.getRegistradaEm().isEqual(anterior.getRegistradaEm()))
                || !Objects.equals(envio == null ? null : envio.getId(), resposta.getId())) {
            throw new IllegalArgumentException("A resposta mudou. Abra a avaliação novamente.");
        }

        var linhas = validar(exibido, resposta.getRespostas());
        boolean novoEnvio = envio == null;
        if (novoEnvio) {
            envio = new RespostaInstrumento(atual.instrumento());
            if (alvo != null) {
                envio.setTurma(entityManager.getReference(Turma.class, alvo.turma()));
                envio.setServidor(entityManager.getReference(Servidor.class, alvo.servidor()));
            }
        } else {
            entityManager.createQuery("delete from RespostaQuestao r where r.respostaInstrumento = :envio")
                    .setParameter("envio", envio).executeUpdate();
        }
        envio.setStatus("ENVIADA");
        envio.setDataEnvio(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
        if (novoEnvio) entityManager.persist(envio);
        if (participacao == null) {
            entityManager.persist(new Participacao(usuario, atual.instrumento(), envio));
        } else {
            participacao.setRegistradaEm(OffsetDateTime.now());
            if (novoEnvio) participacao.setRespostaInstrumento(envio);
        }
        for (var linha : linhas) {
            linha.setRespostaInstrumento(envio);
            entityManager.persist(linha);
        }
    }

    private List<RespostaQuestao> validar(InstrumentoAvaliativo instrumento, ListMultimap<UUID, RespostaQuestao> itens) {
        var id = instrumento.getId();
        var exibidos = instrumento.getListInstrumentoSessao().stream()
                .flatMap(s -> s.getListSessaoQuestao().stream())
                .collect(Collectors.toMap(SessaoQuestao::getId, SessaoQuestao::getQuestao));
        var vinculos = cadastro.questoesDoInstrumento(id);
        var opcoes = cadastro.opcoesPorQuestao(id, vinculos);
        String alterada = "As questões mudaram. Abra a avaliação novamente.";
        if (vinculos.isEmpty() || vinculos.size() != exibidos.size()) throw new IllegalArgumentException(alterada);
        var respostas = new ArrayList<RespostaQuestao>();
        for (var vinculo : vinculos) {
            var questao = vinculo.getQuestao();
            var linhas = itens.get(questao.getId());
            var anterior = exibidos.get(vinculo.getId());
            if (linhas.isEmpty() || !questao.equals(anterior)
                    || !questao.getTipo().equals(anterior.getTipo()) || !questao.getEnunciado().equals(anterior.getEnunciado())) {
                throw new IllegalArgumentException(alterada);
            }
            int antes = respostas.size();
            var tipo = TipoQuestaoId.valueOf(questao.getTipo());
            if (tipo != TipoQuestaoId.MULTIPLA_ESCOLHA && linhas.size() != 1) {
                throw new IllegalArgumentException(alterada);
            }
            if (tipo == TipoQuestaoId.DESCRITIVA) {
                var item = linhas.getFirst();
                if (item.getTexto() != null && !item.getTexto().isBlank()) {
                    var resposta = new RespostaQuestao();
                    resposta.setQuestao(questao);
                    resposta.setTexto(item.getTexto().strip());
                    respostas.add(resposta);
                }
            } else {
                var marcadas = linhas.stream().map(RespostaQuestao::getOpcaoQuestao)
                        .filter(Objects::nonNull).distinct().toList();
                var permitidas = opcoes.get(questao.getId());
                var apresentadas = anterior.getOpcoesDisponiveis();
                if (!permitidas.equals(apresentadas) || !permitidas.containsAll(marcadas)) {
                    throw new IllegalArgumentException(alterada);
                }
                for (int i = 0; i < permitidas.size(); i++) {
                    if (!permitidas.get(i).getTexto().equals(apresentadas.get(i).getTexto())) {
                        throw new IllegalArgumentException(alterada);
                    }
                }
                for (var opcao : marcadas) {
                    var resposta = new RespostaQuestao();
                    resposta.setQuestao(questao);
                    resposta.setOpcaoQuestao(opcao);
                    respostas.add(resposta);
                }
            }
            if (vinculo.getObrigatoria() && respostas.size() == antes) {
                throw new IllegalArgumentException("Preencha todas as questões obrigatórias.");
            }
        }
        return respostas;
    }
}
