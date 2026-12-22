package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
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
    @Inject private InstrumentoCadastroDAO cadastro;

    public AvaliacaoDAO() {
        super(RespostaInstrumento.class);
    }

    public record Avaliacao(InstrumentoAvaliativo instrumento, Participacao participacao) implements Serializable {}

    public List<Avaliacao> listDisponiveis(AuthUser usuario) {
        return consultar(usuario, null);
    }

    public Avaliacao disponivel(AuthUser usuario, UUID id) {
        return consultar(usuario, Objects.requireNonNull(id)).stream().findFirst().orElse(null);
    }

    private List<Avaliacao> consultar(AuthUser usuario, UUID id) {
        return entityManager.createQuery("""
               select i, p from InstrumentoAvaliativo i
               left join Participacao p on p.instrumentoAvaliativo = i and p.authUser.authUserId = :usuario
               left join fetch p.respostaInstrumento
               where (:id is null or i.instrumentoAvaliativoId = :id)
               and i.status.codigo = 'PUBLICADO'
               and i.inicioAplicacao <= :agora and :agora < i.fimAplicacao
               and (p is null or (i.permiteEdicao = true and i.anonimo = false))
               and exists (
                   select 1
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
               )
               order by i.fimAplicacao, i.titulo
                """, Object[].class)
                .setParameter("id", id)
                .setParameter("usuario", usuario.getMMId())
                .setParameter("agora", OffsetDateTime.now())
                .getResultList().stream()
                .map(row -> new Avaliacao((InstrumentoAvaliativo) row[0], (Participacao) row[1]))
                .toList();
    }

    @Transactional
    public void enviar(AuthUser usuario, InstrumentoAvaliativo exibido, Participacao anterior,
                       RespostaInstrumento resposta) {
        var id = exibido.getId();
        entityManager.find(InstrumentoAvaliativo.class, id, LockModeType.PESSIMISTIC_WRITE);
        var atual = disponivel(usuario, id);
        if (atual == null || !Objects.equals(atual.instrumento().getAnonimo(), exibido.getAnonimo())) {
            throw new IllegalArgumentException("Avaliação indisponível ou alterada. Consulte a lista de avaliações.");
        }
        var participacao = atual.participacao();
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
