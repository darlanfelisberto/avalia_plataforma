package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.Model;
import br.com.avalia.modelo.academico.PessoaSig;
import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Leitura da view materializada mantida pelo PostgreSQL, fora do DDL do Hibernate. */
@Entity
@Immutable
@Cacheable(false)
@IdClass(MvPessoaTiposEntidade.Chave.class)
@Table(name = "mv_pessoa_tipos_entidade", schema = "avaliacao")
public class MvPessoaTiposEntidade extends Model<MvPessoaTiposEntidade.Chave> {
    @Serial
    private static final long serialVersionUID = 1L;

    public record Chave(Integer idPessoa, UUID tipoEntidadeId) implements Serializable {}

    @Id
    @Column(name = "id_pessoa", nullable = false)
    private Integer idPessoa;

    @Id
    @Column(name = "tipo_entidade_id", nullable = false)
    private UUID tipoEntidadeId;

    @Column(name = "cpf_cnpj", length = 14)
    private String cpfCnpj;

    @Column(name = "codigo", length = 30)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_pessoa", insertable = false, updatable = false)
    private PessoaSig pessoa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tipo_entidade_id", insertable = false, updatable = false)
    private TipoEntidade tipoEntidade;

    @Override
    public Chave getId() {
        return new Chave(idPessoa, tipoEntidadeId);
    }

    public Integer getIdPessoa() {
        return idPessoa;
    }

    public UUID getTipoEntidadeId() {
        return tipoEntidadeId;
    }

    public String getCpfCnpj() {
        return cpfCnpj;
    }

    public String getCodigo() {
        return codigo;
    }

    public PessoaSig getPessoa() {
        return pessoa;
    }

    public TipoEntidade getTipoEntidade() {
        return tipoEntidade;
    }
}
