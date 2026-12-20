package br.com.avalia.bean.avaliacao;

import br.com.avalia.dao.avaliacao.AvaliacaoDAO;
import br.com.avalia.modelo.avaliacao.InstrumentoAvaliativo;
import br.com.avalia.modelo.avaliacao.InstrumentoSessao;
import br.com.avalia.modelo.avaliacao.ItemResposta;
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
    private UUID id;
    private AvaliacaoDAO.Avaliacao avaliacao;
    private List<ItemResposta> itens;
    private List<InstrumentoSessao> sessoes;
    private Map<InstrumentoSessao, List<ItemResposta>> porSessao;

    public String carregar() {
//        avaliacao = dao.abrir(id);
        if (avaliacao == null) {
            Messages.addGlobalWarn("Esta avaliação está indisponível para sua conta.");
            return LISTA;
        }
        itens = dao.montarFormulario(avaliacao);
        porSessao = new LinkedHashMap<>();
        for (var item : itens) {
            var sessao = item.getVinculo().getInstrumentoSessao();
            porSessao.computeIfAbsent(sessao, chave -> new ArrayList<>()).add(item);
        }
        sessoes = new ArrayList<>(porSessao.keySet());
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
