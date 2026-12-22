package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.DataTableDAO;
import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.RespostaInstrumento;
import br.com.avalia.modelo.avaliacao.RespostaQuestao;
import br.com.avalia.modelo.avaliacao.TipoQuestao;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.NoResultException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.transaction.Transactional;

import java.util.*;

@RequestScoped
public class RespostaQuestaoDAO extends InjectEntityDAO<RespostaQuestao> {
    public RespostaQuestaoDAO() {
        super(RespostaQuestao.class);
    }

   public Map<UUID,RespostaQuestao> listRespostaQuestao(RespostaInstrumento respostaInstrumento){
        try {
            var lista = this.entityManager.createQuery("""
                    select rq from RespostaQuestao rq
                    left join fetch rq.questao q
                    where rq.respostaInstrumento = :respostaInstrumento
                """, RespostaQuestao.class).setParameter("respostaInstrumento", respostaInstrumento).getResultList();
            var retorno = new HashMap<UUID, RespostaQuestao>();
            lista.forEach(row ->{
                retorno.put(row.getQuestao().getId(), row);
            });
            return retorno;
        } catch (NoResultException e) {
            return Map.of();
        }
   }

}
