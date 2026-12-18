package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.TipoEntidade;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.util.List;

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

    @Transactional
    public void atualizarAvaliadores(TipoEntidade avaliado) {
        var destino = entityManager.find(TipoEntidade.class, avaliado.getId(), LockModeType.PESSIMISTIC_WRITE);
        if (destino == null || !destino.getPodeSerAvaliada()) {
            throw new IllegalArgumentException("Tipo avaliado indisponível.");
        }

        var selecionados = avaliado.getListEntidadeAvaliadora();
        var permitidos = podeResponder();
        if (!permitidos.containsAll(selecionados)) {
            throw new IllegalArgumentException("Selecione apenas tipos que podem responder.");
        }

        // A consulta retorna a própria instância gerenciada de destino quando há autoavaliação.
        var atuais = destino.getListEntidadeAvaliadora();
        atuais.retainAll(selecionados);
        for (var tipo : permitidos) {
            if (selecionados.contains(tipo)) {
                atuais.add(tipo);
            }
        }
    }

    public List<TipoEntidade> podeResponder() {
        return entityManager.createQuery("""
                select p from TipoEntidade p 
                where p.podeResponder = true
                order by p.nome
                """, TipoEntidade.class).getResultList();
    }
}
