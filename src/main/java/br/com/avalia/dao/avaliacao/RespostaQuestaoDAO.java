package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.RespostaInstrumento;
import br.com.avalia.modelo.avaliacao.RespostaQuestao;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import jakarta.enterprise.context.RequestScoped;
import java.util.UUID;

@RequestScoped
public class RespostaQuestaoDAO extends InjectEntityDAO<RespostaQuestao> {
    public RespostaQuestaoDAO() {
        super(RespostaQuestao.class);
    }

    public ListMultimap<UUID, RespostaQuestao> listRespostaQuestao(RespostaInstrumento resposta) {
        var linhas = entityManager.createQuery("""
                select r from RespostaQuestao r join fetch r.questao left join fetch r.opcaoQuestao
                where r.respostaInstrumento = :resposta
                """, RespostaQuestao.class).setParameter("resposta", resposta).getResultList();
        ListMultimap<UUID, RespostaQuestao> porQuestao = ArrayListMultimap.create();
        for (var linha : linhas) {
            var questao = linha.getQuestao();
            porQuestao.put(questao.getId(), linha);
        }
        return porQuestao;
    }
}
