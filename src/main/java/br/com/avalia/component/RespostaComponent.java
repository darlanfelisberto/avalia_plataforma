package br.com.avalia.component;

import br.com.avalia.modelo.avaliacao.OpcaoQuestao;
import br.com.avalia.modelo.avaliacao.RespostaQuestao;
import jakarta.faces.component.FacesComponent;
import jakarta.faces.component.UINamingContainer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@FacesComponent("avalia.Resposta")
public class RespostaComponent extends UINamingContainer {

    @SuppressWarnings("unchecked")
    private List<RespostaQuestao> linhas() {
        return (List<RespostaQuestao>) getAttributes().get("value");
    }

    public Set<OpcaoQuestao> getEscolhas() {
        var escolhas = new LinkedHashSet<OpcaoQuestao>();
        for (var linha : linhas()) {
            if (linha.getOpcaoQuestao() != null) escolhas.add(linha.getOpcaoQuestao());
        }
        return escolhas;
    }

    public void setEscolhas(Set<OpcaoQuestao> escolhas) {
        var linhas = linhas();
        var primeira = linhas.getFirst();
        linhas.clear();
        for (var opcao : escolhas) {
            var linha = new RespostaQuestao();
            linha.setQuestao(primeira.getQuestao());
            linha.setRespostaInstrumento(primeira.getRespostaInstrumento());
            linha.setOpcaoQuestao(opcao);
            linhas.add(linha);
        }
        // Mantém o vínculo da questão opcional mesmo quando o usuário desmarca tudo.
        if (linhas.isEmpty()) {
            primeira.setOpcaoQuestao(null);
            linhas.add(primeira);
        }
    }
}
