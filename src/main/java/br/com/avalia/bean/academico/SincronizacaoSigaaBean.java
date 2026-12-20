package br.com.avalia.bean.academico;

import br.com.avalia.bean.UsuarioBean;
import br.com.avalia.servico.SincronizacaoSigaaService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.time.Year;
import org.omnifaces.util.Messages;

@Named
@RequestScoped
public class SincronizacaoSigaaBean {
    @Inject private SincronizacaoSigaaService servico;
    @Inject private UsuarioBean usuario;

    private Integer ano;
    private Integer periodo;
    private boolean estrutura;
    private boolean turmas;
    private boolean configurado;
    private boolean executando;
    private String estado;

    @PostConstruct
    public void iniciar() {
        ano = Year.now().getValue();
        estrutura = true;
        turmas = true;
        configurado = servico.configurado();
        atualizar();
    }

    public void sincronizar() {
        if (!usuario.isAdministrador()) throw new SecurityException();
        try {
            servico.iniciar(ano, periodo, estrutura, turmas);
            Messages.addGlobalInfo("Sincronização iniciada.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            Messages.addGlobalError(e.getMessage());
        }
        atualizar();
    }

    public void atualizar() {
        executando = servico.executando();
        estado = servico.estado();
    }

    public Integer getAno() { return ano; }
    public void setAno(Integer ano) { this.ano = ano; }
    public Integer getPeriodo() { return periodo; }
    public void setPeriodo(Integer periodo) { this.periodo = periodo; }
    public boolean isEstrutura() { return estrutura; }
    public void setEstrutura(boolean estrutura) { this.estrutura = estrutura; }
    public boolean isTurmas() { return turmas; }
    public void setTurmas(boolean turmas) { this.turmas = turmas; }
    public boolean isConfigurado() { return configurado; }
    public boolean isExecutando() { return executando; }
    public String getEstado() { return estado; }
}
