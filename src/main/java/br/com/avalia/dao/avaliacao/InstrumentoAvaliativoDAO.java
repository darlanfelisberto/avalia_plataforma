package br.com.avalia.dao.avaliacao;

import br.com.avalia.dao.DataTableDAO;
import br.com.avalia.modelo.avaliacao.ConjuntoOpcao;
import br.com.avalia.modelo.avaliacao.InstrumentoAvaliativo;
import br.com.avalia.modelo.avaliacao.InstrumentoSessao;
import br.com.avalia.modelo.avaliacao.Questao;
import jakarta.enterprise.context.RequestScoped;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequestScoped
public class InstrumentoAvaliativoDAO extends DataTableDAO<InstrumentoAvaliativo> {

    public InstrumentoAvaliativoDAO() {
        super(InstrumentoAvaliativo.class);
    }

    @Override
    protected Set<String> camposFiltro() {
        return Set.of("titulo", "cicloReferencia", "status");
    }

    @Override
    protected Map<String, String> camposOrdenacao() {
        return Map.of("titulo", "titulo", "cicloReferencia", "cicloReferencia", "status", "status.descricao",
                "inicioAplicacao", "inicioAplicacao", "fimAplicacao", "fimAplicacao",
                "anonimo", "anonimo", "atualizadoEm", "atualizadoEm");
    }

    @Override
    protected String campoIdentificador() {
        return "instrumentoAvaliativoId";
    }

    @Override
    protected List<Order> ordenacaoPadrao(CriteriaBuilder builder, Root<InstrumentoAvaliativo> root) {
        return List.of(builder.desc(root.get("atualizadoEm")));
    }

    @Override
    protected void prepararConsulta(Root<InstrumentoAvaliativo> root) {
        root.fetch("status", JoinType.INNER);
    }

    @Override
    protected Predicate criarPredicado(CriteriaBuilder builder, Root<InstrumentoAvaliativo> root, String campo, String valor) {
        return "status".equals(campo)
                ? builder.equal(root.get("status").get("codigo"), valor)
                : contemIgnoreCase(builder, root.get(campo), valor);
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<InstrumentoAvaliativo> listarTodos() {
        return entityManager.createQuery("""
                select instrumento from InstrumentoAvaliativo instrumento join fetch instrumento.status
                order by instrumento.atualizadoEm desc, instrumento.instrumentoAvaliativoId
                """, InstrumentoAvaliativo.class).getResultList();
    }

    @Transactional
    public InstrumentoAvaliativo findInstrumentosById(UUID id) {

        // Inicialize cada coleção em sua própria consulta. Buscar várias List ao
        // mesmo tempo pode gerar MultipleBagFetchException no Hibernate.
        InstrumentoAvaliativo instrumento = this.entityManager.createQuery("""
                    select distinct i from InstrumentoAvaliativo i
                    left join fetch i.listTiposEntidadeAvaliada
                    where i.instrumentoAvaliativoId = :id
                """, InstrumentoAvaliativo.class)
                .setParameter("id", id)
                .getSingleResult();

        this.entityManager.createQuery("""
                    select distinct i from InstrumentoAvaliativo i
                    left join fetch i.listInstrumentoSessao
                    where i.instrumentoAvaliativoId = :id
                """, InstrumentoAvaliativo.class)
                .setParameter("id", id)
                .getSingleResult();


        this.entityManager.createQuery("""
                    select distinct c from ConjuntoOpcao c
                    left join fetch c.listOpcaoQuestao loq
                    where c.exclusivo = true and exists (
                        select 1 from SessaoQuestao sq
                        where sq.questao.conjuntoOpcao = c
                        and sq.instrumentoSessao.instrumentoAvaliativo.instrumentoAvaliativoId = :id
                    )
                """, ConjuntoOpcao.class)
                .setParameter("id", id)
                .getResultList();

        //carrega conjunto de opçoes reutilizaveis
        this.entityManager.createQuery("""
                    select distinct s from InstrumentoSessao s
                    left join fetch s.listSessaoQuestao lsq
                    left join fetch lsq.questao q
                    left join fetch q.conjuntoOpcao
                    where s.instrumentoAvaliativo.instrumentoAvaliativoId = :id
                """, InstrumentoSessao.class)
                .setParameter("id", id)
                .getResultList();

        //carega opçoes exclusivas
        this.entityManager.createQuery("""
                    select distinct q from InstrumentoSessao s
                    left join  s.listSessaoQuestao lsq
                    left join lsq.questao q
                    left join fetch q.listOpcaoQuestao loq
                    where s.instrumentoAvaliativo.instrumentoAvaliativoId = :id
                """, Questao.class)
                .setParameter("id", id)
                .getResultList();

        this.entityManager.createQuery("""
                    select distinct i from InstrumentoAvaliativo i
                    where i.instrumentoAvaliativoId = :id
                """, InstrumentoAvaliativo.class)
                .setParameter("id", id)
                .getSingleResult();

        return instrumento;
    }
}
