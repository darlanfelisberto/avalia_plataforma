package br.com.avalia.dao.avaliacao;

import jakarta.enterprise.context.RequestScoped;
import br.com.avalia.modelo.academico.PessoaSig;
import br.com.feliva.auth.models.AuthUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.UUID;

@RequestScoped
public class RespondenteDAO {
    @PersistenceContext(unitName = "avaliaPU")
    private EntityManager entityManager;

    public record Respondente(UUID usuarioId, List<String> tipos) {}



    private List<String> tipos(UUID usuarioId) {
        return entityManager.createQuery("""
                select t.codigo from Entidade e
                join e.tipoEntidade t
                join e.pessoa s
                join s.pessoa a
                where a.authUser.authUserId = :usuario and e.ativo and t.podeResponder
                  and t.codigo in ('DOCENTE', 'SERVIDOR', 'ALUNO', 'EGRESSO')
                union select 'EXTERNO' from AuthUser u join u.setPermissao p
                    where u.authUserId = :usuario and upper(p.nome) = 'EXTERNO'
                """, String.class).setParameter("usuario", usuarioId).getResultList();
    }
}
