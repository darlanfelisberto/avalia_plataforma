package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.Model;
import jakarta.persistence.*;

import java.io.Serial;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.DynamicInsert;

@Entity
@Table(name = "tipo_entidade", schema = "avaliacao", uniqueConstraints = {
        @UniqueConstraint(name = "tipo_entidade_codigo_key", columnNames = {"codigo"})
    })
@DynamicInsert
public class TipoEntidade extends Model<UUID> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "tipo_entidade_id", nullable = false)
    private UUID tipoEntidadeId;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    @Column(name = "nome", nullable = false, length = 100)
    private String nome;

    @Column(name = "pode_ser_avaliada", nullable = false)
    private Boolean podeSerAvaliada;

    @Column(name = "pode_responder", nullable = false)
    private Boolean podeResponder;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "tipo_entidade_avaliadora",
            schema = "avaliacao",
            joinColumns = { @JoinColumn(name = "tipo_entidade_id") },
            inverseJoinColumns = { @JoinColumn(name = "tipo_entidade_avaliadora_id") }
    )
    private Set<TipoEntidade> listEntidadeAvaliadora = new LinkedHashSet<>();

    public TipoEntidade() {
    }

    @Override
    public UUID getId() {
        return tipoEntidadeId;
    }

    public UUID getTipoEntidadeId() {
        return tipoEntidadeId;
    }

    public void setTipoEntidadeId(UUID tipoEntidadeId) {
        this.tipoEntidadeId = tipoEntidadeId;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Boolean getPodeSerAvaliada() {
        return podeSerAvaliada;
    }

    public void setPodeSerAvaliada(Boolean podeSerAvaliada) {
        this.podeSerAvaliada = podeSerAvaliada;
    }

    public Boolean getPodeResponder() {
        return podeResponder;
    }

    public void setPodeResponder(Boolean podeResponder) {
        this.podeResponder = podeResponder;
    }

    public Set<TipoEntidade> getListEntidadeAvaliadora() {
        return listEntidadeAvaliadora;
    }

    public void setListEntidadeAvaliadora(Set<TipoEntidade> listEntidadeAvaliadora) {
        this.listEntidadeAvaliadora = listEntidadeAvaliadora == null ? new LinkedHashSet<>() : listEntidadeAvaliadora;
    }
}
