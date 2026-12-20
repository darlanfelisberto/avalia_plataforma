package br.com.avalia.dao.avaliacao;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.UUID;

@RequestScoped
public class RespondenteDAO {
    @PersistenceContext(unitName = "avaliaPU")
    private EntityManager entityManager;
    @Inject private HttpServletRequest request;

    public record Respondente(UUID usuarioId, List<String> tipos) {}

    public Respondente atual() {
        var principal = request.getUserPrincipal();
        if (principal == null) return null;

        // O provedor usa preferred_username para identificar a conta.
        var contas = entityManager.createNativeQuery("""
                select u.auth_user_id from auth.auth_user u
                where u.username = :login and u.inativo = false
                """, UUID.class).setParameter("login", principal.getName()).getResultList();
        if (contas.size() != 1) return null;
        var usuarioId = (UUID) contas.getFirst();
        return new Respondente(usuarioId, tipos(usuarioId));
    }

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
