package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.academico.PessoaSig;
import br.com.avalia.modelo.Model;
import jakarta.persistence.*;

import java.io.Serial;
import java.time.OffsetDateTime;
import java.util.*;

import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

@Entity
@Table(name = "instrumento_avaliativo", schema = "avaliacao")
public class InstrumentoAvaliativo extends Model<UUID> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "instrumento_avaliativo_id", nullable = false)
    private UUID instrumentoAvaliativoId;

    @Column(name = "anonimo", nullable = false)
    private Boolean anonimo;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @Column(name = "ciclo_referencia", nullable = false, length = 20)
    private String cicloReferencia;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "consolidado_em")
    private OffsetDateTime consolidadoEm;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "criado_em", nullable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "criado_por", length = 60)
    private String criadoPor;

    @Column(name = "descricao", columnDefinition = "text")
    private String descricao;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "fim_aplicacao", nullable = false)
    private OffsetDateTime fimAplicacao;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "inicio_aplicacao", nullable = false)
    private OffsetDateTime inicioAplicacao;

    @Column(name = "permite_edicao", nullable = false)
    private Boolean permiteEdicao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "status", referencedColumnName = "codigo", nullable = false,
            foreignKey = @ForeignKey(name = "fk_instrumento_avaliativo_status"))
    private Status status;

    @Column(name = "titulo", nullable = false, length = 200)
    private String titulo;

    @ManyToMany
    @JoinTable(
            name = "instrumento_tipo_entidade_avaliada",
            schema = "avaliacao",
            joinColumns = { @JoinColumn(name = "instrumento_avaliativo_id") },
            inverseJoinColumns = { @JoinColumn(name = "tipo_entidade_id") }
    )
    private Set<TipoEntidade> listTiposEntidadeAvaliada = new LinkedHashSet<>();

    @OneToMany(mappedBy = "instrumentoAvaliativo", fetch = FetchType.LAZY)
    @OrderBy("ordem ASC, titulo ASC")
    private List<InstrumentoSessao> listInstrumentoSessao = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pessoa", referencedColumnName = "id_pessoa", foreignKey = @ForeignKey(name = "fk_instrumento_avaliativo_criado_por_pessoa"))
    private PessoaSig pessoa;

    public InstrumentoAvaliativo() {
    }

    @Override
    public UUID getId() {
        return instrumentoAvaliativoId;
    }

    public UUID getInstrumentoAvaliativoId() {
        return instrumentoAvaliativoId;
    }

    public void setInstrumentoAvaliativoId(UUID instrumentoAvaliativoId) {
        this.instrumentoAvaliativoId = instrumentoAvaliativoId;
    }

    public Boolean getAnonimo() {
        return anonimo;
    }

    public void setAnonimo(Boolean anonimo) {
        this.anonimo = anonimo;
    }

    public OffsetDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(OffsetDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    public String getCicloReferencia() {
        return cicloReferencia;
    }

    public void setCicloReferencia(String cicloReferencia) {
        this.cicloReferencia = cicloReferencia;
    }

    public OffsetDateTime getConsolidadoEm() {
        return consolidadoEm;
    }

    public void setConsolidadoEm(OffsetDateTime consolidadoEm) {
        this.consolidadoEm = consolidadoEm;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(OffsetDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }

    public String getCriadoPor() {
        return criadoPor;
    }

    public void setCriadoPor(String criadoPor) {
        this.criadoPor = criadoPor;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public OffsetDateTime getFimAplicacao() {
        return fimAplicacao;
    }

    public void setFimAplicacao(OffsetDateTime fimAplicacao) {
        this.fimAplicacao = fimAplicacao;
    }

    public OffsetDateTime getInicioAplicacao() {
        return inicioAplicacao;
    }

    public void setInicioAplicacao(OffsetDateTime inicioAplicacao) {
        this.inicioAplicacao = inicioAplicacao;
    }

    public Boolean getPermiteEdicao() {
        return permiteEdicao;
    }

    public void setPermiteEdicao(Boolean permiteEdicao) {
        this.permiteEdicao = permiteEdicao;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public Set<TipoEntidade> getTiposEntidadeAvaliada() {
        return this.listTiposEntidadeAvaliada;
    }

    public void setTiposEntidadeAvaliada(Set<TipoEntidade> tiposEntidadeAvaliada) {
        this.listTiposEntidadeAvaliada = tiposEntidadeAvaliada;
    }

    public List<InstrumentoSessao> getListInstrumentoSessao() {
        return listInstrumentoSessao;
    }

    public void setListInstrumentoSessao(List<InstrumentoSessao> listInstrumentoSessao) {
        this.listInstrumentoSessao = listInstrumentoSessao;
    }

    public PessoaSig getPessoa() {
        return pessoa;
    }

    public void setPessoa(PessoaSig pessoa) {
        this.pessoa = pessoa;
    }

}
