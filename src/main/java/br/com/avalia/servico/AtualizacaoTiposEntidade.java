package br.com.avalia.servico;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.CronTrigger;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;

import java.sql.SQLException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.Future;
import java.util.logging.Logger;
import javax.sql.DataSource;

@ApplicationScoped
public class AtualizacaoTiposEntidade {
    private static final Logger LOG = Logger.getLogger(AtualizacaoTiposEntidade.class.getName());
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final String CRON = "0 3 * * *";

    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService executor;

    @Resource(lookup = "jdbc/avaliaSync")
    private DataSource avalia;

    private Future<?> tarefa;

    void agendar(@Observes @Initialized(ApplicationScoped.class) Object evento) {
        var gatilho = new CronTrigger(CRON, FUSO);
        tarefa = executor.schedule(this::atualizar, gatilho);
        LOG.info("Próxima atualização de avaliacao.mv_pessoa_tipos_entidade em " + gatilho.getNextRunTime(null, ZonedDateTime.now(FUSO)));
    }

    private void atualizar() {
        try (
            var conexao = avalia.getConnection();
            var comando = conexao.createStatement()
        ){
            comando.execute("REFRESH MATERIALIZED VIEW CONCURRENTLY avaliacao.mv_pessoa_tipos_entidade");
            LOG.info("Atualização de avaliacao.mv_pessoa_tipos_entidade concluída.");
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            String codigo = e instanceof SQLException sql ? sql.getSQLState() : e.getClass().getSimpleName();
            LOG.severe("Falha ao atualizar avaliacao.mv_pessoa_tipos_entidade (" + codigo + ").");
        }
    }

    @PreDestroy
    void cancelar() {
        if (tarefa != null)
            tarefa.cancel(false);
    }
}
