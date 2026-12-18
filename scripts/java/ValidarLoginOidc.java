import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Testa o fluxo real do Liberty com usuário temporário removido em finally. */
public class ValidarLoginOidc {
    static final String BASE = "http://localhost:8080/avalia";
    static final CookieManager COOKIES = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    static final HttpClient HTTP = HttpClient.newBuilder().cookieHandler(COOKIES)
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();

    static HttpResponse<String> get(String uri) throws Exception {
        if (!uri.startsWith("http://localhost:8080/")) throw new AssertionError("Redirecionamento fora do HTTP local.");
        return HTTP.send(HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(15))
                .header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }

    public static void main(String[] args) throws Exception {
        UUID userId = UUID.randomUUID();
        String username = "oidcteste" + userId.toString().replace("-", "").substring(0, 12);
        String password = UUID.randomUUID().toString();
        byte[] salt = new byte[16];
        new java.security.SecureRandom().nextBytes(salt);
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(
                new PBEKeySpec(password.toCharArray(), salt, 27500, 512)).getEncoded();
        try (Connection db = DriverManager.getConnection(
                System.getenv().getOrDefault("AUTH_DB_URL", "jdbc:postgresql://localhost:5432/avalia?connectTimeout=10&socketTimeout=30"),
                System.getenv().getOrDefault("AUTH_DB_USER", "postgres"),
                System.getenv().getOrDefault("AUTH_DB_PASSWORD", "postgres"))) {
            try {
                try (var insert = db.prepareStatement("insert into auth.auth_user (auth_user_id,username,email,password,salt,inativo,externo) values (?,?,?,?,?,false,0)")) {
                    insert.setObject(1, userId); insert.setString(2, username); insert.setString(3, username+"@example.invalid");
                    insert.setString(4, Base64.getEncoder().encodeToString(hash));
                    insert.setString(5, Base64.getEncoder().encodeToString(salt)); insert.executeUpdate();
                }
                var protectedPage = get(BASE + "/avaliacoes.xhtml");
                require(protectedPage.statusCode() == 302, "A página anônima deve iniciar OIDC: HTTP " + protectedPage.statusCode());
                String authorization = protectedPage.headers().firstValue("location").orElseThrow();
                require(authorization.contains("code_challenge_method=S256"), "PKCE S256 ausente.");
                var login = get(authorization);
                require(login.statusCode() == 200, "Tela de login: HTTP " + login.statusCode());
                require(!login.body().contains("/web/"), "Tela de login referencia o contexto /web.");
                var assets = Pattern.compile("(?:src|href)=\"([^\"]*auth-ui/[^\"]+\\.(?:js|css))\"").matcher(login.body());
                int assetCount = 0;
                while (assets.find()) {
                    String asset = assets.group(1);
                    var resource = get(URI.create(BASE).resolve(asset).toString());
                    require(resource.statusCode() == 200, "Recurso de login indisponível: " + asset);
                    assetCount++;
                }
                require(assetCount >= 4, "Scripts e CSS do login ausentes.");
                var flowCookie = COOKIES.getCookieStore().getCookies().stream()
                        .filter(c -> c.getName().equals("oidc_fluxo_sid")).findFirst().orElseThrow();
                require(!flowCookie.getSecure() && flowCookie.isHttpOnly(), "Cookie do fluxo incompatível com HTTP.");
                var credentials = HTTP.send(HttpRequest.newBuilder(URI.create(BASE + "/auth/realms/avalia-web/fluxoAuth"))
                        .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\""+username+"\",\"password\":\""+password+"\",\"tipo\":0}"))
                        .build(), HttpResponse.BodyHandlers.ofString());
                require(credentials.statusCode() == 200, "Login nativo: HTTP " + credentials.statusCode());
                var redirect = Pattern.compile("\"redirect\"\\s*:\\s*\"([^\"]+)\"").matcher(credentials.body());
                require(redirect.find(), "Resposta de login sem callback.");
                var callback = get(redirect.group(1).replace("\\/", "/"));
                require(callback.statusCode() == 302 || callback.statusCode() == 303,
                        "Callback OIDC recusado: HTTP " + callback.statusCode());
                var page = get(BASE + "/avaliacoes.xhtml");
                require(page.statusCode() == 200, "Acesso autenticado recusado: HTTP " + page.statusCode());
                require(page.body().contains("Nenhuma avaliação aberta"), "Conta sem perfil recebeu avaliações.");
                for (String path : List.of("/instrumento_avaliativo.xhtml", "/instrumento_avaliativo_cadastro.xhtml",
                        "/instrumento_avaliativo_visualizar.xhtml", "/tipo_entidade_permissao.xhtml")) {
                    require(get(BASE + path).statusCode() == 403, "Cadastro acessível sem permissão: " + path);
                }
                require(page.body().contains(username), "Usuário não apareceu na barra superior.");
                require(page.body().contains("Sair"), "Ação de saída ausente.");
                for (String missingPath : List.of("/questoes.xhtml", "/pagina-inexistente", "/pagina-inexistente.xhtml")) {
                    var missing = get(BASE + missingPath);
                    require(missing.statusCode() == 302, "Página inexistente sem redirect: " + missingPath + " HTTP " + missing.statusCode());
                    String home = missing.headers().firstValue("location").orElseThrow();
                    require(URI.create(BASE).resolve(home).toString().equals(BASE + "/index.xhtml"), "Destino do 404 incorreto.");
                    require(get(URI.create(BASE).resolve(home).toString()).statusCode() == 200, "Inicial não abriu após 404.");
                }
                var missingAjax = HTTP.send(HttpRequest.newBuilder(URI.create(BASE + "/pagina-inexistente.xhtml"))
                        .timeout(Duration.ofSeconds(15)).header("Faces-Request", "partial/ajax")
                        .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
                require(missingAjax.statusCode() == 200 && missingAjax.body().contains("<partial-response>")
                        && missingAjax.body().contains("/avalia/index.xhtml"), "404 Ajax sem redirect Faces.");
                var missingResource = HTTP.send(HttpRequest.newBuilder(URI.create(BASE + "/auth-ui/js/arquivo-inexistente.js"))
                        .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
                require(missingResource.statusCode() == 404, "Recurso inexistente deve manter HTTP 404.");
                var account = COOKIES.getCookieStore().getCookies().stream()
                        .filter(c -> c.getName().equals("oidc_account_sid")).findFirst().orElseThrow();
                require(!account.getSecure() && account.isHttpOnly(), "Cookie da conta incompatível com HTTP.");
                var logoutForm = Pattern.compile("<form\\b[^>]*\\bid=\"sairForm\"[\\s\\S]*?</form>").matcher(page.body());
                require(logoutForm.find(), "Formulário de saída ausente.");
                var command = Pattern.compile("submitForm\\('sairForm','([^']+)'").matcher(logoutForm.group());
                require(command.find(), "Comando de saída não encontrado.");
                Map<String, String> fields = new LinkedHashMap<>();
                var inputs = Pattern.compile("<input\\b[^>]*>").matcher(logoutForm.group());
                while (inputs.find()) {
                    var name = Pattern.compile("\\bname=\"([^\"]+)\"").matcher(inputs.group());
                    var value = Pattern.compile("\\bvalue=\"([^\"]*)\"").matcher(inputs.group());
                    if (name.find() && value.find()) fields.put(name.group(1), value.group(1).replace("&amp;", "&"));
                }
                fields.put("sairForm:_idcl", command.group(1));
                String formBody = fields.entrySet().stream().map(e ->
                        URLEncoder.encode(e.getKey(), java.nio.charset.StandardCharsets.UTF_8)+"="+
                        URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8))
                        .collect(java.util.stream.Collectors.joining("&"));
                var logout = HTTP.send(HttpRequest.newBuilder(URI.create(BASE + "/avaliacoes.xhtml"))
                        .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(formBody)).build(), HttpResponse.BodyHandlers.ofString());
                require(logout.statusCode() == 302 || logout.statusCode() == 303, "Saída Faces: HTTP " + logout.statusCode());
                String logoutRedirect = logout.headers().firstValue("location").orElseThrow();
                require(logoutRedirect.contains("/auth/realms/avalia/logout"), "Saída não encerrou a sessão do provedor.");
                var providerLogout = get(logoutRedirect);
                require(providerLogout.statusCode() == 302 || providerLogout.statusCode() == 303,
                        "Saída do provedor: HTTP " + providerLogout.statusCode());
                try (var sessions = db.prepareStatement("select count(*) from auth.account_session where auth_user_id=?")) {
                    sessions.setObject(1, userId);
                    try (var rows = sessions.executeQuery()) { rows.next(); require(rows.getInt(1) == 0, "Sessão do provedor permaneceu no banco."); }
                }
                require(get(providerLogout.headers().firstValue("location").orElseThrow()).statusCode() == 200,
                        "Tela de login inacessível após sair.");
                require(get(BASE + "/instrumento_avaliativo.xhtml").statusCode() == 302, "Página acessível depois de sair.");
                System.out.println("OK: login HTTP com PKCE, 404 e Ajax, avaliações, acesso administrativo, usuário no topo e saída Faces.");
            } finally {
                List<UUID> flows = new ArrayList<>();
                try (var query = db.prepareStatement("delete from auth.auth_login where auth_user_id=? returning fluxo_id")) {
                    query.setObject(1, userId);
                    try (var rows = query.executeQuery()) { while (rows.next()) flows.add(rows.getObject(1, UUID.class)); }
                }
                for (String table : List.of("account_session", "password_reset", "auth_user_permissao", "pessoas")) {
                    try (var delete = db.prepareStatement("delete from auth."+table+" where auth_user_id=?")) {
                        delete.setObject(1, userId); delete.executeUpdate();
                    }
                }
                try (var delete = db.prepareStatement("delete from auth.auth_user where auth_user_id=?")) {
                    delete.setObject(1, userId); delete.executeUpdate();
                }
                for (UUID flow : flows) try (var delete = db.prepareStatement("delete from auth.fluxo where fluxo_id=?")) {
                    delete.setObject(1, flow); delete.executeUpdate();
                }
                System.out.println("Usuário e sessões temporários removidos.");
            }
        }
    }
}
