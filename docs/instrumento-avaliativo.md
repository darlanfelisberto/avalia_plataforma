# Instrumentos avaliativos

A primeira tela do cadastro é `src/main/webapp/instrumento_avaliativo.xhtml`.
Ela usa o template Bootstrap e um `p:dataTable` do PrimeFaces 16.0.2.

O campo **Quem será avaliado** exige pelo menos um tipo de entidade.
Em **Quem avalia quem**, o administrador escolhe o tipo avaliado e marca os
tipos que podem avaliá-lo. Para responder ao instrumento, um mesmo perfil
do usuário deve constar em `TipoEntidade.listEntidadeAvaliadora` de todos
os tipos avaliados. Instrumentos sem tipos avaliados ficam indisponíveis.

Em **Avaliações**, a consulta segue a conta autenticada até `auth.pessoas` por
`auth_user_id` e chega a `sig.pessoa` por `pessoa_id`. A migração 012 incorporou
os vínculos manuais e removeu a tabela auxiliar `avaliacao.usuario_academico`.
Os vínculos acadêmicos determinam os perfis de docente, servidor, aluno
e egresso. A comunidade externa usa a permissão `EXTERNO` no provedor.
O instrumento precisa estar em aplicação, dentro do prazo, sem consolidação
e com questões que possam ser respondidas.

Aplique a migração `scripts/sql/014-avaliacao-docente-turma.sql` depois da 013.
A participação geral permanece única por conta e instrumento. Para instrumentos
que avaliam DOCENTE, cada conta pode responder uma vez por turma e professor.
O envio anônimo guarda o par turma/professor nas duas tabelas, sem chave direta
da participação para a resposta. Respostas identificadas permitem edição quando
habilitada no instrumento.

Para avaliar docentes, selecione DOCENTE como avaliado e autorize ALUNO em
**Quem avalia quem**. O ciclo do instrumento é informativo. A lista inclui as
turmas do aluno independentemente do ano, período ou situação da turma, inclusive
as já concluídas. Matrículas marcadas como canceladas, trancadas ou excluídas
não dão acesso. A carga atual do SIG não preenche a situação da matrícula,
por isso uma situação nula é aceita. Sem docente vinculado, o aluno vê o
instrumento e um aviso. Depois de todos os envios definitivos, o instrumento
sai da lista. Participações antigas
sem turma bloqueiam nova participação docente no mesmo instrumento.

- `InstrumentoAvaliativoDAO`, em `br.com.avalia.dao.avaliacao`, estende
  `DataTableDAO<InstrumentoAvaliativo>`, que herda `InjectEntityDAO`.
- `InstrumentoAvalitivoBean`, em `br.com.avalia.bean.avaliacao`, controla a
  página e é exposto no EL como `instrumentoAvalitivoBean`.
- O nome `InstrumentoAvalitivoBean` mantém a grafia solicitada.
- O bean estende `DataTableBean<InstrumentoAvaliativo>`; filtros e ações comuns
  são herdados. Consulte [a estrutura reutilizável](tabelas-reutilizaveis.md).

## Paginação no banco

O bean mantém um `LazyDataModel<InstrumentoAvaliativo>`, inicializado em
`@PostConstruct`, pela base `DataTableBean`. `count()` usa `DAO.contar(filtros)` e `load()` usa
`DAO.listarPagina(...)`. Os getters apenas retornam o estado; nenhuma consulta
é feita dentro deles. A página não usa `listarTodos()`.

A primeira página apresenta até 10 registros. O paginador oferece 10, 25 e 50
registros por página. O DAO executa `COUNT`, `setFirstResult` e `setMaxResults`,
carregando somente a página solicitada. Ordenação e filtros também são aplicados
no PostgreSQL. A mesma construção de predicados é usada na contagem e na busca.

Há filtros textuais por título e ciclo, sem diferenciação de maiúsculas, e um
`h:selectOneMenu` para status, em um painel responsivo acima da tabela.
Pesquisar aplica os campos e volta à primeira página; Limpar filtros restaura
a listagem completa. O status é filtrado por igualdade do código selecionado.
Os caracteres `%`, `_` e `\` são tratados como texto literal. Campos de filtro
e ordenação passam por listas de campos permitidos. O DAO aceita páginas de
1 a 100 registros e rejeita offsets negativos.

A ordenação inicial usa a atualização mais recente. O UUID é usado como
critério de desempate em todas as ordenações para manter as páginas estáveis.
As colunas permitem mudar a ordenação por AJAX. **Atualizar lista** refaz a
consulta mantendo o estado dos filtros e da tabela. Quando o total diminui,
o paginador do PrimeFaces ajusta a posição da página.

## Interface

A tabela mostra título/descrição, ciclo, status, início e fim da aplicação e
anonimato. O status é exibido pela descrição cadastrada. Para exibição, as datas
`OffsetDateTime` são ajustadas com `atZoneSameInstant` para `America/Sao_Paulo`
e formatadas como `zonedDateTime`.

O painel de filtros e a tabela usam formulários separados. O cabeçalho da tabela contém apenas títulos e ordenação. Os filtros aplicados permanecem ao paginar e ordenar. O botão de atualização
fica em outro formulário, com `process="@this"`. Mensagens usam `redisplay="false"`.
Não há alteração de dados ao paginar, ordenar, filtrar ou atualizar a lista.
A falha de consulta é mostrada após a tabela e pode ser resolvida repetindo a
consulta. A tabela possui rolagem horizontal em telas pequenas; o paginador
permanece fora da região rolável.

O tema base é `saga-blue`, distribuído no JAR do PrimeFaces. A adaptação visual
fica em `WEB-INF/resources/styles/primefaces-overrides.css`, separado dos estilos
da aplicação. Os recursos são servidos localmente pelo Faces.

## Verificação

Execute `.\scripts\Validar-Modelo.ps1` com o PostgreSQL disponível para validar,
em conexão somente leitura, duas páginas reais, limites, ordenação, contagem,
filtros e o tratamento literal dos caracteres de LIKE. Nenhum registro extra é
necessário para os testes de páginas com dois registros.

O botão **Novo instrumento** fica ao lado de **Limpar filtros**. Cada linha tem
um link **Editar** para `instrumento_avaliativo_cadastro.xhtml?id=...`.

## Cadastro em abas

`InstrumentoAvaliativoCadastroBean` controla o formulário, em `@ViewScoped`.
`InstrumentoCadastroDAO` é `@RequestScoped`; as gravações usam `@Transactional`.

- **Dados do instrumento**: título, descrição, ciclo, status, entidade avaliada,
  início/fim da aplicação, responsável, pessoa opcional, anonimato, permissão de
  edição e consolidação. UUID e timestamps de criação/atualização são gerados
  pelo servidor e exibidos somente para leitura. Datas de entrada usam Brasília.
- **Sessões e questões**: bloqueada até a primeira gravação bem-sucedida.
  A aba apresenta uma visão do instrumento usando `ui:repeat` para sessões e
  outro `ui:repeat` para as questões de cada sessão, imediatamente abaixo de seu
  cabeçalho. Os blocos têm separação visual, ordem, descrição e metadados das
  questões. Os popups continuam disponíveis nos botões de cada sessão.
  A carga usa duas consultas (sessões e questões do instrumento), agrupadas por
  UUID no bean, sem consultas em getters nem uma consulta por sessão. A visão é
  atualizada por Ajax após salvar uma sessão ou questão. O DAO
  também exige um instrumento persistido, independentemente do bloqueio visual.
  Sessões têm título, descrição, ordem, tipo e classificação opcional. Os campos
  são preenchidos em popup aberto por **Nova sessão** ou **Editar sessão**.
  **Salvar** grava no banco, atualiza a listagem por Ajax e fecha o popup somente
  em caso de sucesso. **Cancelar** descarta a edição sem gravar. O formulário do
  popup é separado dos formulários das abas, inclusive ao ser movido para o body.
  Os campos
  `tipo` e `tiposessao` permanecem distintos, conforme o schema existente.
- Depois de salvar uma sessão, ela fica selecionada para cadastrar questões.
  O botão **Questões** na linha da sessão abre um popup próprio com o formulário
  e a listagem das questões daquela sessão. O nome da sessão é mostrado no popup;
  não é necessário escolhê-la novamente. **Fechar** descarta campos não salvos.
  As questões têm enunciado, assunto, tipo, conjunto de opções opcional, ordem,
  peso e obrigatoriedade. Há ações de editar e iniciar uma nova sessão/questão.
  A questão e seu vínculo em `sessao_questao` são salvos na mesma transação.

Cada formulário tem processamento próprio. Salvar uma sessão ou questão não
submete os dados da primeira aba. O primeiro salvamento do instrumento usa
POST-Redirect-GET, incluindo o UUID na URL para permitir recarregar a edição.
O bean só libera a segunda aba depois de o DAO retornar com a transação concluída.

O fim deve ser posterior ao início; ordens devem ser positivas, e o peso aceita
0 a 9999,99 com até duas casas decimais. Status e entidade são selecionados de
registros existentes. O tipo da questão é escolhido em `h:selectOneMenu`, carregado
por `TipoQuestaoDAO` (`@RequestScoped`, estende `DataTableDAO<TipoQuestao>`).
O menu usa a descrição como rótulo e o nome do enum ID como valor. A coluna
`questao.tipo` mantém o código textual; a gravação valida sua existência no banco.
Criação de conjuntos e alternativas não integra esta tela;
o menu permite selecionar os conjuntos já cadastrados.

Ainda sem autenticação, o responsável é informado explicitamente, sem atribuir
um usuário fictício. Esse identificador também é usado na criação das questões.
Vínculos de sessão são validados contra o instrumento antes de qualquer gravação.

Execute `.\scripts\Validar-CadastroInstrumento.ps1` para validar gravação, edição,
auditoria, períodos e vínculos em transação com rollback. Os testes não mantêm
registros novos. A validação visual também confirmou o bloqueio/liberação da aba,
os campos obrigatórios e o cadastro de sessão e questão.

## Cadastro de status

A tabela `avaliacao.status` tem `id` inteiro gerado por identidade, `codigo`
único e `descricao`. A entidade `Status` estende `Model<Integer>`; `StatusDAO`
estende `DataTableDAO<Status>` e lista os registros por descrição. Ambos os DAOs
concretos são `@RequestScoped`.

`InstrumentoAvaliativo.status` é uma associação `ManyToOne` sem cascatas.
A coluna existente `instrumento_avaliativo.status` foi preservada e referencia
`status.codigo` por chave estrangeira. O código é estável (`updatable=false`);
a descrição pode ser atualizada. O DAO carrega o status junto à página e ordena
essa coluna pela descrição, evitando consultas durante a renderização.

O menu é carregado pelo DAO no `@PostConstruct`. Seus valores são os códigos,
portanto não precisa de conversor de entidade. “Todos os status” remove o filtro.

A migração `scripts/sql/001-criar-status-instrumento.sql` já foi aplicada à base
local `avalia`. Para outra base, execute esse arquivo uma única vez antes de
publicar a aplicação. Ela preserva todos os códigos existentes, cadastra os três
status iniciais, cria a chave estrangeira e seu índice, dentro de uma transação.

