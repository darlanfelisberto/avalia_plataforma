package br.com.avalia.modelo.academico;

import br.com.avalia.modelo.Model;
import br.com.feliva.auth.models.Pessoa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDateTime;
import org.hibernate.annotations.DynamicInsert;

@Entity
@Table(name = "pessoa", schema = "sig")
@DynamicInsert
public class PessoaSig extends Model<Integer> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "id_pessoa", nullable = false)
    private Integer idPessoa;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false, unique = true, updatable = false)
    private Pessoa pessoa;

    @Column(name = "cpf_provisorio", nullable = false)
    private boolean cpfProvisorio;

    @Column(name = "nascimento_provisorio", nullable = false)
    private boolean nascimentoProvisorio;

    @Column(name = "nome_social", length = 200)
    private String nomeSocial;

    @Column(name = "email", length = 200)
    private String email;

    @Column(name = "telefone", length = 30)
    private String telefone;

    @Column(name = "celular", length = 30)
    private String celular;

    @Column(name = "data_cadastro")
    private LocalDateTime dataCadastro;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    public PessoaSig() {
    }

    @Override
    public Integer getId() {
        return idPessoa;
    }

    public Integer getIdPessoa() {
        return idPessoa;
    }

    public void setIdPessoa(Integer idPessoa) {
        this.idPessoa = idPessoa;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public void setPessoa(Pessoa pessoa) {
        this.pessoa = pessoa;
    }

    public boolean isCpfProvisorio() {
        return cpfProvisorio;
    }

    public boolean isNascimentoProvisorio() {
        return nascimentoProvisorio;
    }

    public String getNomeSocial() {
        return nomeSocial;
    }

    public void setNomeSocial(String nomeSocial) {
        this.nomeSocial = nomeSocial;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public String getCelular() {
        return celular;
    }

    public void setCelular(String celular) {
        this.celular = celular;
    }

    public LocalDateTime getDataCadastro() {
        return dataCadastro;
    }

    public void setDataCadastro(LocalDateTime dataCadastro) {
        this.dataCadastro = dataCadastro;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(LocalDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

}
