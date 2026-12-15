import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.DriverManager;
import java.util.HexFormat;
import java.util.UUID;

/** Registra somente o cliente do Avalia; não cria usuários ou senhas de acesso. */
public class ConfigurarClienteOidc {
    public static void main(String[] args) throws Exception {
        Path privateDirectory = Path.of(args[0]).toAbsolutePath();
        String clientName = "avalia-web";
        String secret = null;
        UUID id = null;
        try (var connection = DriverManager.getConnection(
                System.getenv().getOrDefault("AUTH_DB_URL", "jdbc:postgresql://localhost:5432/avalia?connectTimeout=10&socketTimeout=30"),
                System.getenv().getOrDefault("AUTH_DB_USER", "postgres"),
                System.getenv().getOrDefault("AUTH_DB_PASSWORD", "postgres"))) {
            connection.setAutoCommit(false);
            try (var query = connection.prepareStatement("select cliente_id, secret from auth.cliente where nome = ?")) {
                query.setString(1, clientName);
                try (var result = query.executeQuery()) {
                    if (result.next()) {
                        id = result.getObject(1, UUID.class);
                        secret = result.getString(2);
                        if (result.next()) throw new IllegalStateException("Cliente avalia-web duplicado; revise antes de continuar.");
                    }
                }
            }
            if (secret == null || secret.isBlank()) {
                byte[] random = new byte[32];
                new SecureRandom().nextBytes(random);
                secret = HexFormat.of().formatHex(random);
            }
            boolean insert = id == null;
            if (insert) id = UUID.randomUUID();
            String sql = insert
                    ? "insert into auth.cliente (nome,secret,redirecionamento,cliente_url,response_type,cliente_id) values (?,?,?,?,?,?)"
                    : "update auth.cliente set nome=?,secret=?,redirecionamento=?,cliente_url=?,response_type=? where cliente_id=?";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, clientName);
                statement.setString(2, secret);
                statement.setString(3, "http://localhost:8080/oidcclient/redirect/avalia");
                statement.setString(4, "http://localhost:8080/avalia/");
                statement.setString(5, "CODE");
                statement.setObject(6, id);
                statement.executeUpdate();
            }
            // A credencial fica fora do repositório e nunca é impressa.
            Files.createDirectories(privateDirectory);
            String escapedSecret = secret.replace("&", "&amp;").replace("\"", "&quot;")
                    .replace("<", "&lt;").replace(">", "&gt;").replace("'", "&apos;");
            Files.writeString(privateDirectory.resolve("auth-client.xml"),
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<server>\n"
                    + "    <variable name=\"oidc.client.secret\" value=\"" + escapedSecret + "\"/>\n</server>\n");
            connection.commit();
        }
        System.out.println("Cliente avalia-web configurado para HTTP; credencial salva no diretório privado.");
    }
}
