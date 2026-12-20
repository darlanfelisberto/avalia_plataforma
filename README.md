# Avalia Plataforma

Aplicação WAR com Java 25, APIs Jakarta EE 11 e Jakarta Faces 4.1.
Servidor Open Liberty 26.0.0.11, gerenciado pelo Liberty Maven Plugin 3.12.5.
As APIs Jakarta têm escopo `provided`: a implementação é fornecida pelo servidor.
Hibernate ORM 7.4.17.Final é o provedor de Jakarta Persistence 3.2.

## Ambiente local no Windows

No PowerShell, a partir da raiz do projeto:

```powershell
.\scripts\Preparar-Ambiente.ps1
.\scripts\Instalar-Auth.ps1
.\scripts\Migrar-Auth.ps1
.\scripts\mvn.ps1 package
.\scripts\Configurar-ClienteOidc.ps1
mvn liberty:dev
```

O primeiro comando baixa Temurin JDK 25 e Maven 3.9.11 para `.tools`, verificando
os checksums publicados. Nenhuma instalação global ou alteração de PATH é feita.
O Maven armazena as dependências em `.m2/repository` dentro do projeto.
O segundo comando prepara a biblioteca local em `E:\git\libs` e executa seus testes.
O Flyway aplica as migrations oficiais de `E:\git\libs\web\migrations`.
O configurador registra o cliente OIDC do Avalia e salva sua credencial em `.runtime`.
O modo de desenvolvimento instala o Liberty e suas features, compila e publica
a aplicação, acompanhando alterações. Use Ctrl+C para encerrar o modo dev.

Com o ambiente de autenticação preparado e Java 25 configurado no Windows, execute
`mvn liberty:dev` na raiz do projeto. O plugin do Liberty copia as bibliotecas
compartilhadas do Hibernate e do PostgreSQL durante a inicialização do modo dev.

## Executar e parar em segundo plano

```powershell
.\scripts\mvn.ps1 clean package liberty:create liberty:install-feature liberty:deploy liberty:start
.\scripts\mvn.ps1 liberty:stop
```

Acesse http://localhost:8080/avalia/ após a inicialização.
O listener fica restrito a `localhost`, na porta HTTP 8080; HTTPS está desativado.
As páginas exigem login pelo provedor OIDC integrado.

## Arquivos principais

- `pom.xml`: dependências, geração do WAR e versão do servidor.
- `src/main/liberty/config/server.xml`: features, aplicação, portas e logs.
- `src/main/liberty/config/jvm.options`: memória e codificação da JVM.
- `src/main/webapp/WEB-INF`: configuração de Faces 4.1, Servlet 6.1 e CDI 4.1.
- `src/main/webapp/index.xhtml`: página mínima para verificar o processamento Faces.
- `target/liberty/wlp/usr/servers/avaliaServer/logs/messages.log`: log do servidor.

Esta configuração usa `jakarta.faces.PROJECT_STAGE=Development` para desenvolvimento
local. Para produção, altere para `Production` e configure TLS e os demais requisitos
do ambiente. A interface usa Bootstrap 5.3.9 com tema próprio e recursos locais.
Veja [como reutilizar o template e integrar o usuário](docs/layout.md).
Veja também [como criar DAOs com injeção e transações JTA](docs/persistencia.md).
Veja [como preparar e acessar o provedor OIDC hospedado no Avalia](docs/autenticacao.md).
O menu Avaliações abre a [listagem de instrumentos avaliativos](docs/instrumento-avaliativo.md).

## PostgreSQL e Hibernate

O servidor usa features explícitas, incluindo `persistenceContainer-3.2`,
`bells-1.0` e `xmlBinding-4.0`. Não habilite `webProfile-11.0` ou
`persistence-3.2`: essas features ativam o EclipseLink.
O Hibernate é registrado como provedor padrão e compartilhado com a aplicação.
O `package` do Maven copia Hibernate e suas dependências para
`target/liberty/wlp/usr/shared/resources/hibernate` e o driver PostgreSQL
42.7.14 para `target/liberty/wlp/usr/shared/resources/postgresql`.
Os JARs do provedor, driver e APIs Jakarta não são incluídos no WAR.

Configuração local do datasource:

| Propriedade | Valor |
| --- | --- |
| JNDI | `jdbc/avalia` |
| Host e porta | `localhost:5432` |
| Banco | `avalia` |
| Usuário | `postgres` |
| Senha local | `postgres` |
| Pool | até 20 conexões |
| Unidade de persistência | `avaliaPU` (JTA) |

O PostgreSQL deve estar iniciado e a base `avalia` deve existir. A aplicação não
cria a base nem cria, atualiza ou remove tabelas automaticamente.
As variáveis de ambiente `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD`
sobrescrevem os valores locais de `server.xml`.

Nos serviços CDI/EJB, use `@PersistenceContext(unitName = "avaliaPU")` para obter
um `EntityManager`, e `@Transactional` nos métodos que alteram dados.
A integração JTA usa `WebSphereLibertyJtaPlatform`. O datasource é XA;
transações distribuídas com mais de um recurso podem exigir habilitar transações
preparadas no PostgreSQL. Transações com apenas esse datasource não precisam disso.

## Sincronização do SIGAA

Execute as migrações de `scripts/sql` em ordem numérica. A 009 cria os vínculos
para as pessoas já importadas. A 011 renomeia o schema local `academico` para
`sig` e atualiza a função de sincronização. Não reaplique a 009 após a 011.
A 012 vincula `sig.pessoa` ao cadastro principal de `auth.pessoas` e requer as
views `sig.v_turma_resumo` e `avaliacao.mv_pessoa_tipos_entidade` já instaladas.
O datasource `jdbc/sigDS` usa uma conexão PostgreSQL de leitura com acesso
aos esquemas `comum`, `rh`, `public` e `ensino` do SIG. O destino é
`jdbc/avaliaSync`, uma conexão local separada do JTA usado pelo Hibernate.

Copie `scripts/sigaa.exemplo.ps1` para `.runtime/sigaa.ps1` se a cópia privada
ainda não existir. Preencha nela `SIGAA_DB_HOST`, `SIGAA_DB_PORT` (5432),
`SIGAA_DB_NAME`, `SIGAA_DB_USER` e `SIGAA_DB_PASSWORD`. Use uma conta com
permissão de leitura e mantenha o arquivo privado fora do Git.
Inicie o servidor na mesma sessão do PowerShell que recebeu as variáveis.

```powershell
. .\.runtime\sigaa.ps1
mvn liberty:dev
```

Entre como administrador e abra **Sincronização do SIGAA**. Na primeira
execução marque as duas etapas. O ano inicial e o período filtram apenas
turmas, docentes das turmas e matrículas. A etapa de estrutura inclui unidades,
pessoas, servidores, designações, cursos, alunos, componentes e coordenações.
Importa discentes com ingresso desde 2020 e também os ativos de anos anteriores.
Só execute essa etapa com acesso à população completa, pois vínculos ausentes
perdem o perfil ativo. Os registros locais de ID negativo são preservados.

| Tipo | Critério |
| --- | --- |
| DOCENTE | Categoria 1 do SIGRH |
| SERVIDOR | Categoria 2 do SIGRH (técnico-administrativo) |
| ALUNO | Status 1, 8 ou 14 do SIGAA |
| EGRESSO | Status 3 ou 9, sem matrícula ativa no recorte |

Os vínculos do SIGRH devem estar ativos ou cedidos (1 ou 7), com admissão
já efetivada e sem desligamento vigente. Até a primeira carga, os registros
legados usam o cargo e a situação disponíveis. Uma pessoa pode acumular tipos.
Cada carga de estrutura recalcula os vínculos em `avaliacao.entidade`.
O Avalia identifica a pessoa autenticada por `auth_user_id` e segue o vínculo
único `sig.pessoa.pessoa_id` até a chave UUID de `auth.pessoas`. O identificador
inteiro `id_pessoa` continua sendo a chave do SIG. Os campos de contato e o
nome social permanecem no SIG. A rotina não cria usuários nem altera senhas.
O perfil EXTERNO continua sendo atribuído pelo provedor de autenticação.

Na sincronização, um ID do SIG já vinculado mantém o UUID. Para novos IDs,
a rotina procura uma correspondência de CPF no tenant padrão. Em caso de
ambiguidade ou conflito, ela cancela a carga. Para dados ausentes, os valores
`SIG-PENDENTE-<id_pessoa>` e `1900-01-01` são provisórios. Os indicadores
`cpf_provisorio` e `nascimento_provisorio` distinguem esses casos. A projeção
`sig.v_pessoa` retorna nulo para esses campos até a sincronização completá-los.

A execução é manual e em segundo plano. Um erro desfaz o lote completo.
As contagens por tabela das cargas concluídas ficam em `sig.etl_log`.
Para testar sem o SIG, defina `PGUSER` e `PGPASSWORD` do PostgreSQL local
e execute `.\scripts\Validar-SincronizacaoSigaa.ps1`. O teste cria e remove
uma base temporária usando o esquema acadêmico local e dados fictícios.

## Atualização diária dos tipos de entidade

O `CronTrigger` de `AtualizacaoTiposEntidade` usa o executor gerenciado do
Liberty para atualizar `avaliacao.mv_pessoa_tipos_entidade` às 03h no fuso
`America/Sao_Paulo` (cron `0 3 * * *`). A aplicação precisa estar em execução
nesse horário. Se estiver parada, o próximo disparo ocorre às 03h seguintes.

O comando `REFRESH MATERIALIZED VIEW CONCURRENTLY` usa `jdbc/avaliaSync`.
A view deve existir, estar populada e manter o índice único em
`(id_pessoa, tipo_entidade_id)`. A próxima execução e o resultado de cada
atualização ficam no `messages.log` do Liberty. A tarefa lê os dados locais e
não dispara a importação do SIGAA.

## Entidades do banco existente

Os modelos acadêmicos e de avaliação ficam em `src/main/java/br/com/avalia/modelo`.
O modelo `Unidade` guarda a hierarquia importada e `UnidadeClosure` representa
os vínculos entre unidades superiores e subordinadas.

As classes usam anotações Jakarta Persistence, construtores sem argumentos,
getters e setters explícitos, sem Lombok. Os 36 relacionamentos declarados no
banco usam `@ManyToOne(fetch = LAZY)`, sem cascatas de remoção na aplicação.
As tabelas de associação também possuem suas próprias entidades.

Os IDs inteiros das tabelas acadêmicas são atribuídos externamente, exceto
`EtlLog`, cujo ID usa a sequência existente por meio de `IDENTITY`.
Os IDs UUID com default `gen_random_uuid()` usam `GenerationType.UUID`.
`UnidadeClosure` usa `@EmbeddedId`, com igualdade e hash da chave composta.

Datas sem fuso usam `LocalDateTime`, datas com fuso usam `OffsetDateTime`,
datas civis usam `LocalDate` e valores decimais usam `BigDecimal`.
Colunas PostgreSQL `text` são mapeadas diretamente como texto, sem `@Lob`.
As entidades que têm defaults para atributos comuns usam `@DynamicInsert`:
um atributo nulo no INSERT permite aplicar o default do banco. Use `refresh`
ou uma nova leitura quando precisar desses valores na instância em memória.
Não há atualização automática de timestamps em Java; vale a regra existente no banco.

Colunas sem chave estrangeira declarada continuam como identificadores simples,
incluindo referências a unidades e `InstrumentoAvaliativo.tipoEntidadeAvaliadaId`.
Os campos `tipo` e `tiposessao` de `InstrumentoSessao` permanecem distintos,
conforme a tabela existente. O status do instrumento é uma associação à entidade
`Status`, com chave estrangeira pelo código existente. Os demais valores de status
e tipo permanecem como `String`. A migração `001-criar-status-instrumento.sql`
cria o cadastro e a `010-status-instrumento-publicado.sql` mantém apenas
**Rascunho** e **Publicado**. O período de aplicação e a consolidação limitam
quando um instrumento publicado aceita respostas.

Para validar o modelo contra a base local:

```powershell
.\scripts\Validar-Modelo.ps1
```

A verificação é explícita e precisa do PostgreSQL. Ela compara o conjunto de
tabelas com as entidades, valida o schema pelo Hibernate e consulta até um registro
por entidade em uma conexão PostgreSQL somente leitura. Não imprime dados dos
registros e encerra a transação com rollback. A chave composta também é verificada.
As variáveis `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD` são aceitas.
O Yasson tem escopo `test` para executar essa verificação fora do servidor; no
Liberty, JSON-B continua sendo fornecido pela feature `jsonb-3.0`.

### Identidade das entidades

As 30 entidades estendem `Model<ID>` e implementam `getId()` com o tipo da chave
correspondente (`Integer`, `UUID` ou `UnidadeClosureId`). Os getters originais,
como `getIdPessoa()` e `getQuestaoId()`, continuam disponíveis.
`equals()` e `hashCode()` são centralizados em `Model` e consideram o tipo da
entidade e seu identificador. Instâncias distintas sem ID não são iguais.
Proxies Hibernate usam o identificador já disponível sem carregar registros,
inclusive fora da sessão. `UnidadeClosureId` continua como objeto de valor da
chave composta, com sua própria igualdade baseada nos dois componentes.

Como o hash depende do ID, atribua ou gere o identificador antes de usar a
entidade como chave de `HashMap` ou elemento de `HashSet`, e não altere essa chave
enquanto ela estiver na coleção. A validação de integração também verifica os
contratos de identidade e a comparação com proxies detached das 30 entidades.
