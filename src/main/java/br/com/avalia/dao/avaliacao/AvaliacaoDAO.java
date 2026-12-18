package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.*;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;

@RequestScoped
public class AvaliacaoDAO extends InjectEntityDAO<RespostaInstrumento> {
    @Inject private RespondenteDAO respondentes;
    @Inject private InstrumentoCadastroDAO cadastro;

    public AvaliacaoDAO() {
        super(RespostaInstrumento.class);
    }

    public record Avaliacao(InstrumentoAvaliativo instrumento, Participacao participacao) implements Serializable {}

    public List<Avaliacao> disponiveis() {
        return consultar(respondentes.atual(), null);
    }

    public Avaliacao abrir(UUID id) {
        if (id == null) return null;
        return consultar(respondentes.atual(), id).stream().findFirst().orElse(null);
    }

    private List<Avaliacao> consultar(RespondenteDAO.Respondente usuario, UUID id) {
        if (usuario == null || usuario.tipos().isEmpty()) return List.of();
        String consulta = """
                select i, p from InstrumentoAvaliativo i
                left join Participacao p on p.instrumentoAvaliativo = i and p.usuarioId = :usuario
                where i.status.codigo = 'EM_APLICACAO' and i.consolidadoEm is null
                  and i.inicioAplicacao <= :agora and :agora < i.fimAplicacao
                  and (p is null or (i.permiteEdicao = true and i.anonimo = false and p.respostaInstrumento is not null))
                  and exists (select 1 from SessaoQuestao sq where sq.instrumentoSessao.instrumentoAvaliativo = i)
                  and not exists (
                      select 1 from SessaoQuestao sq join sq.questao q
                      where sq.instrumentoSessao.instrumentoAvaliativo = i
                        and q.tipo <> 'DESCRITIVA' and not exists (
                            select 1 from OpcaoQuestao o
                            where (q.tipo = 'ESCALAS' and o.conjuntoOpcao = q.conjuntoOpcao)
                               or (q.tipo in ('UNICA_ESCOLHA', 'MULTIPLA_ESCOLHA') and o.questao = q)
                        )
                  )
                  and exists (
                      select 1 from InstrumentoTipoEntidadeRespondente r join r.tipoEntidade t
                      where r.instrumentoAvaliativo = i and t.podeResponder = true and t.codigo in :tipos
                        and not exists (
                            select 1 from InstrumentoTipoEntidadeAvaliada a
                            where a.instrumentoAvaliativo = i and (
                                a.tipoEntidadeAlvo.podeSerAvaliada = false or not exists (
                                    select 1 from TipoEntidadePermissao regra
                                    where regra.tipoRespondente = t and regra.tipoAvaliado = a.tipoEntidadeAlvo
                                )
                            )
                        )
                  )
                """;
        if (id != null) consulta += " and i.instrumentoAvaliativoId = :id";
        var query = entityManager.createQuery(consulta + " order by i.fimAplicacao, i.titulo", Object[].class)
                .setParameter("usuario", usuario.usuarioId())
                .setParameter("agora", OffsetDateTime.now())
                .setParameter("tipos", usuario.tipos());
        if (id != null) query.setParameter("id", id);
        return query.getResultList().stream()
                .map(row -> new Avaliacao((InstrumentoAvaliativo) row[0], (Participacao) row[1])).toList();
    }

    public List<ItemResposta> montarFormulario(Avaliacao avaliacao) {
        var id = avaliacao.instrumento().getId();
        var vinculos = cadastro.questoesDoInstrumento(id);
        var opcoes = cadastro.opcoesPorQuestao(id, vinculos);
        var itens = vinculos.stream()
                .map(v -> new ItemResposta(v, opcoes.get(v.getQuestao().getId()))).toList();
        if (avaliacao.participacao() != null) {
            var respostas = entityManager.createQuery("""
                    select r from RespostaQuestao r join fetch r.questao left join fetch r.opcaoQuestao
                    where r.respostaInstrumento = :resposta
                    """, RespostaQuestao.class)
                    .setParameter("resposta", avaliacao.participacao().getRespostaInstrumento()).getResultList();
            var porQuestao = new HashMap<Questao, ItemResposta>();
            itens.forEach(item -> porQuestao.put(item.getVinculo().getQuestao(), item));
            for (var resposta : respostas) {
                var item = porQuestao.get(resposta.getQuestao());
                if (item == null) continue;
                var opcao = resposta.getOpcaoQuestao();
                if (opcao == null) item.setTexto(resposta.getTexto());
                else if ("MULTIPLA_ESCOLHA".equals(resposta.getQuestao().getTipo())) item.getEscolhas().add(opcao);
                else item.setEscolha(opcao);
            }
        }
        return itens;
    }

    @Transactional
    public void enviar(Avaliacao exibida, List<ItemResposta> itens) {
        UUID id = exibida.instrumento().getId();
        var usuario = respondentes.atual();
        // Serializa o envio e a revalidação para impedir duas participações simultâneas.
        entityManager.find(InstrumentoAvaliativo.class, id, LockModeType.PESSIMISTIC_WRITE);
        var atual = consultar(usuario, id).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Esta avaliação já foi enviada ou está indisponível."));
        var participacao = atual.participacao();
        if (!Objects.equals(participacao, exibida.participacao())
                || (participacao != null && !participacao.getRegistradaEm().isEqual(exibida.participacao().getRegistradaEm()))) {
            throw new IllegalArgumentException("A resposta foi alterada em outra página. Abra a avaliação novamente.");
        }
        var instrumento = atual.instrumento();
        if (!Objects.equals(instrumento.getAnonimo(), exibida.instrumento().getAnonimo())) {
            throw new IllegalArgumentException("O anonimato da avaliação mudou. Abra a avaliação novamente.");
        }
        var respostas = validar(id, itens);
        RespostaInstrumento envio;
        if (participacao == null) {
            envio = new RespostaInstrumento();
            envio.setInstrumentoAvaliativo(instrumento);
            participacao = new Participacao();
            participacao.setUsuarioId(usuario.usuarioId());
            participacao.setInstrumentoAvaliativo(instrumento);
            if (!instrumento.getAnonimo()) participacao.setRespostaInstrumento(envio);
        } else {
            envio = participacao.getRespostaInstrumento();
            entityManager.createQuery("delete from RespostaQuestao r where r.respostaInstrumento = :envio")
                    .setParameter("envio", envio).executeUpdate();
        }
        envio.setStatus("ENVIADA");
        envio.setDataEnvio(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
        participacao.setRegistradaEm(OffsetDateTime.now());
        if (atual.participacao() == null) {
            entityManager.persist(envio);
            entityManager.persist(participacao);
        }
        for (var resposta : respostas) {
            resposta.setRespostaInstrumento(envio);
            entityManager.persist(resposta);
        }
    }

    private List<RespostaQuestao> validar(UUID id, List<ItemResposta> itens) {
        var vinculos = cadastro.questoesDoInstrumento(id);
        var opcoes = cadastro.opcoesPorQuestao(id, vinculos);
        String alterada = "As questões mudaram. Abra a avaliação novamente.";
        if (vinculos.isEmpty() || vinculos.size() != itens.size()) throw new IllegalArgumentException(alterada);
        var respostas = new ArrayList<RespostaQuestao>();
        for (int posicao = 0; posicao < vinculos.size(); posicao++) {
            var vinculo = vinculos.get(posicao);
            var questao = vinculo.getQuestao();
            var item = itens.get(posicao);
            var anterior = item.getVinculo().getQuestao();
            if (!vinculo.equals(item.getVinculo()) || !questao.equals(anterior)
                    || !questao.getTipo().equals(anterior.getTipo()) || !questao.getEnunciado().equals(anterior.getEnunciado())) {
                throw new IllegalArgumentException(alterada);
            }
            int antes = respostas.size();
            var tipo = TipoQuestaoId.valueOf(questao.getTipo());
            if (tipo == TipoQuestaoId.DESCRITIVA) {
                if (item.getTexto() != null && !item.getTexto().isBlank()) {
                    var resposta = new RespostaQuestao();
                    resposta.setQuestao(questao);
                    resposta.setTexto(item.getTexto().strip());
                    respostas.add(resposta);
                }
            } else {
                Set<OpcaoQuestao> marcadas = item.getEscolhas();
                if (tipo != TipoQuestaoId.MULTIPLA_ESCOLHA) {
                    marcadas = item.getEscolha() == null ? Set.of() : Set.of(item.getEscolha());
                }
                var permitidas = opcoes.get(questao.getId());
                if (!permitidas.equals(item.getOpcoes()) || !permitidas.containsAll(marcadas)) {
                    throw new IllegalArgumentException(alterada);
                }
                for (int i = 0; i < permitidas.size(); i++) {
                    if (!permitidas.get(i).getTexto().equals(item.getOpcoes().get(i).getTexto())) {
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
