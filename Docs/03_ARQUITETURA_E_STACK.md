# WARZATION — ARQUITETURA E STACK

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Arquitetura alvo do mundo persistente. Na Fase A há um mundo único e sem fim; a temporada existe no código, desligada (`world.seasonEnabled`), para a Fase B. A seção 9 descreve o que já existe no código.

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
| **Social** | Chats, mensagens, moderação; notificações só na Fase B |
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
| `notification` | player_id, tipo, dados, lida | Fase B (o original não tem notificações) |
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
6. (Fase B) avança o calendário da temporada.

O relógio já existe (`DayClock`, ver seção 9): cada item acima entra como uma `DayStep`.

Já implementadas, na ordem: `PartyDay` (inatividade de 14 dias, obra de
prédio concluída, manutenção, salários e diamantes dos membros de elite) e `StateSalaryDay` (salário do Estado em
diamantes). Ambas bloqueiam os partidos, depois todos os jogadores do mundo em
ordem de conta, depois os países, aplicando o calendário político até o
momento da virada.

### 6.3 Valores derivados

- **HP:** `min(100, hp_salvo + regen × minutos_desde(hp_em) / 6)`. Gravado só quando muda por ação.
- **Felicidade:** calculada das leis de imposto e das guerras abertas.
- **Preço exibido:** média das 10 ofertas mais baratas, com cache curto.

### 6.4 Velocidade de teste

`GAME_SPEED` divide todos os prazos. Com `GAME_SPEED=60`, um dia de jogo dura 24 minutos; com `GAME_SPEED=1440`, dura 1 minuto. O máximo é `86400` (dia de 1 s).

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

Tipos de comando por etapa: `WORK`, `OPEN_FACTORY`, `SET_SALARY`, `START_SKILL_UPGRADE`, `TRAVEL`, `BUILD` (Etapa A1); `FOUND_PARTY`, `JOIN_PARTY`, `VOTE`, `PROPOSE_LAW`, `VOTE_LAW`, `APPOINT`, `REQUEST_CITIZENSHIP` (Etapa A2); `RECRUIT`, `DISBAND`, `ATTACK`, `SIGN_INDEPENDENCE` (Etapa A3); `PUBLISH_ARTICLE`, `VOTE_ARTICLE`, `CREATE_LISTING`, `BUY`, `TRANSFER` (Etapa A4).

### 8.2 WebSocket

- `AUTHENTICATE` e depois `JOIN_WORLD { worldId }`.
- O servidor inscreve a conexão nos canais do jogador: mundo, país, partido e pessoal.
- Mensagens do servidor: `WORLD_STATE`, `PLAYER_STATE`, `NOTIFICATION`, `CHAT_MESSAGE`, `MAP_CHANGED`, `WAR_SCORE`, `COMMAND_RESULT`.
- Reconexão igual à de hoje: espera crescente e novo `JOIN_WORLD`.

---

## 9. Implementação atual

> O código implementa a Etapa A0 (contas, mundos, países a partir dos estados, jogadores, mapa por país e virada do dia) e parte da Etapa A1: HP calculado na leitura, pílulas, nível e viagem (migration `V12`), fábricas e trabalho (migration `V14`), habilidades e passivas (migration `V15`), prédios, tesouro da província e carreira acadêmica (migration `V16`) e cota diária de diamantes (migration `V17`). Da Etapa A2: partidos (migration `V18`), eleições com parlamento (migration `V19`) leis com imposto (migration `V20`), gabinete e governadores (migration `V21`) a virada do dia da política (migration `V22`) prédios de partido com mudança de sede (migration `V23`), o início da obra do partido (migration `V24`), usado na barra de progresso das telas, o parlamentarismo com primeiro-ministro, devolução de lei e moção de censura (migration `V25`) a monarquia com herdeiros, prestígio e títulos (migration `V26`) a ditadura (migration `V27`) o chat do país com o anúncio (migration `V28`) as mensagens privadas e de Estado (migration `V29`) a independência por lei com a eleição de fundação (migration `V30`) e as fronteiras com vistos (migration `V31`). Da Etapa A3: o exército do jogador, com principal e reserva (migration `V32`) a guerra de conquista (migration `V33`) a guerra automática com a operação militar (migration `V34`) a revolta (migration `V35`) a guerra de independência (migration `V36`) e o cessar-fogo (migration `V37`). Da Etapa A4: o mercado de recursos (migration `V38`) o embargo com a transferência de dinheiro (migration `V39`) a imprensa com reputação (migration `V40`) os jornais (migration `V41`) os anúncios e salários dos jornais (migration `V42`) a censura, o jornal oficial e a imprensa do partido (migration `V43`) os leilões (migration `V44`). Da Etapa A5: as missões diárias, as tarefas de início e o histórico de XP (migration `V45`). Na Fase A o mundo não tem temporada (migration `V13`). Partidas, salas de teste, nações e as regras antigas de economia foram removidos (migration `V11`). Cada etapa nova atualiza esta seção.

### 9.1 Migração para o modelo novo

| Antes | O que foi feito | Hoje |
|---|---|---|
| Cenário, `scenario_*`, `tools/mapdata` | Reaproveitado; nações trocadas por uma capital por estado | Mapa do mundo |
| `MapScreen`, `ProvincePanel`, `projection` | Reaproveitado e simplificado | Mapa SVG por país |
| `RealtimeSender`, broadcasters, `RoomSessionRegistry` | Reaproveitado | `SessionRegistry`, `WorldStateBroadcaster` (canal por mundo) |
| `ProcessedCommand` | Substituído | `world_commands` (idempotência dos comandos do mundo) |
| `EconomyClock`, `EconomyScheduler`, `EconomyCycleStep` | Transformado | `DayClock`, `DayScheduler`, `DayStep` (virada do dia) |
| `MatchEventLog`, `match_events` | Transformado | `WorldEventLog`, `world_events` |
| Validação do `game-rules.json` | Reaproveitada | Regras v0 (formato 2) |
| Tokens de jogador de teste | Mantidos até a Etapa A5 | `accounts` criadas no primeiro comando |
| `Match`, `MatchParticipant`, `MatchProvince` | Transformados | `World`, `WorldPlayer`, `WorldProvince` com país |
| `MatchProvinceStock` | Removido | `province_quota` na Etapa A1 |
| `Room`, `RoomCommand`, `devRoom` | Removidos | Lobby de mundos |
| `MatchUnit` (pilhas no mapa) | Removido | `unit_stack` no quartel do jogador (Etapa A3) |
| Nações de teste, eras e construções do `game-rules.json` | Removidos | — |

Migrations novas não editam as antigas: `V10` cria as tabelas de mundo, `V11`
remove as de partida, sala e nação, `V12` acrescenta pílulas, viagem e o
argumento das ações em `world_commands`, `V13` deixa a temporada opcional e
`V14` cria as fábricas, o emprego, o armazém e a cota diária, `V15` as
habilidades e passivas, `V16` os prédios, o tesouro da província e a
carreira acadêmica, `V17` a cota diária de diamantes e `V18` os partidos
(`parties`, `party_ledger` e o partido, o cargo e o pedido em `world_players`)
e `V19` as eleições (`elections`, `election_candidates`, `election_votes`,
`parliament_seats` e forma de governo, chefe e tamanho do parlamento em
`world_countries`) e `V20` as leis (`bills`, `bill_votes` e o imposto por tipo
de fábrica em `world_countries`); `V21` o gabinete (`cabinet_members`,
`province_governors` e `academic_requests`, em tabelas próprias para que
nomear alguém não bloqueie linha de jogador nem de província); `V22` a
virada do dia da política (`last_seen_at` em `world_players` e o salário por
cargo em `parties`) e `V23` os prédios de partido (níveis, obra em curso,
total investido, dívida de manutenção e a última mudança de sede em `parties`);
`V24` grava o início da obra (`build_started_at`); `V25` traz o primeiro-ministro
e a última troca de forma em `world_countries` (a coluna da forma cresce para
caber `REPUBLICA_PARLAMENTARISTA`) e a hora da devolução em `bills`; `V26` o
prestígio dinástico, os dois herdeiros e o último voto do monarca em
`world_countries`, e a tabela `noble_titles` (um título por pessoa); `V27` o fim
da última ditadura em `world_countries` (salários pela metade por 7 dias).

### Habilidades (Etapa A1, parte 3)

- As quatro habilidades e as passivas ficam em colunas de `world_players`
  (`skill_*`, `passive_*`), com o upgrade em curso em `upgrade_skill` e
  `upgrade_ends_at`.
- Como a chegada da viagem, o fim do upgrade não tem tarefa agendada: a
  leitura já mostra o nível novo depois de `upgrade_ends_at`, e a próxima ação
  grava. Por isso o upgrade termina no horário certo mesmo com o servidor
  desligado no meio.
- `GET /me` traz `skills`: nível de cada habilidade com custo e tempo do
  próximo (segundos reais, já com `GAME_SPEED`), o upgrade em curso e as
  passivas (pontos, uso, valores e máximos).
- As fórmulas do turno usam conta inteira em pontos-base, sem ponto flutuante.

### Prédios e índices (Etapa A1, parte 4)

- `world_provinces` ganhou a contagem de cada prédio (`building_*`) e o
  tesouro da província (`treasury_money` e `treasury_*` por recurso).
  `world_players` ganhou `academic_province_id`.
- O índice não é gravado: `IndexService` monta o ranking do mundo na leitura,
  a partir das contagens. Um prédio novo muda os índices na hora.
- A regeneração de HP usa o índice de Saúde da província onde o jogador está
  no momento da leitura ou da ação. Cada ação grava o HP, então a diferença só
  aparece se o índice mudar sem o jogador agir.
- O Desenvolvimento vale para a província da fábrica; a Educação, para a
  província da carreira acadêmica.
- Doação e construção bloqueiam o jogador e depois a província.

### Fábricas e trabalho (Etapa A1, parte 2)

- **Tabelas:** `factories` (dono, província, tipo, nível, salário, caixa);
  `world_players` ganhou `job_factory_id` e o armazém (`stock_*`);
  `world_provinces` ganhou a cota usada por recurso e o dia a que ela se refere
  (`quota_day`). Num dia novo do mundo, o uso conta a partir de zero na primeira
  leitura, então a virada do dia não precisa percorrer as províncias.
- **Bloqueios:** toda ação bloqueia primeiro os jogadores (em ordem de conta),
  depois a fábrica e depois a província. Com isso, turnos simultâneos nunca
  passam da cota, o clique duplo não paga dois turnos e o caixa não fica
  negativo. Antes do bloqueio só se leem ids, para o Hibernate não devolver
  uma cópia velha da entidade (`FactoryWorkTests` cobre esse caso).
- **Bloqueios nos comandos de partido:** o partido vem antes dos jogadores
  (em ordem de conta). Nenhum comando bloqueia um jogador e depois um partido,
  então as duas ordens não se cruzam. Assim, ninguém entra num partido no
  meio da dissolução.
- **Eleições:** consultar ou votar bloqueia o país e aplica o calendário
  vencido antes (congelar candidaturas, fechar votações, preencher cadeiras
  vagas). O voto tem chave única por eleição, tipo e eleitor. Os projetos de
  lei vencidos fecham na mesma resolução, em ordem de horário: os que
  terminam antes do fim de uma eleição fecham com o parlamento antigo.
- **Imposto no turno:** o trabalho soma o imposto ao tesouro do país com um
  `update` atômico, depois de bloquear jogador, fábrica e província.
- **Cientista:** começa no 1; as fábricas de recurso exigem 100.
- Valores provisórios da produção: `Docs/01`, seção 5.1.

### Jogador (Etapa A1, parte 1)

- **HP:** guardado como `hp` + `hp_updated_at` e calculado na leitura. A regeneração anda por intervalos inteiros (5 HP a cada 6 min de jogo), então o tempo parcial não se perde quando uma ação grava o HP. Cheio, para de contar.
- **Ações:** antes de cada ação, o jogador é bloqueado (`FOR UPDATE`) e "acertado": aplica a regeneração e a chegada da viagem. Dois cliques com `commandId` diferentes não gastam duas vezes.
- **Idempotência:** o `argument` do comando (quantidade de pílulas, destino) entra na comparação; o mesmo `commandId` com outro argumento é `409 COMMAND_CONFLICT`.
- **Viagem:** menor rota terrestre do grafo do cenário; custo e tempo por fronteira cruzada (`travel` no `game-rules.json`). O jogador continua na origem até `travel_arrives_at`; não existe tarefa agendada para a chegada, ela é aplicada na próxima leitura ou ação.
- **Pílulas:** ainda não há como ganhar (missões e prêmios vêm depois); o estoque começa em 0.
- O índice de Saúde ainda não existe, então a regeneração é fixa em 5.

### Contrato da API HTTP

Todas as rotas da aplicação ficam sob `/api/v1`. O corpo é sempre JSON.

| Método e rota | Uso | Sucesso |
|---|---|---|
| `GET /api/v1/health` | Verifica se o Backend está ativo. | `200` com `status`, `service`, `version` |
| `POST /api/v1/metadata` | Grava um par chave/valor de teste. | `201` |
| `GET /api/v1/metadata/{key}` | Lê um par chave/valor. | `200` |
| `GET /api/v1/players/me` | Jogador do token enviado (exige identificação). | `200` com `id`, `name` |
| `GET /api/v1/accounts/me` | Conta do token e o mundo ativo dela (exige identificação). | `200` com `id`, `name`, `activeWorldId` |
| `GET /api/v1/worlds?status=OPEN` | Lista mundos (filtro opcional por status), do mais novo ao mais antigo. | `200` |
| `GET /api/v1/worlds/{id}` | Mundo com o dia, vagas, população de cada país e agenda da virada do dia (`clock`). | `200` |
| `POST /api/v1/worlds` | Abre mundo: `{ commandId, scenarioId, name? }` (exige identificação; provisório até o admin). | `201` aberto, `200` reenvio |
| `POST /api/v1/worlds/{id}/join` | Entra com cidadania: `{ commandId, countryId }` (exige identificação). | `201` entrou, `200` reenvio |
| `POST /api/v1/worlds/{id}/leave` | Sai do mundo: `{ commandId }` (exige identificação). | `201` saiu, `200` reenvio |
| `GET /api/v1/worlds/{id}/me` | Estado do próprio jogador (só jogadores ativos): HP já regenerado, `regen` (`nextAt`, `fullAt`), `xpToNextLevel`, `pillReadyAt`, localização e viagem em curso (`travel`), partido e cargo (`party`, nulo sem partido) e o pedido de entrada pendente (`partyRequestId`). | `200` |
| `POST /api/v1/worlds/{id}/me/pills` | Usa pílulas: `{ commandId, amount }`. 1 pílula = 1 HP, no máximo o que falta para o HP cheio, com espera entre usos. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/me/travel?to=` | Cotação da viagem: rota, saltos, custo, segundos, se o jogador pode pagar e `visasNeeded` (países de fronteiras fechadas na rota sem visto). | `200` |
| `GET /api/v1/worlds/{id}/factories?province=` | Fábricas de uma província: tipo, dono, nível, salário, caixa, empregados e vagas. | `200` |
| `GET /api/v1/worlds/{id}/factories/{factoryId}` | Uma fábrica. | `200` |
| `GET /api/v1/worlds/{id}/me/factories` | Fábricas do jogador. | `200` |
| `POST /api/v1/worlds/{id}/factories` | Abre fábrica onde o jogador está: `{ commandId, type, wageMode, wageValue }`. O id da fábrica é o `commandId`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/factories/{factoryId}/wage` | Muda o salário (dono): `{ commandId, mode, value }`; `FIXED` em reais, `PERCENT` de 0 a 100. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/factories/{factoryId}/deposit` e `/withdraw` | Põe ou tira dinheiro do caixa (dono): `{ commandId, amount }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/factories/{factoryId}/upgrade` | Sobe o nível pagando diamantes (dono): `{ commandId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/factories/{factoryId}/job` | Pega emprego (precisa estar na província e haver vaga): `{ commandId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/job/leave` | Pede demissão: `{ commandId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/work` | Um turno no emprego: `{ commandId }`. Responde `work` com produção e divisão. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/skills/upgrade` | Começa a subir uma habilidade: `{ commandId, skill }` (`QUARTEL`, `TECNICAS_DE_GUERRA`, `CIENTISTA`, `SUPRIMENTO`). Paga na hora; o nível sobe em `endsAt`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/passives` | Distribui os pontos passivos: `{ commandId, propaganda, impostos, vooRapido, armazemGrande }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/travel` | Viaja pela menor rota: `{ commandId, provinceId }`. Paga na partida; a localização muda na chegada. `409 VISA_REQUIRED` se a rota entra em país fechado sem visto. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/map` | País dono de cada província; a geometria vem de `/scenarios/{id}`. | `200` |
| `GET /api/v1/worlds/{id}/provinces/{provinceId}` | Painel da província: país, terreno, litoral, depósitos, jogadores nela, prédios (quantidade, índice e preço do próximo) e tesouro. | `200` |
| `POST /api/v1/worlds/{id}/provinces/{provinceId}/donate` | Doa ao tesouro da província: `{ commandId, money, couro, trm, petroleo, ouro }` (campos ausentes valem 0). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/provinces/{provinceId}/build` | Constrói pagando com o tesouro: `{ commandId, type, count }` (`ESCOLA`, `BASE_MILITAR`, `ESTRADA`, `HOSPITAL`; 1 a 100). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/academic` | Escolhe a carreira acadêmica: `{ commandId, provinceId }`; `provinceId` nulo cancela. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/parties` | Partidos ativos; `?country=PI` filtra pelo país da sede. Nome, sigla, ideologia, acesso, sede, país, membros e líder. | `200` |
| `GET /api/v1/worlds/{id}/parties/{partyId}` | Partido: membros com cargo e o selo `elite`, salários por cargo, prédios (níveis, obra, investido, manutenção, dívida), quando a sede pode mudar, pedidos pendentes, caixa e livro-caixa (só para membros). | `200` |
| `POST /api/v1/worlds/{id}/parties` | Funda um partido com sede na província onde o jogador está: `{ commandId, name }`. Nível 20. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/join` | Entra (aberto) ou pede entrada (fechado): `{ commandId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/requests` | Responde um pedido: `{ commandId, accountId, approve }` (líder, vice ou secretário). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/leave` | Sai do partido ou cancela o pedido: `{ commandId }`. O líder não sai. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/kick` | Expulsa: `{ commandId, accountId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/roles` | Dá ou retira cargo: `{ commandId, accountId, role }` (`VICE`, `PORTA_VOZ`, `SECRETARIO`, `MEMBRO`). `MEMBRO` para si mesmo é renúncia. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/leader` | Passa a liderança: `{ commandId, accountId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/settings` | `{ commandId, openAccess, acronym, manifesto, ideology }`. O porta-voz só muda o manifesto. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/salaries` | Salário diário por pessoa de cada cargo (líder): `{ commandId, salaries: { VICE, PORTA_VOZ, SECRETARIO, MEMBRO } }`, de R$ 0 a R$ 2.500.000; cargo ausente vale 0. Pago na próxima virada. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/buildings` | Começa a obra do próximo nível (líder): `{ commandId, building }` (`SEDE_FORMACAO`, `QUARTEL_GENERAL`, `AGENCIA_VIAGENS`, `ASSESSORIA_IMPRENSA`). Uma obra por vez, paga do caixa, recusada com dívida de manutenção. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/hq` | Muda a sede para a província onde o líder está: `{ commandId }`. A cada 7 dias, fora de viagem e de votação, sem dívida; R$ 5 mi no mesmo país, R$ 25 mi para outro. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/donate` | Doa ao caixa: `{ commandId, amount }` (mínimo R$ 1.000). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/withdraw` | Saca do caixa (líder): `{ commandId, amount }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/parties/{partyId}/dissolve` | Dissolve (líder): o caixa se divide entre quem tem 3+ dias de partido. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/countries/{countryId}/politics` | Forma de governo, chefe de Estado, primeiro-ministro (parlamentarismo e monarquia), até quando a forma não pode mudar, a coroa (prestígio, herdeiros, regente, títulos), eleição em curso (fase, horários, candidaturas, votos e eleitores), a anterior com resultado, parlamento por partido (deputados e vagas), os votos do jogador e a felicidade do povo (`happiness`: valor, impostos, guerras, bônus). Aplica antes o calendário vencido. | `200` |
| `GET /api/v1/worlds/{id}/countries/{countryId}/citizens` | Cidadãos ativos do país (id, nome, nível), do maior nível para o menor: as opções de quem nomeia ministros e governadores. | `200` |
| `POST /api/v1/worlds/{id}/countries/{countryId}/vote` | Vota: `{ commandId, kind, partyId }` (`PRESIDENCIAL` ou `PARLAMENTAR`). Cidadão, nível 15, um voto por tipo. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/countries/{countryId}/bills` | Projetos em votação e os últimos 20 decididos, com votos públicos; diz se o jogador pode propor, vetar (república) e devolver (parlamentarismo), e se cada projeto pode ser devolvido ou já foi. | `200` |
| `POST /api/v1/worlds/{id}/countries/{countryId}/bills` | Propõe: `{ commandId, kind, title, description }` e, conforme o tipo, `resource` e `percent` (`IMPOSTO`), `size` (`TAMANHO_PARLAMENTO`), `name` (`NOME_DO_ESTADO`), `form` (`FORMA_DE_GOVERNO`; para `MONARQUIA_CONSTITUCIONAL`, também `accountId`, o candidato a monarca) ou `accountId` (`MOCAO_DE_CENSURA`, o novo primeiro-ministro; `APROVACAO_DE_HERDEIRO`, o herdeiro indicado pelo monarca). `TRANSFERENCIA_DE_PROVINCIA` leva `provinceId` e `countryId` (quem recebe); `APROVACAO_DE_TRANSFERENCIA` não se propõe, abre sozinha no país que recebe. `INDEPENDENCIA_DE_PROVINCIA` leva `provinceId` (as mesmas províncias de `transfer.provinces`). `AUTORIZACAO_DE_GUERRA` leva `provinceId` (a que ataca) e `targetProvinceId`; as frentes possíveis vêm em `bills.war`. `POLITICA_DE_FRONTEIRAS` leva `closed` (`true` fecha; precisa ser o contrário do estado atual, que vem em `politics.bordersClosed`). `GET .../bills` traz `transfer` (províncias que o país pode entregar e os outros países; nulo para quem não legisla) e cada projeto de transferência traz `subject` ("Parnaíba para Ceará"). `DECLARACAO_DE_DITADURA` e `DECLARACAO_DE_REPUBLICA` não levam parâmetro; na ditadura, a lei do ditador volta já resolvida, e `politics.election` vem nulo. O id do projeto é o `commandId`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/bills/{billId}/vote` | `{ commandId, approve }`; deputados e gabinete, um voto. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/bills/{billId}/veto` | Veto do chefe de Estado da república. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/bills/{billId}/return` | No parlamentarismo, o presidente devolve o projeto ao parlamento uma vez: votos zerados, prazo inteiro de novo e 60% de sim entre os votos dados. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/bills/{billId}/withdraw` | Quem propôs retira. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/cabinet/{role}` | Chefe de Estado (no parlamentarismo, o primeiro-ministro; o Interior, o presidente) nomeia (`{ commandId, accountId }`) ou demite (`accountId` vazio) o ministro do cargo. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/cabinet/resign` | O ministro renuncia. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/prime-minister` | Na monarquia, com o cargo vago, o monarca ou o regente nomeia o primeiro-ministro interino: `{ commandId, accountId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/titles` | O monarca dá (`{ commandId, accountId, rank }`, `DUQUE`, `CONDE` ou `BARAO`) ou tira (`rank` nulo) um título. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/countries/{countryId}/chat` | Chat do país (só cidadãos ativos; outros `403 NOT_COUNTRY_MEMBER`): anúncio, se o jogador modera, quando pode escrever de novo e as últimas mensagens (`reports` só para o governo). | `200` |
| `POST /api/v1/worlds/{id}/countries/{countryId}/chat` | Escreve no chat: `{ commandId, body }`; `409 CHAT_COOLDOWN` antes da espera. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/chat/{messageId}/report` | Denuncia a mensagem de outro (uma vez; `409 ALREADY_REPORTED`). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/chat/{messageId}/remove` | O governo apaga a mensagem (`403 NOT_MODERATOR` para os outros). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/announcement` | O governo escreve (`{ commandId, text }`) ou tira (`text` vazio) o anúncio do país. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/messages` | Caixa do jogador: não lidas, quando pode escrever de novo, a mensagem de Estado (só para o Ministro do Interior), os jogadores ativos para escrever e as últimas mensagens recebidas e enviadas. | `200` |
| `POST /api/v1/worlds/{id}/messages` | Mensagem privada: `{ commandId, toAccountId, body }`; `409 CHAT_COOLDOWN` antes da espera. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/messages/read` | Marca todas as recebidas como lidas. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/state-message` | O Ministro do Interior manda `{ commandId, body }` a cada cidadão ativo; `409 STATE_MESSAGE_SENT` dentro do intervalo. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/me/army` | Quartel: nível, capacidade do principal e da reserva, poder bruto, desconto do Suprimento e, por unidade, poder, custo com desconto, nível que libera e quantidades. | `200` |
| `POST /api/v1/worlds/{id}/me/army/train` | `{ commandId, unit, amount, target }` (`MAIN` ou `RESERVE`, padrão `MAIN`). Paga dinheiro e recursos do armazém; `409 UNIT_LOCKED`, `ARMY_FULL`, `NOT_ENOUGH_MONEY`, `NOT_ENOUGH_RESOURCES`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/me/army/dismiss` · `/move` | Dispensa do principal `{ commandId, unit, amount }` (sem devolução) ou move `{ commandId, unit, amount, to }`; `409 NOT_ENOUGH_UNITS`, `ARMY_FULL`. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/wars` | Guerras em andamento e as 10 últimas: países, províncias, prazos, dano de cada lado, resultado, meu lado e meu dano, os 5 que mais bateram; quando volta o ataque grátis e onde o jogador está; o automático em curso (`auto`), a operação militar da província onde ele está (`operation`), as pílulas e a felicidade do país do jogador com o motivo de não poder abrir revolta (`country`). Dá antes os golpes automáticos vencidos e fecha as guerras vencidas. | `200` |
| `POST /api/v1/worlds/{id}/wars/{warId}/attack` | Golpe `{ commandId, side }` (`ATAQUE` ou `DEFESA`). Devolve `hit` (dano, XP, se foi grátis, baixas) e as guerras. `409 WAR_NOT_ACTIVE`, `NOT_IN_WAR_ZONE`, `WAR_SIDE_LOCKED`, `NO_ARMY`, `NOT_ENOUGH_HP`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/wars/{warId}/auto` | Liga a guerra automática `{ commandId, side, mode }` (`NORMAL` ou `FOCO_TOTAL`) por 24 h, no lugar do automático ou da operação em curso; pode ser ligada na preparação. Devolve as guerras. `409 WAR_NOT_ACTIVE`, `NOT_IN_WAR_ZONE`, `WAR_SIDE_LOCKED`, `NO_ARMY`. | `200` |
| `POST /api/v1/worlds/{id}/wars/auto/stop` | Desliga o automático ou sai da operação `{ commandId }`. | `200` |
| `GET /api/v1/worlds/{id}/market/{resource}` | Mercado de um recurso (`COURO`, `TRM`, `PETROLEO`, `OURO`): preço (média ponderada dos 10 anúncios mais baratos), até 50 anúncios do mais barato ao mais caro, meus anúncios abertos e os 20 últimos fechados, quando cada recurso pode ser anunciado de novo, dinheiro, estoque, espaço no armazém e limites. Grava antes os pontos do gráfico vencidos. | `200` |
| `GET /api/v1/worlds/{id}/market/{resource}/chart?days=1` | Pontos do gráfico a cada 120 minutos (até 7 dias): preço, média das vendas do intervalo, volume e vendas. | `200` |
| `POST /api/v1/worlds/{id}/market/offers` | Anuncia `{ commandId, resource, units, price }`; o recurso sai do armazém. `400` quantidade ou preço, `409 MARKET_NOT_ALLOWED` (anúncio aberto do recurso, espera de 10 minutos, estoque). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/market/offers/{offerId}/buy` | Compra `{ commandId, units }` do anúncio, parcial. `409 MARKET_NOT_ALLOWED` (próprio anúncio, fechado, mais do que resta, armazém, dinheiro). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/market/offers/{offerId}/cancel` | Cancela `{ commandId }` o próprio anúncio; o resto volta ao armazém se couber. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/countries/{countryId}/embargoes` | Diplomacia do país: países que ele embarga, países que o embargam, se o jogador decide (chefe de Estado ou Relações Exteriores) e os países que ainda podem ser embargados. | `200` |
| `POST /api/v1/worlds/{id}/countries/{countryId}/embargoes` | `{ commandId, targetCountryId, action }` com `IMPOR` ou `TIRAR`. Embargado, o país não vê nem compra no mercado os anúncios dos cidadãos de quem impôs. `403 NOT_FOREIGN_MINISTER`, `409 EMBARGO_NOT_ALLOWED`. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/me/transfers` | Dinheiro, limites, por que o jogador não pode enviar e as transferências das últimas 48 horas. | `200` |
| `POST /api/v1/worlds/{id}/me/transfers` | Envia `{ commandId, toAccountId, amount }`, na hora e sem volta. `400` valor, `409 TRANSFER_NOT_ALLOWED` (nível 20, si mesmo, destino fora do mundo, dinheiro). | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/articles?sort=RECENTES\|EM_ALTA&language=PT&page=0` | Artigos (20 por página) com o meu voto, idiomas, quando posso publicar de novo, limites de texto, o peso do meu voto e a minha reputação. | `200` |
| `GET /api/v1/worlds/{id}/articles/{articleId}` | Artigo com texto, prazo de voto, por que não posso votar e comentários. | `200` |
| `POST /api/v1/worlds/{id}/articles` | Publica `{ commandId, language, title, body }`. `400` idioma, título ou texto; `409 PRESS_NOT_ALLOWED` na recarga (60 minutos menos Propaganda, até 30). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/articles/{articleId}/edit` | O autor edita `{ commandId, title, body }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/articles/{articleId}/vote` | `{ commandId, up }`: gostei ou não gostei, com o peso do nível, por 48 horas, uma vez; soma ou tira da reputação do autor. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/articles/{articleId}/comments` | Comenta `{ commandId, body, parentId? }`, até 500 caracteres; `parentId` responde a um comentário. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/comments/{commentId}/like` | Curte um comentário, sem desfazer. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/newspapers` | Jornais abertos, do mais assinado ao menos; meu cargo, meus convites, por que não posso criar e os limites. | `200` |
| `GET /api/v1/worlds/{id}/newspapers/{newspaperId}` | Jornal: equipe, vagas, convites (para quem cuida da equipe), meu cargo, assinatura, por que não posso publicar, manchete e os 20 últimos textos. | `200` |
| `POST /api/v1/worlds/{id}/newspapers` | Cria `{ commandId, name, slogan, language }` (`GERAL` ou um idioma) por R$ 100.000, nível 10, sede onde o jogador está. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/invites` | Convida `{ commandId, accountId, role }` (dono e editor-chefe; o editor-chefe só o dono). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/invites/answer` | O convidado responde `{ commandId, accept }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/staff/{accountId}/remove` | Tira da equipe ou sai dela (o próprio jogador). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/articles` | Publica em nome do jornal `{ commandId, language?, title, body }`: um por membro a cada dia; a resposta é a do artigo. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/headline` | Escolhe a manchete `{ commandId, articleId }` (dono, editor-chefe, editores). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/articles/{articleId}/withdraw` | Retira um texto (dono e editor-chefe). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/subscribe` | `{ commandId, subscribe }`, nível 10+. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/ads` | Compra um anúncio `{ commandId, text, linkType, linkId, hours }` (`PERFIL`, `PARTIDO`, `JORNAL` ou `FABRICA`; 24 ou 72 horas); o preço vai para o caixa. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/ad-policy` | O dono fixa `{ commandId, price, paused }` (preço por 24 horas, mínimo R$ 10.000). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/salaries` | O dono fixa `{ commandId, salaries }`, salário diário por cargo, pago na virada do dia. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/withdraw` | O dono saca `{ commandId, amount }` do caixa. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/auctions` | Lote de diamantes da hora, último lote vendido, fábricas em leilão e na fila, minhas fábricas que podem ir à fila e as regras. Fecha antes o que venceu. | `200` |
| `POST /api/v1/worlds/{id}/auctions/diamonds/bid` | Lance `{ commandId, amount }` em reais no lote da hora (nível 30+, a partir de R$ 1.000.000); o superado recebe de volta na hora. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/auctions/factories` | Põe a fábrica `{ commandId, factoryId }` (nível 100+) na fila, sem volta. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/tasks` | Missões do dia com progresso, a tarefa de início atual e o XP das últimas 24 horas. Paga antes as tarefas de início já feitas (`starterJustDone`). | `200` |
| `POST /api/v1/worlds/{id}/tasks/claim` | Resgata `{ commandId, key }` de uma missão concluída hoje. `409 TASK_NOT_ALLOWED` se não concluída, já resgatada ou nível baixo. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/tasks/explore` | Marca `{ page }` (`MAPA`, `PARLAMENTO`, `ELEICOES`) como vista na tarefa de explorar; idempotente. | `200` |
| `POST /api/v1/worlds/{id}/auctions/factories/{auctionId}/bid` | Lance `{ commandId, amount }` em diamantes (nível 60+, ao menos 10% acima); nos últimos 5 minutos estende 5. `409 AUCTION_NOT_ALLOWED` fora das regras. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/official` | O chefe de Estado do país da sede convida o jornal para ser o oficial (um por Estado). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/official/answer` | O dono responde `{ commandId, accept }`. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/party-press` | Situação do porta-voz: partido, cota, textos de hoje e por que não pode publicar; para quem não é porta-voz, o partido vem nulo. | `200` |
| `POST /api/v1/worlds/{id}/party-press` | O porta-voz publica em nome do partido `{ commandId, language, title, body }`; `409 PRESS_NOT_ALLOWED` fora das regras. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/move` | O dono leva a sede para onde está, por R$ 5.000.000, a cada 5 dias. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/newspapers/{newspaperId}/close` | O dono fecha, sem volta e sem anúncio ativo; o caixa vai para ele. `409 NEWSPAPER_NOT_ALLOWED` nos demais casos. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/wars/{warId}/ceasefire` | Cessar-fogo `{ commandId, action }`: `PROPOR`, `ACEITAR`, `RECUSAR` ou `RETIRAR`. Só na conquista em luta, pelo chefe de Estado ou pelo Ministro das Relações Exteriores de um lado; aceito, a guerra fecha com `CESSAR_FOGO`. Em `/wars`, cada guerra traz `ceasefireBy` e `negotiatorFor`. `403 NOT_A_NEGOTIATOR`, `409 CEASEFIRE_NOT_ALLOWED`. | `200` |
| `POST /api/v1/worlds/{id}/wars/revolt` | Abre revolta contra o governo do próprio país `{ commandId }`; a força de quem abre é o primeiro golpe. A luta usa `/wars/{warId}/attack` e `/auto` (só cidadãos, sem zona). `409 NOT_CITIZEN`, `REVOLT_NOT_ALLOWED`, `NO_ARMY`. | `200` |
| `GET /api/v1/worlds/{id}/provinces/{provinceId}/independence` | Declaração de independência da província: soma dos índices, por que a província não pode declarar, a declaração viva (assinaturas com lema, prazo, guerra) e por que o jogador não pode assinar. Fecha antes a declaração vencida ou sem razão. | `200` |
| `POST /api/v1/worlds/{id}/provinces/{provinceId}/independence/sign` | Assina `{ commandId, motto }`; a primeira assinatura abre a declaração e a 3ª abre a guerra (`kind` `INDEPENDENCIA` em `/wars`, luta por `/wars/{warId}/attack` e `/auto`, de qualquer lugar, com penalidade de distância). `400` lema, `409 INDEPENDENCE_NOT_ALLOWED`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/wars/operation` | Entra na operação militar da província onde o jogador está `{ commandId }`, abrindo uma se não houver. `409 NOT_CITIZEN`, `NOT_IN_WAR_ZONE`, `NO_ARMY`. | `200` |
| `GET /api/v1/worlds/{id}/countries/{countryId}/visas` | Fronteiras do país (`bordersClosed`), meu visto (`myVisa`, `canRequest`) e, para quem decide (`canDecide`), os pedidos e os vistos aprovados. | `200` |
| `POST /api/v1/worlds/{id}/countries/{countryId}/visas` | O estrangeiro pede visto (`{ commandId }`); `409 VISA_STATE` se já pediu, já tem ou é cidadão. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/visas/{accountId}/approve` · `/refuse` · `/revoke` | Chefe de Estado ou Ministro das Relações Exteriores (`403 NOT_FOREIGN_MINISTER`). Aprovar o 4º visto do jogador derruba o mais antigo (`SUBSTITUIDO`). | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/provinces/{provinceId}/founding` | Eleição de fundação aberta na província independente: prazos, candidatos com votos, `canVote` e `myVote`. Fecha antes a que venceu. | `200`, `404` sem eleição |
| `POST /api/v1/worlds/{id}/provinces/{provinceId}/founding/vote` | `{ commandId, candidateAccountId }`. Vota quem está na província (`403 NOT_IN_PROVINCE`), uma vez (`409 ALREADY_VOTED`), na votação (`409 FOUNDING_NOT_OPEN`). | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/head` | Na república, o chefe de Estado passa o cargo: `{ commandId, accountId }`. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/governors/{provinceId}` | Chefe de Estado ou Interior nomeia ou demite o governador. | `201`, `200` reenvio |
| `POST /api/v1/worlds/{id}/countries/{countryId}/academic/{accountId}` | Chefe de Estado ou Educação aprova ou recusa (`{ commandId, approve }`) o pedido de carreira acadêmica. | `201`, `200` reenvio |
| `GET /api/v1/worlds/{id}/events` | Log de eventos do mundo, público. | `200` |
| `GET /api/v1/rules` | Regras v0 em vigor (`world`, `clock`, `player`, `travel`, `skills`, `buildings`, `economy`, `politics`) e a duração do dia em segundos, já com `GAME_SPEED`. | `200` |
| `GET /api/v1/scenarios` | Lista os cenários carregados. | `200` |
| `GET /api/v1/scenarios/{id}` | Cenário completo: `scenario` (conteúdo de `scenario.json`) e `geometry` (GeoJSON). Envia `ETag`; com `If-None-Match` igual responde `304`. | `200` |
| `GET /api/v1/scenarios/{id}/provinces/{provinceId}/neighbours` | Vizinhos de uma província. | `200` |
| `GET /api/v1/scenarios/{id}/adjacency?from=&to=` | Se duas províncias fazem fronteira. | `200` com `adjacent` |
| `GET /api/v1/scenarios/{id}/routes?from=&to=` | Menor rota terrestre, em número de fronteiras. | `200` com `provinces` e `borders` |

Erros seguem sempre o mesmo formato e nunca expõem stack traces:

```json
{
  "timestamp": "2026-12-06T16:00:00Z",
  "status": 400,
  "code": "INVALID_COMMAND",
  "message": "Comando inválido",
  "path": "/api/v1/worlds/2f0c.../join",
  "fields": { "countryId": "obrigatório" }
}
```

| Status | `code` | Quando |
|---|---|---|
| 400 | `VALIDATION_ERROR`, `INVALID_COMMAND`, `MALFORMED_REQUEST` | Dados inválidos ou JSON ilegível. `fields` detalha cada campo. |
| 401 | `UNAUTHENTICATED` | Ordem sem token de jogador ou com token inválido. Vem com `WWW-Authenticate: Bearer`. |
| 403 | `NOT_IN_WORLD`, `NOT_FACTORY_OWNER` | Ação ou leitura reservada a jogadores ativos do mundo, ou ao dono da fábrica. |
| 404 | `NOT_FOUND` | Rota, mundo, província ou chave inexistente (inclusive as rotas antigas de partida e sala). |
| 405 | `METHOD_NOT_ALLOWED` | Método HTTP não suportado na rota. |
| 409 | `WORLD_NOT_OPEN`, `REGISTRATION_CLOSED`, `WORLD_FULL`, `ALREADY_JOINED`, `ACTIVE_IN_OTHER_WORLD`, `CITIZENSHIP_LOCKED` | Regra do mundo impede a entrada. |
| 409 | `HP_FULL`, `NOT_ENOUGH_PILLS`, `PILL_COOLDOWN`, `NOT_ENOUGH_MONEY`, `ALREADY_TRAVELING`, `ALREADY_THERE` | Regra do jogador impede a ação. |
| 409 | `SKILL_REQUIRED`, `FACTORY_FULL`, `ALREADY_EMPLOYED`, `NO_JOB`, `NOT_AT_FACTORY`, `TRAVELING`, `NOT_ENOUGH_HP`, `NOT_ENOUGH_DIAMONDS`, `NOT_ENOUGH_CASH`, `QUOTA_EXHAUSTED`, `WAREHOUSE_FULL` | Regra de fábrica ou trabalho impede a ação. |
| 409 | `ALREADY_UPGRADING`, `MAX_LEVEL`, `NOT_ENOUGH_PASSIVE_POINTS` | Regra de habilidade impede a ação. |
| 409 | `NOT_ENOUGH_RESOURCES`, `NOT_ENOUGH_TREASURY`, `NOT_CITIZEN` | Regra de doação ou de prédio impede a ação. |
| 409 | `COMMAND_CONFLICT`, `CONFLICT` | `commandId` reutilizado com outra intenção ou conflito de gravação. |
| 422 | `NO_ROUTE` | Não existe rota terrestre entre as províncias pedidas. |
| 500 | `INTERNAL_ERROR` | Erro inesperado; o detalhe fica só no log do servidor. |

O CORS libera apenas as origens de `CORS_ALLOWED_ORIGINS` (padrão
`http://localhost:5173`), nos métodos `GET` e `POST`. Coringas (`*`) são
recusados no startup.

### Cenários (mapa)

No startup, `ScenarioCatalog` lê todos os `data/scenarios/*/scenario.json` do
classpath (o Maven copia `Backend/data` para dentro do jar), valida cada um e
grava a definição nas tabelas `scenario_*` (migration `V3`, ajustada pela `V11`).

- **Formato 2:** cada estado tem uma `capital`, a província onde o jogador do
  país começa. Não há mais nações nem espaços de construção.
- **Validação:** campos desconhecidos, ids repetidos, conexões inválidas, grafo
  desconexo, estados com menos de 2 ou mais de 3 províncias, capital ausente ou
  de outro estado e falta de geometria. Um cenário inválido **impede o
  startup**, com a lista de problemas e o arquivo de origem.
- **Idempotência:** o cenário é gravado com o hash SHA-256 do seu conteúdo. Se
  o hash não mudou, o banco não é tocado. Se mudou e **nenhum mundo** usa o
  cenário, a definição é substituída; se algum mundo usa, o Backend não sobe e
  pede um novo `id` de cenário.
- **Geometria:** não vai para o banco, porque é apresentação. A API serve a
  geometria a partir do arquivo.
- **Consultas:** `ProvinceGraph` responde vizinhos, adjacência e menor rota.

### Mundos

Tabelas em `V10__create_worlds.sql` e `V11`: `accounts`, `worlds`,
`world_countries`, `world_provinces`, `world_players`, `world_commands` e
`world_events`.

- **Contas:** por enquanto, uma por jogador de teste, criada no primeiro
  comando. `accounts.active_world_id` garante **um mundo ativo por conta**; a
  linha da conta é bloqueada (`FOR UPDATE`) em toda entrada e saída.
- **Abrir mundo:** cada estado do cenário vira um país, dono das suas
  províncias. Vagas e temporada vêm da seção `world` do `game-rules.json`.
  Com `world.seasonEnabled: false` (Fase A), o mundo não tem `seasonDays`,
  `registrationEndsAt` nem `endsAt` (nulos), e o dia é o número de viradas
  aplicadas. Com a temporada ligada (Fase B), as datas são gravadas na
  abertura, encolhem com `GAME_SPEED` e o dia é calculado a partir delas.
- **Entrar:** só com o mundo `OPEN`, antes de `registrationEndsAt` (se houver)
  e com vaga livre. O jogador começa no nível 1, com HP máximo e o dinheiro inicial, na
  **capital do estado** que deu origem ao país. O mundo é bloqueado durante a
  entrada, então duas entradas simultâneas não estouram as vagas.
- **Sair e voltar:** sair libera a conta para outro mundo e guarda o
  personagem. Quem volta ao mesmo mundo recupera o personagem e precisa manter
  a cidadania (`CITIZENSHIP_LOCKED`).
- **Idempotência e histórico:** criar, entrar e sair são comandos com
  `commandId` (`world_commands`). Um reenvio devolve `DUPLICATE` com o estado
  atual; o mesmo `commandId` com outra intenção ou por outra conta gera `409`.
  Cada mudança grava exatamente um evento em `world_events` (`WORLD_CREATED`,
  `PLAYER_JOINED`, `PLAYER_LEFT`) na mesma transação, em ordem de `seq`.
  Reenvios e comandos recusados não geram evento, e os dados nunca incluem
  tokens.
- **Tempo real:** `JOIN_WORLD { worldId }` (só jogadores ativos) responde
  `WORLD_STATE` com `{ world, map }`. Toda mudança confirmada publica
  `WorldChanged`; depois do commit, `WorldStateBroadcaster` reenvia o estado a
  todo o canal, lido em transação nova. A lista do lobby se atualiza sozinha a
  cada 10 s.

#### Virada do dia

O dia do mundo avança no servidor, com ou sem jogadores conectados.

- Cada mundo `OPEN` ou `RUNNING` guarda `next_day_at`. A primeira virada vence
  um dia após a abertura, então a virada `n` coincide com o dia `n` do mundo. Por enquanto o dia conta a partir da abertura do mundo, e não da
  meia-noite UTC−3 da seção 6.2; o alinhamento entra com as primeiras etapas
  da virada, na Etapa A1.
- `DayScheduler` verifica a cada minuto, ou a cada dia se `GAME_SPEED` deixar o
  dia mais curto, quais mundos têm virada vencida. Cada mundo é processado na
  própria transação com a linha bloqueada (`FOR UPDATE`), então dois
  processamentos simultâneos, mesmo em instâncias diferentes, nunca aplicam o
  mesmo dia duas vezes.
- Cada virada recebe o horário em que venceu, não o do processamento. As
  etapas da virada (seção 6.2) implementam `DayStep`, ordenadas por `@Order`.
- Depois de o servidor ficar desligado, recupera até `clock.maxCatchUpDays` (3)
  viradas perdidas; as mais antigas são descartadas e contadas em
  `days_skipped`.
- `WorldView.clock` traz `daysProcessed`, `daysSkipped` e `nextDayAt`.
- Todo cálculo de tempo usa o `Clock` do servidor, e os testes o substituem
  por um relógio controlado.

### Contas e sessões

O jogador entra com **e-mail e senha** (`AuthController`, `AuthService`). Não
há jogadores de teste nem tokens fixos fora dos testes automatizados.

- **Rotas:** `POST /api/v1/auth/register` `{ name, email, password }` → `201 { token }`;
  `POST /api/v1/auth/login` `{ email, password }` → `200 { token }`;
  `POST /api/v1/auth/logout` (com o `Bearer`) → `204`;
  `POST /api/v1/auth/forgot-password` `{ email }` → `204` sempre.
- **Regras:** nome de 3 a 50 caracteres e único (sem diferenciar maiúsculas);
  e-mail guardado em minúsculas e único; senha de 8 a 72 caracteres, guardada com
  BCrypt (`spring-security-crypto`, sem o filtro do Spring Security). Erros:
  `400` com o campo em `fields`, `409 EMAIL_TAKEN`/`NAME_TAKEN`, `401` para
  e-mail ou senha errados (mesma resposta e mesmo tempo nos dois casos).
- **Limite:** 5 senhas erradas em 15 min travam o e-mail por 15 min
  (`429 TOO_MANY_ATTEMPTS` com `Retry-After`; `LoginThrottle`, em memória).
- **Sessão:** o token é aleatório (32 bytes, base64url). O banco guarda só o
  hash SHA-256 em `account_sessions`; o token nunca vai para o log. Vale 30 dias
  desde o último uso (renovado no máximo uma vez por hora).
- **Esqueci minha senha:** não há envio de e-mail. O pedido vai para
  `password_reset_requests` e aparece no painel do admin, que gera uma senha
  provisória (`POST /api/v1/admin/accounts/{id}/credentials`, que também derruba
  as sessões da conta). A mesma rota, com `{ email }`, liga e-mail e senha a uma
  conta antiga (ex.: `jogador-1` do protótipo) sem perder o progresso.
  `GET /api/v1/admin/accounts` e `GET /api/v1/admin/password-requests` listam
  contas e pedidos.
- **HTTP:** `Authorization: Bearer <token>`. Rotas de ordem usam `@CurrentPlayer`
  (`PlayerDirectory` resolve a sessão); sem sessão válida, a resposta é
  `401 UNAUTHENTICATED`. Leituras públicas (health, mapa, mundos) não exigem
  identificação.
- **WebSocket:** navegadores não enviam cabeçalhos no handshake, então a
  identificação é a mensagem `AUTHENTICATE` com o mesmo token. Sem ela,
  `JOIN_WORLD` é recusado. Três tokens inválidos seguidos fecham a conexão, e
  uma conexão não pode trocar de jogador.
- **O jogador sempre vem do token**, nunca do corpo da mensagem: um campo
  `playerId` enviado pelo cliente é ignorado. Cada comando registra a conta de
  quem o enviou.
- **Frontend:** o token do login fica em `localStorage`, então a sessão vale
  entre abas e depois de fechar o navegador; **Sair da conta** chama o logout.
- **Testes automatizados:** `src/test/resources/db/test-seed/R__contas_de_teste.sql`
  (só no classpath dos testes, ligado em `application-test.yml`) cria as contas
  `jogador-1..3` com sessões de token fixo `token-de-teste-jogador-N`.

### Contrato do WebSocket

Endpoint: `ws://<host>:8080/ws` (`VITE_WS_URL` no Frontend). O handshake só é
aceito das origens de `CORS_ALLOWED_ORIGINS`. Mensagens são JSON com no máximo
8 KB. O cliente nunca envia comandos pelo WebSocket: comandos vão por HTTP, e o
WebSocket só entrega o estado oficial.

Cliente → servidor:

```json
{ "type": "JOIN_WORLD", "id": "<id do cliente>", "payload": { "worldId": "<id do mundo>" } }
```

| `type` | `payload` | Efeito |
|---|---|---|
| `AUTHENTICATE` | `{ "token" }` | Identifica a conexão e recebe `AUTHENTICATED` com `{ "id", "name" }`. Precisa vir antes de `JOIN_WORLD`. |
| `JOIN_WORLD` | `{ "worldId" }` | Entra no canal do mundo (só jogadores ativos; sai do anterior) e recebe `WORLD_STATE`. |
| `PING` | — | Recebe `PONG`. |

Servidor → cliente:

```json
{ "type": "WORLD_STATE", "id": "<uuid>", "replyTo": "<id do cliente>", "roomId": "<id do mundo>",
  "payload": { "world": { "...": "..." }, "map": { "...": "..." } } }
```

| `type` | Quando | `payload` |
|---|---|---|
| `CONNECTED` | Logo após a conexão. | `{ "sessionId" }` |
| `COUNTRY_CHAT` | O chat ou o anúncio do país mudou; vai só aos cidadãos do país, no canal do mundo. O cliente busca `GET .../chat`. | `{ "countryId" }` |
| `INBOX` | Chegou mensagem privada ou de Estado; vai só a quem recebe. O cliente busca `GET .../messages`. | `{ "unread" }` |
| `AUTHENTICATED` | Resposta a `AUTHENTICATE` com token válido. | `{ "id", "name" }` do jogador |
| `WORLD_STATE` | Resposta a `JOIN_WORLD` e, a **todos** no canal, após cada entrada ou saída confirmada. `roomId` é o id do mundo. | `{ "world", "map" }` |
| `PONG` | Resposta a `PING`. | — |
| `ERROR` | Mensagem rejeitada. | `{ "code", "message", "fields"? }` |

Códigos de `ERROR`: `UNAUTHENTICATED` (sem `AUTHENTICATE` ou token inválido),
`ALREADY_AUTHENTICATED` (tentativa de trocar o jogador da conexão),
`NOT_IN_WORLD` e `WORLD_NOT_FOUND` (em `JOIN_WORLD`),
`INVALID_MESSAGE` (JSON inválido, sem `type` ou sem `worldId`) e
`UNKNOWN_TYPE` (inclusive os tipos antigos `JOIN_ROOM`, `JOIN_MATCH` e
`COMMAND`). Toda rejeição é registrada no log com o id da sessão.

`id` identifica cada mensagem; `replyTo` liga uma resposta à mensagem do
cliente.

**Reconexão:** o cliente reconecta com espera crescente (1 s, 2 s, 4 s... até
10 s), envia `AUTHENTICATE` e de novo o `JOIN_WORLD` que estava ativo, e
substitui o que estiver na tela pelo `WORLD_STATE` recebido. O servidor não
guarda estado de jogo na sessão; ela serve apenas para saber quem recebe as
atualizações.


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

