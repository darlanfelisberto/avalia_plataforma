package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.Model;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "conjunto_opcao", schema = "avaliacao", uniqueConstraints = {
        @UniqueConstraint(name = "conjunto_opcao_nome_key", columnNames = {"nome"})
    })
public class ConjuntoOpcao extends Model<UUID> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "conjunto_opcao_id", nullable = false)
    private UUID conjuntoOpcaoId;

    @Column(name = "nome", nullable = false, length = 100)
    private String nome;

    @Column(name = "exclusivo")
    private Boolean exclusivo;

    @OneToMany(mappedBy = "conjuntoOpcao", fetch = FetchType.LAZY)
    @OrderBy("ordem ASC")
    private List<OpcaoQuestao> listOpcaoQuestao = new ArrayList<>();

    public ConjuntoOpcao() {
    }

    @Override
    public UUID getId() {
        return conjuntoOpcaoId;
    }

    public UUID getConjuntoOpcaoId() {
        return conjuntoOpcaoId;
    }

    public void setConjuntoOpcaoId(UUID conjuntoOpcaoId) {
        this.conjuntoOpcaoId = conjuntoOpcaoId;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Boolean getExclusivo() {
        return exclusivo;
    }

    public void setExclusivo(Boolean exclusivo) {
        this.exclusivo = exclusivo;
    }

    public List<OpcaoQuestao> getListOpcaoQuestao() {
        return listOpcaoQuestao;
    }

    public void setListOpcaoQuestao(List<OpcaoQuestao> listOpcaoQuestao) {
        this.listOpcaoQuestao = listOpcaoQuestao;
    }

}
