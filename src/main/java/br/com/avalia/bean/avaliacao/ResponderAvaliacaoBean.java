package br.com.avalia.bean.avaliacao;

import br.com.avalia.bean.UsuarioBean;
import br.com.avalia.dao.avaliacao.AvaliacaoDAO;
import br.com.avalia.dao.avaliacao.InstrumentoAvaliativoDAO;
import br.com.avalia.dao.avaliacao.RespostaQuestaoDAO;
import br.com.avalia.modelo.avaliacao.*;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.omnifaces.util.Messages;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named
@ViewScoped
public class ResponderAvaliacaoBean implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(ResponderAvaliacaoBean.class.getName());
    private static final String LISTA = "/avaliacoes?faces-redirect=true";

    @Inject private AvaliacaoDAO dao;
    @Inject private InstrumentoAvaliativoDAO instrumentoAvaliativoDAO;
    @Inject private UsuarioBean usuarioBean;
    @Inject private RespostaQuestaoDAO respostaQuestaoDAO;

    private UUID id;
    private InstrumentoAvaliativo instrumento;
    private RespostaInstrumento resposta;
    private Participacao participacao;

    public String carregar() {
        var disponivel = id == null ? null : dao.disponivel(usuarioBean.getUserLogado(), id);
        if (disponivel == null) {
            Messages.addGlobalWarn("Esta avaliação já foi enviada ou está indisponível.");
            return LISTA;
        }
        instrumento = instrumentoAvaliativoDAO.findInstrumentosById(id);
        participacao = disponivel.participacao();
        if (participacao == null || participacao.getRespostaInstrumento() == null) {
            this.resposta = new RespostaInstrumento(instrumento);
        } else {
            resposta = participacao.getRespostaInstrumento();
            resposta.getRespostas().putAll(respostaQuestaoDAO.listRespostaQuestao(resposta));
        }
        resposta.prepararRespostas(instrumento);
        return null;
    }

    public String enviar() {
        try {
            dao.enviar(usuarioBean.getUserLogado(), instrumento, participacao, resposta);
            Messages.addFlashGlobalInfo("Respostas enviadas com sucesso.");
            return LISTA;
        } catch (IllegalArgumentException e) {
            Messages.addGlobalWarn(e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Erro ao gravar avaliação.", e);
            Messages.addGlobalError("Não foi possível enviar as respostas. Tente novamente.");
        }
        return null;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public InstrumentoAvaliativo getInstrumento() { return instrumento; }
    public RespostaInstrumento getResposta() { return resposta; }
}
