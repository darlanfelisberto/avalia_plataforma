package br.com.avalia.bean.avaliacao;

import br.com.avalia.dao.avaliacao.AvaliacaoDAO;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.time.ZoneId;
import java.util.List;

@Named
@RequestScoped
public class AvaliacoesBean {
    private static final ZoneId FUSO_HORARIO = ZoneId.of("America/Sao_Paulo");
    @Inject private AvaliacaoDAO dao;
    private List<AvaliacaoDAO.Avaliacao> disponiveis;

    @PostConstruct
    public void inicializar() {
        disponiveis = dao.disponiveis();
    }

    public List<AvaliacaoDAO.Avaliacao> getDisponiveis() { return disponiveis; }
    public ZoneId getFusoHorario() { return FUSO_HORARIO; }
}
