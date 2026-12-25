package br.com.avalia.modelo.avaliacao;

import br.com.avalia.modelo.Model;
import br.com.avalia.modelo.academico.Servidor;
import br.com.avalia.modelo.academico.Turma;
import br.com.feliva.auth.models.AuthUser;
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
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

@Entity
@Table(name = "participacao", schema = "avaliacao")
public class Participacao extends Model<UUID> {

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
    @Column(name = "participacao_id", nullable = false)
    private UUID participacaoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auth_user_id", referencedColumnName = "auth_user_id")
    private AuthUser authUser;

    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "registrada_em", nullable = false)
    private OffsetDateTime registradaEm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instrumento_avaliativo_id", referencedColumnName = "instrumento_avaliativo_id", nullable = false, foreignKey = @ForeignKey(name = "fkrqhg0qukej2udicgpn48vh0i3"))
    private InstrumentoAvaliativo instrumentoAvaliativo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resposta_instrumento_id", referencedColumnName = "resposta_instrumento_id", foreignKey = @ForeignKey(name = "participacao_resposta_instrumento_fk"))
    private RespostaInstrumento respostaInstrumento;

    public Participacao() {
    }

    public Participacao(AuthUser authUser, InstrumentoAvaliativo instrumentoAvaliativo,RespostaInstrumento respostaInstrumento) {
        this.authUser = authUser;
        this.instrumentoAvaliativo = instrumentoAvaliativo;
        if (respostaInstrumento != null) {
            this.turma = respostaInstrumento.getTurma();
            this.servidor = respostaInstrumento.getServidor();
            if (!instrumentoAvaliativo.getAnonimo()) {
                this.respostaInstrumento = respostaInstrumento;
            }
        }
        this.registradaEm = OffsetDateTime.now();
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
        return participacaoId;
    }

    public UUID getParticipacaoId() {
        return participacaoId;
    }

    public void setParticipacaoId(UUID participacaoId) {
        this.participacaoId = participacaoId;
    }

    public AuthUser getAuthUser() {
        return authUser;
    }

    public void setAuthUser(AuthUser authUser) {
        this.authUser = authUser;
    }

    public OffsetDateTime getRegistradaEm() {
        return registradaEm;
    }

    public void setRegistradaEm(OffsetDateTime registradaEm) {
        this.registradaEm = registradaEm;
    }

    public InstrumentoAvaliativo getInstrumentoAvaliativo() {
        return instrumentoAvaliativo;
    }

    public void setInstrumentoAvaliativo(InstrumentoAvaliativo instrumentoAvaliativo) {
        this.instrumentoAvaliativo = instrumentoAvaliativo;
    }

    public RespostaInstrumento getRespostaInstrumento() {
        return respostaInstrumento;
    }

    public void setRespostaInstrumento(RespostaInstrumento respostaInstrumento) {
        this.respostaInstrumento = respostaInstrumento;
    }

}
