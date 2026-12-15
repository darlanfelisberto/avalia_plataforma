param([string]$Bibliotecas = 'E:\git\libs')

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path (Join-Path $Bibliotecas 'auth/pom.xml'))) {
    throw "Módulo auth não encontrado em $Bibliotecas"
}

# Compatibilidade com o Hibernate externo ao Liberty: registrar também as entidades novas.
$descriptor = Join-Path $Bibliotecas 'auth/src/main/resources/META-INF/persistence.xml'
$xml = [IO.File]::ReadAllText($descriptor)
if (-not $xml.Contains('<class>br.com.feliva.auth.models.AccountSession</class>')) {
    $marker = '<class>br.com.feliva.auth.models.Pessoa</class>'
    if (-not $xml.Contains($marker)) { throw 'Descriptor authUnit mudou; revise a integração.' }
    $xml = $xml.Replace($marker, "$marker`n        <class>br.com.feliva.auth.models.AccountSession</class>`n        <class>br.com.feliva.auth.models.PasswordResetToken</class>")
    [IO.File]::WriteAllText($descriptor, $xml)
}
# O schema é criado e evoluído pelas migrations oficiais, nunca por update automático.
$xml = $xml.Replace('name="hibernate.hbm2ddl.auto" value="update"', 'name="hibernate.hbm2ddl.auto" value="validate"')
[IO.File]::WriteAllText($descriptor, $xml)

# A biblioteca original prefixa a unidade Windows com uma barra; Path funciona em ambos os sistemas.
$constants = Join-Path $Bibliotecas 'sharedClass/src/main/java/br/com/feliva/sharedClass/constantes/InitConstantes.java'
$java = [IO.File]::ReadAllText($constants)
if (-not $java.Contains('Path.of(requiredEnv("PATH_INSTALL"))')) {
    $original = '    public static final String path_install = (File.separator + requiredEnv("PATH_INSTALL") + File.separator) .replaceAll(File.separator + "+", File.separator);'
    $originalImage = '    public static final String path_imagem = (path_install + File.separator + requiredEnv("PATH_IMAGEM") + File.separator) .replaceAll(File.separator + "+", File.separator);'
    if (-not $java.Contains($original) -or -not $java.Contains($originalImage)) {
        throw 'InitConstantes mudou; revise a integração de caminhos.'
    }
    $java = $java.Replace('import java.io.File;', "import java.io.File;`nimport java.nio.file.Path;")
    $java = $java.Replace($original, '    public static final String path_install = Path.of(requiredEnv("PATH_INSTALL")).toAbsolutePath().normalize() + File.separator;')
    $java = $java.Replace($originalImage, '    public static final String path_imagem = Path.of(path_install).resolve(requiredEnv("PATH_IMAGEM")).normalize() + File.separator;')
    [IO.File]::WriteAllText($constants, $java)
}

# Cookies acompanham o protocolo configurado no issuer, inclusive ao limpar a sessão.
foreach ($className in @('AccountSecurity', 'AuthImpl')) {
    $cookieSource = Join-Path $Bibliotecas "auth/src/main/java/br/com/feliva/auth/oidc/$className.java"
    $cookieJava = [IO.File]::ReadAllText($cookieSource)
    $cookieJava = $cookieJava.Replace('.secure(true)', '.secure("https".equalsIgnoreCase(java.net.URI.create(br.com.feliva.sharedClass.constantes.InitConstantes.OIDC_ISSUR).getScheme()))')
    [IO.File]::WriteAllText($cookieSource, $cookieJava)
}

# A emissão do token lê pessoa após o fim da transação do DAO.
$loginDaoPath = Join-Path $Bibliotecas 'auth/src/main/java/br/com/feliva/auth/dao/AuthLoginDAO.java'
$loginDao = [IO.File]::ReadAllText($loginDaoPath)
if (-not $loginDao.Contains('left join fetch u.pessoa p')) {
    $loginDao = $loginDao.Replace('left join fetch u.setPermissao sp', "left join fetch u.pessoa p`n                    left join fetch u.setPermissao sp")
    [IO.File]::WriteAllText($loginDaoPath, $loginDao)
}

# Resolve os caminhos das páginas no contexto do WAR que hospeda a biblioteca.
$pageUtilPath = Join-Path $Bibliotecas 'auth/src/main/java/br/com/feliva/auth/util/StaticPageUtil.java'
$pageUtil = [IO.File]::ReadAllText($pageUtilPath)
if (-not $pageUtil.Contains('private jakarta.servlet.http.HttpServletRequest request;')) {
    $pageUtil = $pageUtil.Replace('public class StaticPageUtil {', "public class StaticPageUtil {`n    @jakarta.inject.Inject`n    private jakarta.servlet.http.HttpServletRequest request;")
    $pageUtil = $pageUtil.Replace('return cache.computeIfAbsent(fileName, StaticPageUtil::load);', 'return cache.computeIfAbsent(fileName, StaticPageUtil::load).replace("/web/", request.getContextPath() + "/");')
    [IO.File]::WriteAllText($pageUtilPath, $pageUtil)
}

# Helpers CDI não recebem necessariamente @Context do JAX-RS; usa o issuer como fallback.
$realmUtilPath = Join-Path $Bibliotecas 'auth/src/main/java/br/com/feliva/auth/util/RealmUriUtil.java'
$realmUtil = [IO.File]::ReadAllText($realmUtilPath)
if (-not $realmUtil.Contains('private static URI baseUri(UriInfo uriInfo)')) {
    $realmUtil = $realmUtil.Replace('uriInfo.getBaseUri()', 'baseUri(uriInfo)')
    $baseHelper = @'
    private static URI baseUri(UriInfo uriInfo) {
        if (uriInfo != null) return uriInfo.getBaseUri();
        URI issuer = URI.create(br.com.feliva.sharedClass.constantes.InitConstantes.OIDC_ISSUR);
        String path = issuer.getPath();
        int realms = path.indexOf("/realms/");
        if (realms < 0) throw new IllegalStateException("Issuer sem /realms/.");
        return issuer.resolve(path.substring(0, realms + 1));
    }

'@
    $realmUtil = $realmUtil.Replace('    private RealmUriUtil()', ($baseHelper + '    private RealmUriUtil()'))
    [IO.File]::WriteAllText($realmUtilPath, $realmUtil)
}

# Os testes da biblioteca inicializam estas constantes mesmo ao usar mocks.
$previousEnvironment = @{}
$testEnvironment = @{
    PATH_INSTALL = "$projectRoot/target/auth-tests"
    PATH_IMAGEM = 'imagens'
    OIDC_ISSUR = 'https://localhost:9443/avalia/auth/realms/avalia'
}
try {
    foreach ($name in $testEnvironment.Keys) {
        $previousEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        [Environment]::SetEnvironmentVariable($name, $testEnvironment[$name], 'Process')
    }
    & (Join-Path $PSScriptRoot 'mvn.ps1') -B -f (Join-Path $Bibliotecas 'pom.xml') -pl auth -am install `
        '-Dmaven.compiler.source=25' '-Dmaven.compiler.target=25' '-Dmaven.compiler.release=25' `
        "-Dmaven.repo.local=$projectRoot/.m2/repository"
    $buildExitCode = $LASTEXITCODE
} finally {
    foreach ($name in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previousEnvironment[$name], 'Process')
    }
}
exit $buildExitCode
