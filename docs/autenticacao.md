# Autenticação do Avalia por HTTP

O Avalia hospeda a biblioteca auth e usa o cliente OIDC nativo do Liberty para
proteger suas páginas. O acesso sem sessão abre o login e, após autenticar,
retorna à página solicitada. O usuário aparece no topo; Sair encerra as sessões
do Avalia e do provedor.

## Preparação

Na raiz do projeto, com Java/Maven já preparados:

```powershell
.\scripts\Instalar-Auth.ps1
.\scripts\Migrar-Auth.ps1
.\scripts\mvn.ps1 package
.\scripts\Configurar-ClienteOidc.ps1
mvn liberty:dev
.\scripts\Validar-Auth.ps1
```

Instalar-Auth e Migrar-Auth aceitam -Bibliotecas (padrão E:\git\libs).
O instalador aplica ajustes idempotentes no checkout: registro das entidades de
sessão/recuperação de senha, caminhos Windows, cookies conforme o protocolo do
issuer, Hibernate em validate e fetch do perfil na consulta que emite tokens.
Compila para Java 25, executa os testes e instala em .m2/repository deste projeto.
As páginas da biblioteca também resolvem seus recursos usando o contexto do WAR,
em vez de apontar scripts para /web. O AuthPageFilter aplica a mesma resolução aos
HTML acessados diretamente em /auth-ui. RealmUriUtil usa o issuer como fallback
quando UriInfo não é injetado nos helpers CDI, inclusive ao tratar fluxos inválidos.
Os testes da biblioteca usam target/auth-tests, separado das chaves do servidor.

## Migrations

Migrar-Auth.ps1 executa todas as migrations de E:\git\libs\web\migrations,
usando o separador --- e o histórico original flyway.flyway_web. Executa migrate,
validate e info. Repetições aplicam somente versões pendentes. Os schemas de apoio
são auth, sig e arquivos; os schemas de negócio do Avalia são preservados.
As 9 migrations foram aplicadas até a versão 0.0.1.013.

Na integração inicial, o schema antes criado pelo Hibernate foi preservado como
auth_hibernate_backup_20261126 e o cliente avalia-web foi restaurado no schema
migrado. As migrations importam seus dados iniciais, incluindo uma conta com
permissão admin. A senha original dessa conta não foi alterada.
A authUnit usa Hibernate em validate: a evolução do banco passa pelo Flyway.

## Endereços

- Aplicação: http://localhost:8080/avalia/
- Issuer: http://localhost:8080/avalia/auth/realms/avalia
- Descoberta: issuer + /.well-known/openid-configuration
- Login de conta: issuer + /account/login
- Administração: issuer + /admin/apps e /admin/permissoes
- Callback do Liberty: http://localhost:8080/oidcclient/redirect/avalia

HTTPS está desativado. Os cookies locais usam HttpOnly e SameSite, sem Secure.
O keystore é dependência interna dos serviços de segurança do Liberty e não
habilita uma porta HTTPS. Esta configuração HTTP atende ao desenvolvimento local.

## Cliente e acesso

Configurar-ClienteOidc.ps1 registra avalia-web em auth.cliente, com callback exato
e fluxo CODE. Gera uma credencial aleatória somente quando ausente e escreve
.runtime/auth-client.xml, incluído pelo Liberty e ignorado pelo Git. Não imprime
a credencial. Os utilitários Java aceitam AUTH_DB_URL, AUTH_DB_USER e
AUTH_DB_PASSWORD; o script de migrations usa AUTH_DB_IP, AUTH_DB_DATABASE,
AUTH_DB_USER e AUTH_DB_PASSWORD. Os padrões locais são localhost, avalia e
usuário/senha postgres.

O fluxo usa RS256, PKCE S256 e nonce. O Liberty valida o token e cria o principal
usando preferred_username e os grupos usando groups. O papel user admite todos
os autenticados; admin corresponde ao grupo admin.
Todas as rotas do Avalia exigem autenticação, exceto /auth/*, /auth-ui/* e
/jakarta.faces.resource/*. As rotas de conta/admin mantêm as verificações próprias
da biblioteca. A saída usa postback Faces com view state e request.logout(),
invalida a sessão e encerra também a sessão do provedor.

server.env define OIDC_ISSUR, PATH_INSTALL e PATH_IMAGEM. As chaves RSA ficam em
.runtime/auth/pairKeyJWK.json e sobrevivem ao mvn clean. Ao mudar host/porta ou
checkout, ajuste issuer, endpoints, callback e caminhos em server.xml/server.env
e no configurador Java. Reinicie o Liberty após alterar variáveis de ambiente.

O schema SIG foi criado; sincronização, conexão externa e mapeamentos SIG devem
ser configurados para usar esse login. Google/gov.br dependem de credenciais
externas. Recuperação de senha depende de SMTP: a sessão local aponta para
localhost:1025, sem autenticação, adequada a um capturador local de e-mail.

## Verificação

Validar-Auth.ps1 verifica descoberta, JWKS sem material privado, rotas públicas,
páginas protegidas com PKCE e rejeição de credenciais inválidas.
Com o servidor iniciado, o teste completo é:

```powershell
.\.tools\jdk-25\bin\java.exe -cp .m2/repository/org/postgresql/postgresql/42.7.14/postgresql-42.7.14.jar scripts/java/ValidarLoginOidc.java
```

Ele cria um usuário temporário com senha aleatória, percorre o login e callback
reais do Liberty, verifica os scripts e CSS do formulário, confere a lista de
avaliações, o nome no topo e o bloqueio dos cadastros para usuários sem o grupo
`admin`. Ao final, remove o usuário e suas sessões.
