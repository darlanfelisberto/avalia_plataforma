package br.com.avalia.modelo.academico;

import br.com.avalia.modelo.Model;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDateTime;

@Entity
@Table(name = "unidade", schema = "sig")
public class Unidade extends Model<Integer> {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    private Integer id;

    @Column(columnDefinition = "text")
    private String codigo;

    @Column(nullable = false, columnDefinition = "text")
    private String nome;

    @Column(columnDefinition = "text")
    private String sigla;

    @Column(nullable = false, columnDefinition = "text")
    private String path;

    @Column(name = "id_pai")
    private Integer idPai;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    @Override
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getSigla() { return sigla; }
    public void setSigla(String sigla) { this.sigla = sigla; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public Integer getIdPai() { return idPai; }
    public void setIdPai(Integer idPai) { this.idPai = idPai; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(LocalDateTime atualizadoEm) { this.atualizadoEm = atualizadoEm; }
}
