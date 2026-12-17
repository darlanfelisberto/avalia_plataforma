package br.com.avalia;


import br.com.avalia.modelo.ModelConverter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;

import java.io.Serializable;

@ApplicationScoped
public class AppInicializer implements Serializable {

    @PersistenceUnit(unitName = "avaliaPU")
    private EntityManagerFactory emf;

    /**
     * Metodo responsavel por pegar todas as entitys e registrar no ModelConverter
     *
     * @param pointless
     */
    public void onStart(@Observes @Initialized(ApplicationScoped.class) Object pointless) {
        System.out.println("AppInicializer.onStart() ");
        this.emf.getMetamodel().getEntities().forEach(entityType -> {
            ModelConverter.register(entityType.getJavaType());
        });

    }
}
