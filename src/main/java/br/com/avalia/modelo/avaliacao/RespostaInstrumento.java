package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.Model;
import br.com.avalia.modelo.academico.Servidor;
import br.com.avalia.modelo.academico.Turma;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDate;
import jakarta.persistence.Transient;
import java.util.UUID;

@Entity
@Table(name = "resposta_instrumento", schema = "avaliacao")
public class RespostaInstrumento extends Model<UUID> {

    @Serial
    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_turma")
    private Turma turma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_servidor")
    private Servidor servidor;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "resposta_instrumento_id", nullable = false)
    private UUID respostaInstrumentoId;

    @Column(name = "data_envio")
    private LocalDate dataEnvio;

    @Column(name = "status", nullable = false, length = 12)
    private String status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instrumento_avaliativo_id", referencedColumnName = "instrumento_avaliativo_id", nullable = false, foreignKey = @ForeignKey(name = "fkqxn7fslsi73nfv2sfd8ne9e0k"))
    private InstrumentoAvaliativo instrumentoAvaliativo;

    @Transient
    private final ListMultimap<UUID, RespostaQuestao> respostas = ArrayListMultimap.create();

    public RespostaInstrumento() {
    }

    public RespostaInstrumento(InstrumentoAvaliativo instrumentoAvaliativo) {
        this.instrumentoAvaliativo = instrumentoAvaliativo;
    }

    public ListMultimap<UUID, RespostaQuestao> getRespostas() {
        return respostas;
    }

    public void prepararRespostas(InstrumentoAvaliativo instrumento) {
        for (var sessao : instrumento.getListInstrumentoSessao()) {
            for (var vinculo : sessao.getListSessaoQuestao()) {
                var questao = vinculo.getQuestao();
                var linhas = respostas.get(questao.getId());
                if (linhas.isEmpty()) {
                    linhas.add(new RespostaQuestao());
                }
                for (var linha : linhas) {
                    linha.setQuestao(questao);
                    linha.setRespostaInstrumento(this);
                }
            }
        }
    }

    public Turma getTurma() {
        return turma;
    }

    public void setTurma(Turma turma) {
        this.turma = turma;
    }

    public Servidor getServidor() {
        return servidor;
    }

    public void setServidor(Servidor servidor) {
        this.servidor = servidor;
    }

    @Override
    public UUID getId() {
        return respostaInstrumentoId;
    }

    public UUID getRespostaInstrumentoId() {
        return respostaInstrumentoId;
    }

    public void setRespostaInstrumentoId(UUID respostaInstrumentoId) {
        this.respostaInstrumentoId = respostaInstrumentoId;
    }

    public LocalDate getDataEnvio() {
        return dataEnvio;
    }

    public void setDataEnvio(LocalDate dataEnvio) {
        this.dataEnvio = dataEnvio;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public InstrumentoAvaliativo getInstrumentoAvaliativo() {
        return instrumentoAvaliativo;
    }

    public void setInstrumentoAvaliativo(InstrumentoAvaliativo instrumentoAvaliativo) {
        this.instrumentoAvaliativo = instrumentoAvaliativo;
    }

}
