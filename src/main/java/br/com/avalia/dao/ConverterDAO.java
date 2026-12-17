package br.com.avalia.dao;

import br.com.avalia.modelo.Model;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.UUID;

@RequestScoped
public class ConverterDAO  {

    @PersistenceContext(unitName = "avaliaPU")
    protected EntityManager entityManager;

    public Model<?> findBd(Class<?> entity, Object id){
        return (Model<?>)  entityManager.find(entity, id );
    }

    public Model<?> findBd(Class <?>entity, Class<?> gerics, String id){
        if(gerics.equals(UUID.class)) {
            return this.findBd(entity, UUID.fromString(id));
        }else {
            return this.findBd(entity, Integer.parseInt(id));
        }
    }
}

