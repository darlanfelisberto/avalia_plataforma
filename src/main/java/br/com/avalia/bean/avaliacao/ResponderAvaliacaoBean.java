package br.com.avalia.bean.avaliacao;

import br.com.avalia.bean.UsuarioBean;
import br.com.avalia.dao.avaliacao.AvaliacaoDAO;
import br.com.avalia.dao.avaliacao.InstrumentoAvaliativoDAO;
import br.com.avalia.dao.avaliacao.ParticipacaoDAO;
import br.com.avalia.dao.avaliacao.RespostaQuestaoDAO;
import br.com.avalia.modelo.avaliacao.*;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.omnifaces.util.Messages;

import java.io.Serial;
import java.io.Serializable;
import java.util.*;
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
    @Inject
    private UsuarioBean usuarioBean;
    @Inject
    private ParticipacaoDAO participacaoDAO;
    @Inject
    private RespostaQuestaoDAO respostaQuestaoDAO;

    private UUID id;
    private AvaliacaoDAO.Avaliacao avaliacao;
    private List<ItemResposta> itens;
    private List<InstrumentoSessao> sessoes;
    private Map<InstrumentoSessao, List<ItemResposta>> porSessao;

    private InstrumentoAvaliativo instrumento;
    private RespostaInstrumento  resposta;
    private Participacao participacao;

    private Map<UUID,RespostaQuestao> listRespostaQuestao;

    public String carregar() {
        this.instrumento = this.instrumentoAvaliativoDAO.findInstrumentosById(this.id);
//        avaliacao = dao.abrir(id);

        this.participacao = this.participacaoDAO.findByUserAndInstrimento(usuarioBean.getUserLogado(),this.instrumento);
        if(!this.instrumento.getPermiteEdicao()){
            Messages.addGlobalInfo("Este questionario não permite edição da resposta!");
            return LISTA;
        }

        if(this.instrumento.getAnonimo()){
            Messages.addGlobalInfo("Este questionario é anonimo, após a finalização não sera possivel recuperar suas respostas nem continiar a responder mais tarde");
        }

        if(this.participacao == null){
            this.resposta = new RespostaInstrumento(this.instrumento);
            this.participacao = new Participacao(usuarioBean.getUserLogado(),this.instrumento,this.resposta);
            this.listRespostaQuestao = new HashMap<>();
//            this.participacaoDAO.salvar(this.participacao);
        }else{
            this.resposta = this.participacao.getRespostaInstrumento();
            this.listRespostaQuestao = this.respostaQuestaoDAO.listRespostaQuestao(this.resposta);
        }

        return null;
    }

    public String enviar() {
        try {
            dao.enviar(avaliacao, itens);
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
    public InstrumentoAvaliativo getInstrumento() { return avaliacao == null ? null : avaliacao.instrumento(); }
    public List<InstrumentoSessao> getSessoes() { return sessoes; }
    public Map<InstrumentoSessao, List<ItemResposta>> getPorSessao() { return porSessao; }
}
