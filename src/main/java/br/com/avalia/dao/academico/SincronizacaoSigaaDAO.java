package br.com.avalia.dao.academico;

import jakarta.annotation.Resource;
import jakarta.enterprise.context.RequestScoped;
import java.util.concurrent.Callable;
import javax.sql.DataSource;

@RequestScoped
public class SincronizacaoSigaaDAO {
    @Resource(lookup = "jdbc/sigDS")
    private DataSource sig;

    @Resource(lookup = "jdbc/avaliaSync")
    private DataSource avalia;

    public Callable<Integer> preparar(int ano, Integer periodo, boolean estrutura, boolean turmas) {
        // A tarefa assíncrona não retém o DAO nem os demais objetos da requisição Faces.
        DataSource fonte = sig;
        DataSource local = avalia;
        return () -> {
            try (var origem = fonte.getConnection(); var destino = local.getConnection()) {
                return new CargaSigaa(origem, destino).executar(ano, periodo, estrutura, turmas);
            }
        };
    }
}
