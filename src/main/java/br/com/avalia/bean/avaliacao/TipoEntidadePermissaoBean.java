package br.com.avalia.bean.avaliacao;

import br.com.avalia.dao.avaliacao.InstrumentoCadastroDAO;
import br.com.avalia.dao.avaliacao.TipoEntidadeDAO;
import br.com.avalia.modelo.avaliacao.TipoEntidade;
import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.omnifaces.util.Messages;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Set;

@Named
@ViewScoped
public class TipoEntidadePermissaoBean implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    @Inject private InstrumentoCadastroDAO cadastro;

    @Inject private TipoEntidadeDAO tipoEntidadeDAO;

    private List<TipoEntidade> listRespondentes;
    private List<TipoEntidade> listAvaliaveis;
    private TipoEntidade tipoEntidade;
    private Set<TipoEntidade> originais;
    private Set<TipoEntidade> selecionados;

    @PostConstruct
    public void inicializar() {
        this.listAvaliaveis = tipoEntidadeDAO.podeSerAvaliado();
        this.listRespondentes = tipoEntidadeDAO.podeResponder();

        if(!this.listAvaliaveis.isEmpty()) {
            this.tipoEntidade = this.listAvaliaveis.get(0);
        }
    }

    public void salvar() {
        try {
            tipoEntidadeDAO.atualizarAvaliadores(tipoEntidade);
            Messages.addGlobalInfo("Permissões salvas.");
        } catch (IllegalArgumentException e) {
            Messages.addGlobalWarn(e.getMessage());
        }
    }

    public InstrumentoCadastroDAO getCadastro() {
        return cadastro;
    }

    public void setCadastro(InstrumentoCadastroDAO cadastro) {
        this.cadastro = cadastro;
    }

    public TipoEntidadeDAO getTipoEntidadeDAO() {
        return tipoEntidadeDAO;
    }

    public void setTipoEntidadeDAO(TipoEntidadeDAO tipoEntidadeDAO) {
        this.tipoEntidadeDAO = tipoEntidadeDAO;
    }

    public List<TipoEntidade> getListRespondentes() {
        return listRespondentes;
    }

    public void setListRespondentes(List<TipoEntidade> listRespondentes) {
        this.listRespondentes = listRespondentes;
    }

    public List<TipoEntidade> getListAvaliaveis() {
        return listAvaliaveis;
    }

    public void setListAvaliaveis(List<TipoEntidade> listAvaliaveis) {
        this.listAvaliaveis = listAvaliaveis;
    }

    public TipoEntidade getTipoEntidade() {
        return tipoEntidade;
    }

    public void setTipoEntidade(TipoEntidade tipoEntidade) {
        this.tipoEntidade = tipoEntidade;
    }

    public Set<TipoEntidade> getOriginais() {
        return originais;
    }

    public void setOriginais(Set<TipoEntidade> originais) {
        this.originais = originais;
    }

    public Set<TipoEntidade> getSelecionados() {
        return selecionados;
    }

    public void setSelecionados(Set<TipoEntidade> selecionados) {
        this.selecionados = selecionados;
    }
}
