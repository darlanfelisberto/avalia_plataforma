package br.com.avalia.servico;

import br.com.avalia.dao.academico.SincronizacaoSigaaDAO;
import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Future;
import java.util.logging.Logger;

@ApplicationScoped
public class SincronizacaoSigaaService {
    private static final Logger LOG = Logger.getLogger(SincronizacaoSigaaService.class.getName());

    @Resource(lookup = "java:comp/DefaultManagedExecutorService")
    private ManagedExecutorService executor;
    @Inject private SincronizacaoSigaaDAO dao;

    private Future<?> tarefa;
    private volatile String resultado = "Nenhuma sincronização executada desde a inicialização do servidor.";

    public boolean configurado() {
        return List.of("SIGAA_DB_HOST", "SIGAA_DB_NAME", "SIGAA_DB_USER", "SIGAA_DB_PASSWORD").stream()
                .map(System::getenv).allMatch(valor -> valor != null && !valor.isBlank());
    }

    public synchronized boolean executando() {
        return tarefa != null && !tarefa.isDone();
    }

    public synchronized String estado() {
        return executando() ? "Sincronização em andamento…" : resultado;
    }

    public synchronized void iniciar(int ano, Integer periodo, boolean estrutura, boolean turmas) {
        if (!configurado()) throw new IllegalStateException("Configure a conexão do SIGAA no Liberty.");
        if (executando()) throw new IllegalStateException("Já existe uma sincronização em andamento.");
        if (!estrutura && !turmas) throw new IllegalArgumentException("Selecione ao menos uma etapa.");
        var carga = dao.preparar(ano, periodo, estrutura, turmas);
        tarefa = executor.submit(() -> {
            try {
                int total = carga.call();
                resultado = "Sincronização concluída. " + total + " registros processados.";
                LOG.info(resultado);
            } catch (Exception e) {
                String codigo = e instanceof SQLException sql ? sql.getSQLState() : null;
                resultado = switch (String.valueOf(codigo)) {
                    case "55P03" -> "Outra sincronização está em andamento no banco.";
                    case "02000" -> "Importação cancelada. Uma tabela essencial do SIG está vazia.";
                    default -> "Falha na sincronização. Confira a conexão e o log do Liberty.";
                };
                // Mensagens de erro do JDBC podem incluir dados pessoais do lote.
                String etapa = e.getMessage() != null && e.getMessage().matches("Carga de sig\\.[a-z_]+")
                        ? e.getMessage() : "Sincronização SIGAA";
                LOG.severe(etapa + " falhou (" + e.getClass().getSimpleName() + ", SQLState " + codigo + ").");
            }
        });
    }
}
