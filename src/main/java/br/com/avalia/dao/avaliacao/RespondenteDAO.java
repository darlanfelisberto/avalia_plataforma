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

    @SuppressWarnings("unchecked")
    private List<String> tipos(UUID usuarioId) {
        return entityManager.createNativeQuery("""
                with pessoa as (
                    select p.id_pessoa from auth.pessoas a
                    join academico.pessoa p on p.cpf_cnpj = regexp_replace(a.cpf, '[^0-9]', '', 'g')
                    where a.auth_user_id = :usuario and length(p.cpf_cnpj) = 11
                    union all
                    select v.id_pessoa from avaliacao.usuario_academico v
                    where v.auth_user_id = :usuario
                      and not exists (select 1 from auth.pessoas a where a.auth_user_id = v.auth_user_id)
                ), servidores as (
                    select case
                        when upper(c.denominacao) like 'PROF%' or upper(s.situacao) like 'PROFESSOR%'
                            or upper(s.categoria) = 'DOCENTE' then 'DOCENTE'
                        else 'SERVIDOR' end as tipo
                    from pessoa p join academico.servidor s using (id_pessoa)
                    left join academico.cargo c on c.id = s.id_cargo
                    where (s.data_desligamento is null or s.data_desligamento > current_date)
                      and (s.admissao is null or s.admissao <= current_date)
                      and upper(coalesce(s.situacao, '')) not in ('APOSENTADO', 'INSTITUIDOR DE PENSÃO')
                ), alunos as (
                    select upper(a.situacao) as situacao from pessoa p join academico.aluno a using (id_pessoa)
                )
                select tipo from servidores
                union select 'ALUNO' from alunos where situacao in ('ATIVO', 'FORMANDO')
                union select 'EGRESSO' from alunos where situacao in ('CONCLUÍDO', 'CONCLUIDO', 'FORMADO')
                    and not exists (select 1 from alunos where situacao in ('ATIVO', 'FORMANDO'))
                union select 'EXTERNO' from auth.auth_user_permissao up
                    join auth.permissao p using (permissao_id)
                    where up.auth_user_id = :usuario and upper(p.nome) = 'EXTERNO'
                """, String.class).setParameter("usuario", usuarioId).getResultList();
    }
}
