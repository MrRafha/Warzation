# WARZATION — ARQUITETURA E STACK

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Arquitetura alvo do mundo persistente por temporadas. A seção 9 descreve o protótipo de partidas que existe hoje no código e será migrado na Etapa 0.

---

## 1. Stack

| Área | Tecnologia |
|---|---|
| Backend | Java 21 + Spring Boot + Maven instalado localmente |
| Frontend | React + TypeScript + Vite |
| Banco de dados | PostgreSQL (local ou Neon); H2 só nos testes |
| Migrations | Flyway |
| Tempo real | WebSocket |
| Versionamento | Git + GitHub, CI no GitHub Actions |
| Ambiente | Instalação local, sem Docker |

---

## 2. Princípios

- **Servidor autoritativo:** o cliente envia comandos; o servidor valida e decide saldo, propriedade, conclusão e vencedor.
- **Comandos idempotentes:** todo comando tem `commandId`; reenvio devolve o resultado gravado sem reaplicar.
- **Tempo por prazo:** tudo que tem prazo guarda um `termina_em`; um agendador processa o que venceu. Não existe loop por segundo nem processo por jogador conectado.
- **Valores derivados na leitura:** HP, felicidade e preço exibido são calculados quando lidos, a partir do último valor salvo e do tempo passado.
- **Dados fora do código:** regras em `Backend/data/rules/game-rules.json`, mapa em `Backend/data/scenarios`.
- **Log de eventos:** toda mudança importante grava um evento na mesma transação.

---

## 3. Multi-mundo

Um mundo é uma linha na tabela `world`, e **toda tabela de jogo leva `world_id`**. Abrir um servidor novo é criar o registro e copiar o mapa do cenário.

Escolhemos coluna em vez de um schema por mundo porque:

- as migrations do Flyway rodam uma vez só;
- o JPA não precisa trocar de schema por requisição;
- o código atual já funciona assim com `match_id`;
- consultas entre mundos (perfil global, hall da fama) ficam simples.

Índices compostos começam por `world_id`. Se um dia um mundo precisar de isolamento físico, dá para particionar as tabelas grandes por `world_id` sem mudar o código.

Tabelas **globais** (sem `world_id`): `account`, `world`, `account_title`, `season_result`.

---

## 4. Módulos

| Módulo | Responsabilidade |
|---|---|
| **Accounts** | Conta, login, perfil global, títulos, medalhas |
| **Worlds** | Ciclo de vida do mundo, calendário, entrada e saída, hall da fama |
| **Map** | Cenário, províncias, adjacência, litoral, depósitos |
| **Players** | Jogador no mundo, nível, XP, HP, cidadania, localização, viagem |
| **Economy** | Fábricas, trabalho, recursos, cotas, impostos, tesouros |
| **Skills** | Habilidades, fila de upgrade |
| **Provinces** | Prédios, índices, governador, felicidade da província |
| **Politics** | Países, formas de governo, partidos, eleições, parlamento, leis, gabinete |
| **Military** | Quartel, unidades, vagas, guerras, ataques, rebelião, independência |
| **Press** | Artigos, votos, jornais, comentários, prêmio diário |
| **Market** | Ofertas, compras, embargo, histórico, transferências |
| **Social** | Chats, mensagens, notificações, moderação |
| **Scheduler** | Prazos vencidos, virada do dia, recuperação após desligamento |
| **Realtime** | WebSocket, canais por mundo, país, partido e jogador |
| **Admin** | Log, fila de antiabuso, sanções |

---

## 5. Modelo de dados

Todas as tabelas abaixo, exceto as globais, têm `world_id`.

| Tabela | Campos principais | Observação |
|---|---|---|
| `account` | id, nome, e-mail, provedor, criado_em | Global |
| `world` | id, nome, cenário, status, abre_em, termina_em, max_jogadores | Global |
| `player` | id, account_id, nível, xp, hp, hp_em, dinheiro, diamantes, pílulas, cidadania, localização, partido | Único por (`world_id`, `account_id`) |
| `skill` | player_id, tipo, nível | 4 linhas por jogador |
| `skill_upgrade` | player_id, tipo, nível_alvo, termina_em | Único por jogador: só um ativo |
| `country` | id, nome, forma de governo, tesouro, impostos, fronteira aberta, chefe de Estado | Nasce dos estados do cenário |
| `province` | id, país, governador, imposto, paz_até | Copiada do cenário ao abrir o mundo |
| `province_quota` | province_id, recurso, dia, usado, limite | Zera na virada do dia |
| `building` | province_id, tipo, quantidade | Índice recalculado na virada |
| `province_index` | province_id, tipo, valor | Ranking 0–10 dentro do mundo |
| `factory` | id, dono, província, recurso, nível, salário, caixa | |
| `inventory` | player_id, recurso, quantidade | |
| `party`, `party_member` | nome, país, ideologia, tesouro; cargo | |
| `election`, `ballot`, `election_vote` | tipo, país, abre_em, termina_em; listas; eleitor, escolha | Voto imutável |
| `seat` | país, player_id, partido, eleição | |
| `law`, `law_vote` | tipo, país, parâmetros (JSON), maioria, termina_em; voto | |
| `cabinet_post` | país, cargo, player_id | |
| `unit_stack` | player_id, tipo, quantidade | Vagas = soma das quantidades |
| `war`, `war_hit` | tipo, atacante, defensor, província, prepara_até, termina_em; jogador, lado, dano | Vencedor pela soma no fim |
| `article`, `article_vote`, `article_comment` | autor, jornal, idioma, título, texto; eleitor, peso | |
| `newspaper`, `newspaper_member` | dono, nome; cargo | |
| `market_listing`, `market_trade` | vendedor, recurso, preço, quantidade; comprador | Uma oferta ativa por recurso por jogador |
| `embargo` | país, país_alvo | |
| `chat_message`, `private_message` | canal, autor, texto | Guardado 30 dias |
| `notification` | player_id, tipo, dados, lida | |
| `world_event` | seq, tipo, dados, criado_em | Log de eventos (hoje `match_events`) |
| `processed_command` | command_id, player_id, tipo, resultado | Idempotência |

---

## 6. Tempo e agendador

### 6.1 Prazos

Tudo que termina no futuro grava `termina_em`: upgrade de habilidade, viagem, eleição, lei, preparação e fim de guerra, paz da província, calendário do mundo.

- Uma tarefa agendada busca, a cada minuto, o que venceu, em ordem de `termina_em`.
- Cada prazo é processado na própria transação, com a linha bloqueada (`FOR UPDATE SKIP LOCKED`), então duas instâncias nunca aplicam o mesmo prazo.
- O efeito usa o horário em que venceu, não o do processamento.
- Depois de o servidor ficar desligado, tudo que venceu é processado na ordem certa na volta.
- Toda leitura do jogador também verifica os próprios prazos vencidos, para a tela nunca mostrar um upgrade "atrasado".

### 6.2 Virada do dia

À meia-noite do servidor (UTC−3), para cada mundo em andamento, numa transação por mundo:

1. zera as cotas das províncias;
2. recalcula os índices pelo ranking de prédios;
3. cobra a taxa de fronteira fechada;
4. paga o prêmio da imprensa;
5. reinicia as missões diárias;
6. avança o calendário da temporada.

A reutilização vem de `EconomyClock` e `EconomyScheduler`, que já implementam ciclos com recuperação.

### 6.3 Valores derivados

- **HP:** `min(100, hp_salvo + regen × minutos_desde(hp_em) / 6)`. Gravado só quando muda por ação.
- **Felicidade:** calculada das leis de imposto e das guerras abertas.
- **Preço exibido:** média das 10 ofertas mais baratas, com cache curto.

### 6.4 Velocidade de teste

`GAME_SPEED` divide todos os prazos. Com `GAME_SPEED=60`, uma temporada de 45 dias roda em 18 horas.

---

## 7. Segurança e autoridade

- O jogador vem sempre do token, nunca do corpo da mensagem.
- Toda ordem é validada no servidor: dinheiro, HP, localização, cidadania, cargo, prazo, lei.
- Operações que gastam saldo bloqueiam a linha do jogador (`FOR UPDATE`) e gravam o efeito e o `processed_command` na mesma transação.
- Compras no mercado bloqueiam a oferta.
- Limite de comandos por minuto por conta.
- O cliente não envia horários; o servidor usa o `Clock` próprio.

---

## 8. Contratos alvo

### 8.1 HTTP

Todas as rotas sob `/api/v1`, JSON, com o mesmo formato de erro da seção 9. Rotas de mundo levam o id no caminho.

| Rota | Uso |
|---|---|
| `GET /worlds` | Lista mundos (abertos, em andamento, encerrados) |
| `POST /worlds/{w}/join` | Entra escolhendo país |
| `GET /worlds/{w}/me` | Estado do jogador (HP já calculado) |
| `GET /worlds/{w}/map` | Donos das províncias e geometria (com `ETag`) |
| `GET /worlds/{w}/provinces/{p}` | Painel da província |
| `POST /worlds/{w}/commands` | Todo comando de jogo: `{ commandId, type, payload }` |
| `GET /worlds/{w}/countries/{c}` | País, governo, leis em votação |
| `GET /worlds/{w}/wars` | Guerras abertas e placar |
| `GET /worlds/{w}/press` | Artigos por idioma e período |
| `GET /worlds/{w}/market/{recurso}` | Ofertas e histórico |
| `GET /worlds/{w}/events` | Log de eventos público |

Tipos de comando por etapa: `WORK`, `OPEN_FACTORY`, `SET_SALARY`, `START_SKILL_UPGRADE`, `TRAVEL`, `BUILD` (Etapa 1); `FOUND_PARTY`, `JOIN_PARTY`, `VOTE`, `PROPOSE_LAW`, `VOTE_LAW`, `APPOINT`, `REQUEST_CITIZENSHIP` (Etapa 2); `RECRUIT`, `DISBAND`, `ATTACK`, `SIGN_INDEPENDENCE` (Etapa 3); `PUBLISH_ARTICLE`, `VOTE_ARTICLE`, `CREATE_LISTING`, `BUY`, `TRANSFER` (Etapa 4).

### 8.2 WebSocket

- `AUTHENTICATE` e depois `JOIN_WORLD { worldId }`.
- O servidor inscreve a conexão nos canais do jogador: mundo, país, partido e pessoal.
- Mensagens do servidor: `WORLD_STATE`, `PLAYER_STATE`, `NOTIFICATION`, `CHAT_MESSAGE`, `MAP_CHANGED`, `WAR_SCORE`, `COMMAND_RESULT`.
- Reconexão igual à de hoje: espera crescente e novo `JOIN_WORLD`.

---

## 9. Implementação atual (protótipo de partidas)

> O que segue descreve o código que existe hoje: salas de teste, partidas com 2 a 6 nações e relógio econômico em ciclos, ainda sem etapas (a produção e a falta de comida do PR #39 foram revertidas). Continua válido até a Etapa 0 terminar. Ao migrar, atualize esta seção.

### 9.1 Migração para o modelo novo

| Hoje | O que fazer | Vira |
|---|---|---|
| Cenário, `scenario_*`, `tools/mapdata` | Reaproveitar | Mapa do mundo |
| `MapScreen`, `ProvincePanel`, `projection` | Reaproveitar e simplificar | Mapa SVG clicável |
| `RealtimeSender`, broadcasters, `RoomSessionRegistry` | Reaproveitar | Canais por mundo, país, partido e jogador |
| `ProcessedCommand` | Reaproveitar | Idempotência de todos os comandos |
| `EconomyClock`, `EconomyScheduler`, `EconomyCycleStep` | Reaproveitar | Virada do dia e agendador de prazos |
| `MatchEventLog`, `match_events` | Reaproveitar | `world_event` |
| Validação do `game-rules.json` | Reaproveitar | Regras v0 |
| Tokens de jogador de teste | Manter até a Etapa 5 | `account` com login real |
| `Match` | Transformar | `World` |
| `MatchParticipant` | Transformar | `Player` |
| `MatchProvince` | Transformar | `Province` com `country` |
| `MatchProvinceStock` | Transformar | `province_quota` |
| `Room`, `RoomCommand`, `devRoom` | Descartar | Lobby de mundos |
| `MatchUnit` (pilhas no mapa) | Descartar | `unit_stack` no quartel do jogador |
| Nações de teste, eras e construções antigas do `game-rules.json` | Descartar | — |

Migrations novas não editam as antigas: criam as tabelas novas e removem as descartadas.

### Contrato da API HTTP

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
| `GET /api/v1/accounts/me` | Conta do token e o mundo ativo dela (exige identificação). | `200` com `id`, `name`, `activeWorldId` |
| `GET /api/v1/worlds?status=OPEN` | Lista mundos (filtro opcional por status), do mais novo ao mais antigo. | `200` |
| `GET /api/v1/worlds/{id}` | Mundo com dia da temporada, vagas e população de cada país. | `200` |
| `POST /api/v1/worlds` | Abre mundo: `{ commandId, scenarioId, name? }` (exige identificação; provisório até o admin). | `201` aberto, `200` reenvio |
| `POST /api/v1/worlds/{id}/join` | Entra com cidadania: `{ commandId, countryId }` (exige identificação). | `201` entrou, `200` reenvio |
| `POST /api/v1/worlds/{id}/leave` | Sai do mundo: `{ commandId }` (exige identificação). | `201` saiu, `200` reenvio |
| `GET /api/v1/worlds/{id}/me` | Estado do próprio jogador (só jogadores ativos). | `200` |
| `GET /api/v1/worlds/{id}/map` | País dono de cada província; a geometria vem de `/scenarios/{id}`. | `200` |
| `GET /api/v1/worlds/{id}/provinces/{provinceId}` | Painel da província: país, terreno, litoral, depósitos, jogadores nela. | `200` |
| `GET /api/v1/worlds/{id}/events` | Log de eventos do mundo, público. | `200` |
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
| 403 | `NOT_IN_WORLD` | Ação ou leitura reservada a jogadores ativos do mundo. |
| 409 | `WORLD_NOT_OPEN`, `REGISTRATION_CLOSED`, `WORLD_FULL`, `ALREADY_JOINED`, `ACTIVE_IN_OTHER_WORLD`, `CITIZENSHIP_LOCKED` | Regra do mundo impede a entrada. |
| 409 | `NATION_TAKEN`, `MATCH_FULL`, `MATCH_NOT_OPEN`, `ALREADY_JOINED`, `NOT_ENOUGH_PLAYERS` | Regra da partida impede a ação. |
| 409 | `COMMAND_CONFLICT`, `CONFLICT` | `commandId` reutilizado com outra intenção ou conflito de gravação. |
| 500 | `INTERNAL_ERROR` | Erro inesperado; o detalhe fica só no log do servidor. |

O CORS libera apenas as origens de `CORS_ALLOWED_ORIGINS` (padrão
`http://localhost:5173`), nos métodos `GET` e `POST`. Coringas (`*`) são
recusados no startup.

### Cenários (mapa)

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

### Mundos (Etapa 0, em andamento)

Convivem com as partidas até elas serem removidas. Tabelas em `V10__create_worlds.sql`:
`accounts`, `worlds`, `world_countries`, `world_provinces`, `world_players`,
`world_commands` e `world_events`.

- **Contas:** por enquanto, uma por jogador de teste, criada no primeiro
  comando. `accounts.active_world_id` garante **um mundo ativo por conta**; a
  linha da conta é bloqueada (`FOR UPDATE`) em toda entrada e saída.
- **Abrir mundo:** cada estado do cenário vira um país, dono das suas
  províncias. Vagas, duração da temporada e do cadastro vêm da seção `world`
  do `game-rules.json`. Com `GAME_SPEED`, as datas encolhem na mesma proporção;
  o dia da temporada é calculado das datas gravadas.
- **Entrar:** só com o mundo `OPEN` e antes de `registrationEndsAt`, com vaga
  livre. O jogador começa no nível 1, com HP máximo e o dinheiro inicial, na
  primeira província do país (até o cenário ter capitais por estado). O mundo é
  bloqueado durante a entrada, então duas entradas simultâneas não estouram as
  vagas.
- **Sair e voltar:** sair libera a conta para outro mundo e guarda o
  personagem. Quem volta ao mesmo mundo recupera o personagem e precisa manter
  a cidadania (`CITIZENSHIP_LOCKED`).
- **Idempotência e histórico:** criar, entrar e sair são comandos com
  `commandId` (`world_commands`), e cada mudança grava um evento em
  `world_events` (`WORLD_CREATED`, `PLAYER_JOINED`, `PLAYER_LEFT`).
- **Tempo real:** `JOIN_WORLD { worldId }` (só jogadores ativos) responde
  `WORLD_STATE` com `{ world, map }`, que é reenviado a todo o canal depois de
  cada entrada ou saída confirmada.

### Partidas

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

#### Relógio econômico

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
  As etapas (produção, consumo, obras) implementam `EconomyCycleStep`.
- Depois de o servidor ficar desligado, recupera até `maxCatchUpCycles` (24)
  ciclos perdidos; os mais antigos são descartados e contados em
  `economy.skippedCycles`.
- `MatchView.economy` traz `cycles`, `skippedCycles` e `nextCycleAt`, e é nulo
  antes do início.
- Todo cálculo de tempo usa o `Clock` do servidor, e os testes o substituem
  por um relógio controlado.

### Identificação de jogadores (provisória)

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

### Comandos e idempotência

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

### Contrato do WebSocket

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
| `JOIN_WORLD` | `{ "worldId" }` | Entra no canal do mundo (só jogadores ativos) e recebe `WORLD_STATE`. |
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
| `WORLD_STATE` | Resposta a `JOIN_WORLD` e, a **todos** no canal, após cada entrada ou saída confirmada. `roomId` é o id do mundo. | `{ "world", "map" }` |
| `MATCH_STATE` | Resposta a `JOIN_MATCH` e, a **todos** os participantes conectados, após cada mudança confirmada. `roomId` é o id da partida. | `{ "match", "state" }` |
| `LEFT_ROOM` | Resposta a `LEAVE_ROOM`. | — |
| `PONG` | Resposta a `PING`. | — |
| `ERROR` | Mensagem rejeitada. | `{ "code", "message", "fields"? }` |

Códigos de `ERROR`: `UNAUTHENTICATED` (sem `AUTHENTICATE` ou token inválido),
`ALREADY_AUTHENTICATED` (tentativa de trocar o jogador da conexão),
`NOT_PARTICIPANT` e `MATCH_NOT_FOUND` (em `JOIN_MATCH`),
`NOT_IN_WORLD` e `WORLD_NOT_FOUND` (em `JOIN_WORLD`),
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


## 10. Ambiente e organização

O projeto roda localmente, sem Docker, com Java 21, Node.js e npm. O banco
pode ser um PostgreSQL local ou um PostgreSQL gerenciado (Neon, com a conexão
direta e `sslmode=require`): o Backend só depende de `DB_URL`, `DB_USERNAME` e
`DB_PASSWORD`. As configurações locais não são commitadas; os nomes esperados
estão em `application-local.example.yml`.

Para máquinas com pouca memória, o perfil `dev-leve` e os scripts em
`Backend/scripts` rodam uma única JVM limitada, com inicialização preguiçosa e
pool de conexões pequeno. O passo a passo está em
`04_GUIA_DESENVOLVIMENTO_LOCAL.md`.

### Organização inicial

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

