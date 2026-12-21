package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.InjectEntityDAO;
import br.com.avalia.modelo.avaliacao.*;
import br.com.feliva.auth.models.AuthUser;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.NoResultException;

@RequestScoped
public class ParticipacaoDAO extends InjectEntityDAO<Participacao> {

    public ParticipacaoDAO() {
        super(Participacao.class);
    }


    public Participacao findByUserAndInstrimento(AuthUser u,InstrumentoAvaliativo i){
        try {
            return this.entityManager.createQuery("from Participacao p where p.authUser = :authUser and p.instrumentoAvaliativo = :intrumento",Participacao.class).setParameter("authUser",u).setParameter("intrumento",i).getSingleResult();
        }catch (NoResultException e){
            return null;
        }
    }

}
