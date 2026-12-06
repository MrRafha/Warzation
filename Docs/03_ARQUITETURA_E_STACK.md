# Warzation — Arquitetura e stack

> **Pivô de 06/12/2026.** O jogo passou a ser de mundos com temporada e
> jogadores individuais (ver `01_CONTEXTO_DO_PROJETO.md`). A seção
> **Arquitetura multi-mundo** descreve o alvo. As seções de partidas, salas e
> relógio econômico descrevem o **código atual**, que será migrado na Etapa 0
> (`02_DIRECAO_DE_DESENVOLVIMENTO.md`, seção 3).

## Stack aprovada

| Área | Tecnologia |
|---|---|
| Backend | Java 21 + Spring Boot + Maven instalado localmente |
| Frontend | React + TypeScript + Vite |
| Banco de dados | PostgreSQL |
| Comunicação em tempo real | WebSocket |
| Editor | VS Code |
| Versionamento | Git + GitHub |
| Ambiente | Instalação local, sem Docker |

## Responsabilidades

### Backend

O backend será o servidor autoritativo do jogo. Ele deverá:

- validar todas as ordens recebidas do cliente;
- aplicar regras de mundo, economia, habilidades, províncias, política,
  guerra, imprensa, mercado e temporada;
- persistir o estado no PostgreSQL;
- processar eventos temporizados mesmo sem jogadores conectados;
- publicar atualizações e eventos pelo WebSocket;
- garantir idempotência e registrar operações críticas.

### Frontend

O frontend será responsável pela apresentação e interação:

- renderizar os painéis e o mapa SVG simples, colorido pelo país dono;
- apresentar estado recebido do servidor;
- enviar ordens e exibir validações e resultados;
- manter componentes organizados por funcionalidade;
- não decidir saldo, propriedade, conclusão, combate ou vencedor.

### Banco de dados

O PostgreSQL será a fonte persistente do estado do mundo. O modelo deve
preservar timestamps de ações, eventos importantes e dados suficientes para
retomar o processamento após reinicializações.

### Comunicação

O WebSocket será usado para sincronização bidirecional entre servidor e
clientes, para que a interface receba atualizações sem recarregar a página. Mensagens devem ter contratos explícitos, validação no servidor e
identificação suficiente para evitar processamento duplicado.

### Mapa

O mapa é servido pelo backend, persistido no PostgreSQL e consumido pelo frontend. Províncias são nós de um grafo e fronteiras terrestres navegáveis são arestas. Geometrias e conteúdo cartográfico ficam em dados estruturados, nunca embutidos nos componentes da interface.

## Arquitetura lógica

Separar responsabilidades mantém o projeto testável.

### Módulos de domínio

| Módulo | Responsabilidade |
|---|---|
| **Accounts** | Contas, login, perfil global, títulos e medalhas (globais, fora dos mundos). |
| **Worlds** | Lobby, criação, status, calendário da temporada, fim e hall da fama. |
| **Map/Provinces** | Províncias, fronteiras, litoral, índices, prédios e cotas diárias. |
| **Players** | Jogador por mundo: nível, XP, HP, dinheiro, cidadania e localização. |
| **Economy** | Trabalho, fábricas, salários, recursos e virada do dia. |
| **Skills** | Quatro habilidades, upgrade único com timer, teto da temporada. |
| **Politics** | Países, partidos, eleições, parlamento, leis e gabinete. |
| **Military/War** | Quartel, unidades, vagas, guerras, dano acumulado, rebelião e independência. |
| **Press** | Artigos, votos ponderados, jornais e prêmio diário. |
| **Market** | Ofertas por recurso, compra parcial, embargo e transferências. |
| **Chat/Notifications** | Canais, mensagens, moderação e notificações. |
| **Realtime Gateway** | Sincronização de estado e notificações para os clientes. |

## Arquitetura multi-mundo (alvo)

Um mundo é uma linha na tabela `world`, e **todo dado de jogo leva uma coluna
`world_id`**: abrir um servidor novo é criar o registro e copiar o mapa, sem
mexer nos outros. Coluna em vez de schema por mundo porque as migrações do
Flyway rodam uma vez só, o JPA não precisa trocar de schema e o código atual
já funciona assim com `match_id`. Contas, perfil e conquistas ficam em tabelas
globais e acompanham o jogador entre temporadas.

O cliente fala com o lobby para escolher o mundo e depois com a API daquele
mundo; o agendador roda as regras de tempo (virada do dia, fim de guerra,
eleições).

### Modelo de dados por mundo

| Tabela | Campos principais | Observação |
|---|---|---|
| `world` | id, nome, início, fim, status | Global; um registro por temporada |
| `player` | id, account_id, nível, xp, hp, dinheiro, diamantes, cidadania, localização | Um por conta por mundo |
| `skill` | player_id, tipo, nível, upgrade_termina_em | Só um upgrade ativo por jogador |
| `province` | id, nome, país, índices, cotas do dia, paz_até | 24 províncias do Nordeste |
| `building` | province_id, tipo, quantidade | Índice recalculado na virada do dia |
| `factory` | id, dono, província, tipo, nível, salário, caixa | Cota da província limita a produção |
| `country` | id, nome, forma de governo, tesouro, impostos, felicidade, fronteiras | Felicidade calculada |
| `party`, `party_member` | ideologia, cargos, tesouro, prédios | Um chefe de Estado por partido |
| `election`, `vote` | tipo, abre_em, fecha_em; eleitor, candidato | Voto imutável e público |
| `law`, `law_vote` | tipo, parâmetros (JSON), regra de maioria, fecha_em | Maioria vem do tipo da lei |
| `war`, `war_hit` | atacante, defensor, província, tipo, fim; jogador, lado, dano | Vencedor = maior soma de dano |
| `article`, `article_vote` | autor, idioma, texto; eleitor, peso | Peso pelo nível do eleitor |
| `market_listing` | vendedor, recurso, preço, quantidade | Uma oferta ativa por recurso |

### Como os ticks funcionam

- Tudo que tem prazo guarda um `termina_em`; o agendador busca o que venceu e
  aplica a regra, em vez de rodar um loop por segundo.
- A virada do dia zera cotas, paga salários, recalcula índices e escolhe o
  artigo do dia, numa única transação por mundo.
- O HP não precisa de tick: é calculado na leitura a partir do último valor
  salvo e do tempo passado.

### Tempo, eventos e idempotência

Evitar depender de um processo contínuo por jogador conectado.

- Persistir timestamps de início e conclusão de ações.
- Persistir o último instante de produção/consumo aplicado.
- Ao processar uma entidade, calcular o tempo transcorrido e aplicar somente os efeitos ainda não processados.
- Usar tarefas agendadas para ações que precisam ser resolvidas no horário.
- Registrar eventos críticos de forma transacional sempre que possível.
- Garantir idempotência: executar novamente um evento não pode duplicar produção, cobrança, movimento, combate ou recompensa.

### Segurança e autoridade

- Cliente nunca define saldo, propriedade, conclusão ou vencedor.
- Validar toda ordem no servidor: mundo, dono, saldo, HP, cota, nível, cargo, prazo e fase da temporada.
- Proteger operações simultâneas de estoque para impedir gastos duplicados.
- Registrar histórico de operações econômicas, militares e diplomáticas.
- Não confiar em timers ou relógios enviados pelo navegador.

## Contrato da API HTTP

Todas as rotas da aplicação ficam sob `/api/v1`. O corpo é sempre JSON.

| Método e rota | Uso | Sucesso |
|---|---|---|
| `GET /api/v1/health` | Verifica se o Backend está ativo. | `200` com `status`, `service`, `version` |
| `POST /api/v1/metadata` | Grava um par chave/valor de teste. | `201` |
| `GET /api/v1/metadata/{key}` | Lê um par chave/valor. | `200` |
| `GET /api/v1/rooms/{roomId}` | Estado oficial de uma sala de teste. | `200` |
| `POST /api/v1/rooms/{roomId}/commands` | Envia um comando para a sala (exige identificação). | `201` aplicado, `200` reenvio |
| `GET /api/v1/rooms/{roomId}/commands/{commandId}` | Consulta o resultado de um comando. | `200` |
| `GET /api/v1/players/me` | Jogador do token enviado (exige identificação). | `200` com `id`, `name` |
| `GET /api/v1/matches?status=OPEN` | Lista partidas (filtro opcional por `OPEN`, `STARTED`, `FINISHED`). | `200` |
| `GET /api/v1/matches/{id}` | Partida com participantes e nações (livres ou de quem). | `200` |
| `POST /api/v1/matches` | Cria partida: `{ commandId, scenarioId, name? }` (exige identificação). | `201` criada, `200` reenvio |
| `POST /api/v1/matches/{id}/participants` | Entra escolhendo nação: `{ commandId, nationId }` (exige identificação). | `201` entrou, `200` reenvio |
| `POST /api/v1/matches/{id}/start` | Inicia a partida e aplica a posição inicial: `{ commandId }` (só quem criou). | `201` iniciou, `200` reenvio |
| `GET /api/v1/matches/{id}/state` | Estado territorial: dono, unidades e estoque de cada província (só participantes). | `200` |
| `GET /api/v1/matches/{id}/events` | Histórico em ordem (participantes e quem criou). | `200` |
| `GET /api/v1/rules` | Regras de economia e construções em vigor (custos, tempos em segundos já com `GAME_SPEED` aplicado, produção). | `200` |
| `GET /api/v1/scenarios` | Lista os cenários carregados. | `200` |
| `GET /api/v1/scenarios/{id}` | Cenário completo: `scenario` (conteúdo de `scenario.json`), `buildingSlots` e `geometry` (GeoJSON). Envia `ETag`; com `If-None-Match` igual responde `304`. | `200` |
| `GET /api/v1/scenarios/{id}/provinces/{provinceId}/neighbours` | Vizinhos de uma província. | `200` |
| `GET /api/v1/scenarios/{id}/adjacency?from=&to=` | Se duas províncias fazem fronteira. | `200` com `adjacent` |
| `GET /api/v1/scenarios/{id}/routes?from=&to=` | Menor rota terrestre, em número de fronteiras. | `200` com `provinces` e `borders` |

Erros seguem sempre o mesmo formato e nunca expõem stack traces:

```json
{
  "timestamp": "2026-11-15T16:00:00Z",
  "status": 400,
  "code": "INVALID_COMMAND",
  "message": "Comando inválido",
  "path": "/api/v1/rooms/dev/commands",
  "fields": { "payload.amount": "deve estar entre 1 e 100" }
}
```

| Status | `code` | Quando |
|---|---|---|
| 400 | `VALIDATION_ERROR`, `INVALID_COMMAND`, `MALFORMED_REQUEST` | Dados inválidos ou JSON ilegível. `fields` detalha cada campo. |
| 401 | `UNAUTHENTICATED` | Ordem sem token de jogador ou com token inválido. Vem com `WWW-Authenticate: Bearer`. |
| 404 | `NOT_FOUND` | Rota, sala, comando ou chave inexistente. |
| 405 | `METHOD_NOT_ALLOWED` | Método HTTP não suportado na rota. |
| 422 | `NO_ROUTE` | Não existe rota terrestre entre as províncias pedidas. |
| 403 | `NOT_MATCH_CREATOR`, `NOT_PARTICIPANT` | Ação reservada a quem criou ou leitura reservada a participantes. |
| 409 | `NATION_TAKEN`, `MATCH_FULL`, `MATCH_NOT_OPEN`, `ALREADY_JOINED`, `NOT_ENOUGH_PLAYERS` | Regra da partida impede a ação. |
| 409 | `COMMAND_CONFLICT`, `CONFLICT` | `commandId` reutilizado com outra intenção ou conflito de gravação. |
| 500 | `INTERNAL_ERROR` | Erro inesperado; o detalhe fica só no log do servidor. |

O CORS libera apenas as origens de `CORS_ALLOWED_ORIGINS` (padrão
`http://localhost:5173`), nos métodos `GET` e `POST`. Coringas (`*`) são
recusados no startup.

## Cenários (mapa)

No startup, `ScenarioCatalog` lê todos os `data/scenarios/*/scenario.json` do
classpath (o Maven copia `Backend/data` para dentro do jar), valida cada um e
grava a definição nas tabelas `scenario_*` (migration `V3`).

- **Validação:** campos desconhecidos (inclusive `buildings` e `roads`), ids
  repetidos, conexões inválidas, grafo desconexo, estados com menos de 2 ou mais
  de 3 províncias, regras de nação e falta de geometria. Um cenário inválido
  **impede o startup**, com a lista de problemas e o arquivo de origem.
- **Idempotência:** o cenário é gravado com o hash SHA-256 do seu conteúdo. Se
  o hash não mudou, o banco não é tocado. Se mudou, a definição é substituída.
- **Espaços de construção:** são regra do jogo (`BuildingSlots`: 3 por
  província, 4 nas capitais), calculados pelo servidor e gravados junto da província.
- **Geometria:** não vai para o banco, porque é apresentação. A API serve a
  geometria a partir do arquivo.
- **Consultas:** `ProvinceGraph` responde vizinhos, adjacência e menor rota.
  É a base para movimento e abastecimento.

Quando partidas passarem a referenciar províncias (#18), substituir um cenário
usado por partidas exigirá um novo `id` de cenário.

## Partidas (código atual)

> Vira `World`/`Player`/`Province` na Etapa 0.

Uma partida é criada a partir de um cenário carregado e tem estado próprio
(tabelas `matches`, `match_participants`, `match_commands`, migration `V5`).

- **Status:** `OPEN` aceita jogadores; `STARTED` e `FINISHED` recusam entradas
  com `MATCH_NOT_OPEN`. O início da partida chega com a posição inicial (#19).
- **Vagas:** uma por nação do cenário (`maxPlayers`). Cada jogador entra uma vez
  e escolhe uma nação livre. O banco garante isso com chave primária
  `(match_id, player_id)`, `UNIQUE (match_id, nation_id)` e chave estrangeira
  para `scenario_nations`. A partida é bloqueada (`FOR UPDATE`) durante a
  entrada, então duas escolhas simultâneas da mesma nação não passam.
- **Idempotência:** criar e entrar são comandos com `commandId`, gravados em
  `match_commands`. Um reenvio devolve `DUPLICATE` com o estado atual; usar o
  mesmo `commandId` com outra intenção ou por outro jogador gera `409`.
- **Início e posição inicial:** quem criou a partida a inicia (`POST .../start`),
  com ao menos `application.match.min-players-to-start` jogadores. Na mesma
  transação, `InitialPosition` cria o estado territorial (`match_provinces`,
  `match_units`, `match_province_stocks`, migration `V6`):
  - cada nação com jogador recebe suas três províncias iniciais, com duas
    infantarias básicas em cada uma (seis por jogador);
  - o estoque inicial vai para cada província inicial, porque **o estoque é
    local por província**; o total por nação é igual;
  - as demais províncias, inclusive as de nações sem jogador, ficam neutras com
    uma pequena guarnição e sem estoque;
  - nenhuma construção ou estrada.

  Os valores ficam em `application.match` e são **provisórios para teste**.
- **Tempo real:** a conexão WebSocket entra no canal da partida com
  `JOIN_MATCH` (só participantes) e recebe `MATCH_STATE` com `{ match, state }`.
  Toda mudança confirmada no banco (entrada de jogador, início) publica
  `MatchChanged`; depois do commit, `MatchStateBroadcaster` envia o estado
  completo a todos os participantes conectados. A leitura roda em transação
  nova. A lista de partidas do lobby se atualiza sozinha a cada 10 s.
- **Histórico:** cada mudança de estado grava exatamente um evento em
  `match_events` (migration `V7`), na mesma transação da mudança. Os eventos
  são `MATCH_CREATED`, `PLAYER_JOINED` (com a nação) e `MATCH_STARTED`. A
  ordem vem de `seq`, que é seguro porque a partida está bloqueada durante a
  mudança. Reenvios e comandos recusados não geram evento, e os dados nunca
  incluem tokens.
- **Cenário em uso:** se o conteúdo de um cenário mudar e ele já tiver
  partidas, o Backend **não sobe** e pede um novo `id` de cenário, porque as
  partidas dependem das províncias e nações originais.

### Relógio econômico

> Será reaproveitado como agendador da virada do dia e dos prazos.

A economia avança em ciclos (60 min, de `game-rules.json`), processados pelo
servidor com ou sem jogadores conectados.

- Cada partida `STARTED` guarda `next_economy_cycle_at`. O primeiro ciclo vence
  um ciclo após o início.
- Uma tarefa agendada verifica a cada minuto, ou a cada ciclo se `GAME_SPEED`
  deixar o ciclo mais curto, quais partidas têm ciclo vencido. Cada partida é
  processada na própria transação com a linha bloqueada (`FOR UPDATE`), então
  dois processamentos simultâneos, mesmo em instâncias diferentes, nunca
  aplicam o mesmo ciclo duas vezes.
- Cada ciclo aplicado recebe o horário em que venceu, não o do processamento.
  Cada etapa implementa `EconomyCycleStep`; hoje nenhuma está registrada.
- Depois de o servidor ficar desligado, recupera até `maxCatchUpCycles` (24)
  ciclos perdidos; os mais antigos são descartados e contados em
  `economy.skippedCycles`.
- `MatchView.economy` traz `cycles`, `skippedCycles` e `nextCycleAt`, e é nulo
  antes do início.
- Todo cálculo de tempo usa o `Clock` do servidor, e os testes o substituem
  por um relógio controlado.

## Identificação de jogadores (provisória)

O protótipo **não tem contas**. Existem jogadores de teste configurados no
Backend (`application.players.test-players`), cada um com um token definido
por variável de ambiente (`PLAYER_1_TOKEN`, `PLAYER_2_TOKEN`) ou em
`application-local.yml`. Nenhum token real é versionado; só o perfil `test` tem
tokens fixos, usados pelos testes automatizados.

- **HTTP:** `Authorization: Bearer <token>`. Rotas de ordem usam `@CurrentPlayer`;
  sem token válido, a resposta é `401 UNAUTHENTICATED`. Leituras públicas
  (health, mapa) não exigem identificação.
- **WebSocket:** navegadores não enviam cabeçalhos no handshake, então a
  identificação é a mensagem `AUTHENTICATE`. Sem ela, `JOIN_ROOM`, `LEAVE_ROOM`
  e `COMMAND` são recusados. Três tokens inválidos seguidos fecham a conexão,
  e uma conexão não pode trocar de jogador.
- **O jogador sempre vem do token**, nunca do corpo da mensagem: um campo
  `playerId` enviado pelo cliente é ignorado. Cada comando registra o
  `player_id` de quem o enviou, e reutilizar o `commandId` de outro jogador
  gera `409`.
- Tokens precisam ter ao menos 16 caracteres e ser diferentes entre si. Ficam
  em memória só como hash SHA-256 e nunca vão para o log. Jogador com token
  vazio fica desativado.
- **Frontend:** o token é digitado na tela e guardado por aba
  (`sessionStorage`), então duas abas podem ser dois jogadores.

Quando houver contas de verdade, `PlayerDirectory` e `CurrentPlayerArgumentResolver`
são os pontos a substituir.

## Comandos e idempotência

O cliente nunca grava estado: ele envia **comandos** (intenções) e o servidor
decide o resultado. Não existe rota que altere o estado de uma sala
diretamente, e campos extras no comando (por exemplo `counter`) são ignorados.

```json
{
  "commandId": "8d0c7a2e-5b8e-4c3f-9f0a-2a7d6c1e9b44",
  "type": "INCREMENT_COUNTER",
  "payload": { "amount": 1 }
}
```

- `commandId` é um UUID gerado pelo cliente. Reenviar o mesmo `commandId` (por
  queda de rede, clique duplo ou reconexão) devolve o resultado já gravado com
  `status: "DUPLICATE"` e não reaplica o efeito.
- Reutilizar um `commandId` com outra sala, tipo ou conteúdo gera `409`.
- A sala é bloqueada (`SELECT ... FOR UPDATE`) durante o comando; o efeito e o
  registro em `processed_commands` são gravados na mesma transação.
- `processed_commands` persiste `processed_at` e o estado resultante, então a
  proteção contra reprocessamento continua valendo após reinicializações.
- A sala `dev` é criada pela migration `V2` e serve como sala de teste da
  Sprint 1. O único comando por enquanto é `INCREMENT_COUNTER`, com `amount`
  inteiro entre 1 e 100.

## Contrato do WebSocket

Endpoint: `ws://<host>:8080/ws` (`VITE_WS_URL` no Frontend). O handshake só é
aceito das origens de `CORS_ALLOWED_ORIGINS`. Mensagens são JSON com no máximo
8 KB.

Cliente → servidor:

```json
{ "type": "JOIN_ROOM", "id": "<id do cliente>", "payload": { "roomId": "dev" } }
```

| `type` | `payload` | Efeito |
|---|---|---|
| `AUTHENTICATE` | `{ "token" }` | Identifica a conexão e recebe `AUTHENTICATED` com `{ "id", "name" }`. Precisa vir antes das mensagens abaixo. |
| `JOIN_ROOM` | `{ "roomId" }` | Entra na sala (sai da anterior) e recebe `ROOM_STATE`. |
| `JOIN_MATCH` | `{ "matchId" }` | Entra no canal da partida (só participantes) e recebe `MATCH_STATE`. |
| `LEAVE_ROOM` | — | Sai da sala e recebe `LEFT_ROOM`. |
| `COMMAND` | comando da seção anterior | Executa na sala atual e recebe `COMMAND_RESULT`. |
| `PING` | — | Recebe `PONG`. |

Servidor → cliente:

```json
{ "type": "ROOM_STATE", "id": "<uuid>", "replyTo": "<id do cliente>", "roomId": "dev",
  "payload": { "roomId": "dev", "counter": 3, "version": 3, "updatedAt": "..." } }
```

| `type` | Quando | `payload` |
|---|---|---|
| `CONNECTED` | Logo após a conexão. | `{ "sessionId" }` |
| `AUTHENTICATED` | Resposta a `AUTHENTICATE` com token válido. | `{ "id", "name" }` do jogador |
| `ROOM_STATE` | Resposta a `JOIN_ROOM` e a **todos** da sala após cada mudança confirmada no banco. | estado da sala |
| `COMMAND_RESULT` | Resposta a `COMMAND`, só para quem enviou. | mesmo corpo do resultado HTTP |
| `MATCH_STATE` | Resposta a `JOIN_MATCH` e, a **todos** os participantes conectados, após cada mudança confirmada. `roomId` é o id da partida. | `{ "match", "state" }` |
| `LEFT_ROOM` | Resposta a `LEAVE_ROOM`. | — |
| `PONG` | Resposta a `PING`. | — |
| `ERROR` | Mensagem rejeitada. | `{ "code", "message", "fields"? }` |

Códigos de `ERROR`: `UNAUTHENTICATED` (sem `AUTHENTICATE` ou token inválido),
`ALREADY_AUTHENTICATED` (tentativa de trocar o jogador da conexão),
`NOT_PARTICIPANT` e `MATCH_NOT_FOUND` (em `JOIN_MATCH`),
`INVALID_MESSAGE` (JSON inválido ou sem `type`),
`UNKNOWN_TYPE`, `NOT_IN_ROOM`, `ROOM_NOT_FOUND`, `INVALID_COMMAND`,
`COMMAND_CONFLICT`, `INTERNAL_ERROR`. Toda rejeição é registrada no log com o
id da sessão.

`id` identifica cada mensagem; `replyTo` liga uma resposta à mensagem do
cliente. Comandos enviados por HTTP também disparam `ROOM_STATE` para a sala.

**Reconexão:** o cliente reconecta com espera crescente (1 s, 2 s, 4 s... até
10 s), envia `AUTHENTICATE` e de novo o `JOIN_ROOM` ou `JOIN_MATCH` que estava ativo e substitui o que estiver na tela pelo
`ROOM_STATE` recebido. O servidor não guarda estado de jogo na sessão; ela
serve apenas para saber quem recebe as atualizações.

## Ambiente local

O projeto roda localmente, sem Docker, com Java 21, Node.js e npm. O banco
pode ser um PostgreSQL local ou um PostgreSQL gerenciado (Neon, com a conexão
direta e `sslmode=require`): o Backend só depende de `DB_URL`, `DB_USERNAME` e
`DB_PASSWORD`. As configurações locais não são commitadas; os nomes esperados
estão em `application-local.example.yml`.

Para máquinas com pouca memória, o perfil `dev-leve` e os scripts em
`Backend/scripts` rodam uma única JVM limitada, com inicialização preguiçosa e
pool de conexões pequeno. O passo a passo está em
`04_GUIA_DESENVOLVIMENTO_LOCAL.md`.

## Organização inicial

- `Backend/`: aplicação Spring Boot, domínio, persistência e WebSocket.
- `Frontend/`: aplicação React/Vite, componentes, telas e cliente WebSocket.
- `Backend/data/`: dados configuráveis do mapa e regras do jogo; formato e fontes em `Backend/data/README.md`.
- `tools/mapdata/`: scripts para gerar e validar os dados do mapa.
- `Docs/`: regras do jogo, direção de desenvolvimento, arquitetura e guia local.

O Maven deve estar instalado localmente e disponível no `PATH`. Os comandos
do Backend usam `mvn` diretamente.

O PostgreSQL é o banco de produção/desenvolvimento local. O perfil `test` usa
um banco H2 em memória apenas para testes automatizados rápidos; a migration
do PostgreSQL continua versionada separadamente em `src/main/resources`.

As migrations do schema são gerenciadas pelo Flyway. O Backend não deve criar
ou alterar tabelas automaticamente via Hibernate.

## Portão da Etapa 0

1. Criar um mundo pelo lobby.
2. Entrar nele com duas contas diferentes.
3. Ver o mapa SVG colorido pelo país dono.
4. Abrir o painel de uma província.
