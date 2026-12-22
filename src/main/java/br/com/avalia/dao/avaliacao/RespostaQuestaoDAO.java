package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.RespostaInstrumento;
import br.com.avalia.modelo.avaliacao.RespostaQuestao;
import jakarta.enterprise.context.RequestScoped;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RequestScoped
public class RespostaQuestaoDAO extends InjectEntityDAO<RespostaQuestao> {
    public RespostaQuestaoDAO() {
        super(RespostaQuestao.class);
    }

    public Map<UUID, RespostaQuestao> listRespostaQuestao(RespostaInstrumento resposta) {
        var linhas = entityManager.createQuery("""
                select r from RespostaQuestao r join fetch r.questao left join fetch r.opcaoQuestao
                where r.respostaInstrumento = :resposta
                """, RespostaQuestao.class).setParameter("resposta", resposta).getResultList();
        var porQuestao = new HashMap<UUID, RespostaQuestao>();
        for (var linha : linhas) {
            var questao = linha.getQuestao();
            if ("MULTIPLA_ESCOLHA".equals(questao.getTipo())) {
                var item = porQuestao.computeIfAbsent(questao.getId(), id -> new RespostaQuestao());
                item.setQuestao(questao);
                item.setRespostaInstrumento(resposta);
                if (linha.getOpcaoQuestao() != null) item.getEscolhas().add(linha.getOpcaoQuestao());
            } else {
                porQuestao.put(questao.getId(), linha);
            }
        }
        return porQuestao;
    }
}
