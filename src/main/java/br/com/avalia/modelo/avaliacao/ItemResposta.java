package br.com.avalia.modelo.avaliacao;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ItemResposta implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private final SessaoQuestao vinculo;
    private final List<OpcaoQuestao> opcoes;
    private String texto;
    private OpcaoQuestao escolha;
    private Set<OpcaoQuestao> escolhas;

    public ItemResposta(SessaoQuestao vinculo, List<OpcaoQuestao> opcoes) {
        this.vinculo = vinculo;
        this.opcoes = opcoes;
        escolhas = new LinkedHashSet<>();
    }

    public SessaoQuestao getVinculo() { return vinculo; }
    public List<OpcaoQuestao> getOpcoes() { return opcoes; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
    public OpcaoQuestao getEscolha() { return escolha; }
    public void setEscolha(OpcaoQuestao escolha) { this.escolha = escolha; }
    public Set<OpcaoQuestao> getEscolhas() { return escolhas; }
    public void setEscolhas(Set<OpcaoQuestao> escolhas) {
        this.escolhas = escolhas == null ? new LinkedHashSet<>() : escolhas;
    }
}
