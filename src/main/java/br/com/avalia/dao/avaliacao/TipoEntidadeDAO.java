package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.TipoEntidade;
import br.com.avalia.modelo.avaliacao.TipoEntidadePermissao;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Set;

@RequestScoped
public class TipoEntidadeDAO extends InjectEntityDAO<TipoEntidade> {
    public TipoEntidadeDAO() {
        super(TipoEntidade.class);
    }

    public List<TipoEntidade> listAll() {
        return entityManager.createQuery("""
                select p from TipoEntidade p 
                order by p.nome
                """, TipoEntidade.class).getResultList();
    }

    public List<TipoEntidade> podeSerAvaliado() {
        return entityManager.createQuery("""
                select p from TipoEntidade p 
                left join fetch p.listEntidadeAvaliadora lea
                where p.podeSerAvaliada = true
                order by p.nome
                """, TipoEntidade.class).getResultList();
    }

    public List<TipoEntidade> podeResponder() {
        return entityManager.createQuery("""
                select p from TipoEntidade p 
                where p.podeResponder = true
                order by p.nome
                """, TipoEntidade.class).getResultList();
    }
}
