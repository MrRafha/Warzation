# WARZATION — DIREÇÃO DE DESENVOLVIMENTO

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Roadmap do pivô para mundos com temporada (estilo Diplomacia).  
**Documentos de referência:** `01_CONTEXTO_DO_PROJETO.md` (regras) e `03_ARQUITETURA_E_STACK.md` (arquitetura). Origem da decisão: `Warzation — Análise do Diplomacia e plano de implementação.md`.

Este documento transforma as regras em um plano de execução: etapas, portões de saída, testes, parâmetros configuráveis e riscos.

---

## 1. Objetivo do desenvolvimento

Construir um jogo de navegador em que o ciclo principal seja:

**entrar num mundo → escolher um país → trabalhar e subir habilidades → entrar na política → governar, legislar e guerrear → terminar a temporada no hall da fama → recomeçar num mundo novo.**

### 1.1 Princípios

- **Servidor autoritativo:** o cliente envia intenções; o servidor valida e decide.
- **Tempo persistente sem loop por segundo:** tudo que tem prazo guarda um `termina_em`; o agendador aplica o que venceu. HP é calculado na leitura.
- **Tudo por mundo:** todo dado de jogo leva `world_id`; abrir um mundo novo não mexe nos outros.
- **Dados configuráveis:** números v0 em `Backend/data/rules/game-rules.json`.
- **Idempotência:** toda ação do jogador tem `commandId`; clique duplo ou reenvio não duplica efeito.
- **Auditável:** eventos importantes vão para o log de eventos do mundo.
- **Interface de painéis:** telas de lista e formulário e um mapa SVG simples.

---

## 2. Roadmap

Sete etapas, em ordem. Cada uma termina num **portão**: um teste que prova que ela funciona antes de começar a próxima. Tudo roda no mapa do Nordeste com os números v0.

### Etapa 0 — Fundação do modelo novo

- Criar `Account`, `World`, `Player` e `Province` com `world_id`, a partir das tabelas de partida (seção 3).
- Lobby de mundos: listar, entrar, sair (um mundo ativo por conta).
- Remover sala, eras, construções antigas (Fazenda, Celeiro, Mina, Porto, Curral, Acampamento, Biblioteca, Banco), comida e movimento de unidades; trocar o `game-rules.json` pelas regras v0.
- Cenário com os 9 estados como países, no lugar das 2 nações de teste.
- Mapa SVG colorido pelo país dono, com painel da província.
- **Portão:** criar um mundo, entrar com duas contas, ver o mapa e abrir uma província.

### Fase 1 — Núcleo econômico

- HP calculado na leitura, turno de trabalho, fábricas com salário, cota diária por província.
- Recursos aço, petróleo e eletrônicos, com os requisitos de Cientista.
- Quatro habilidades com timer, XP e nível.
- Viagem entre províncias.
- Prédios e índices, pagos por um tesouro de país provisório.
- Virada do dia (zera cotas, paga, recalcula índices) e notificações básicas.
- Telas: Perfil, Trabalho, Habilidades, Província, Fábrica.
- **Portão:** 20 jogadores de teste trabalham, sobem habilidade e constroem por 7 dias sem bug de economia.

### Fase 2 — Política e comunicação

- Os 9 países com governo provisório, cidadania e troca de cidadania.
- Partidos, eleições com Hamilton, parlamento com as leis básicas (imposto, orçamento, fronteira, transferência de província), gabinete.
- Calendário de fundação dos dias 0 a 7.
- Chats de mundo, país e partido, mensagem privada e moderação.
- Telas: País, Partido, Parlamento, Eleição, Mensagens.
- **Portão:** um mundo novo passa pela fundação, elege governo em todos os países e aprova uma lei de imposto.

### Fase 3 — Guerra

- Quartel, cinco unidades, vagas e navios só no litoral.
- Conquista com 24 horas de dano acumulado, saque e destruição de prédios.
- Felicidade, rebelião e independência; paz e cessar-fogo.
- Limite de um chefe de Estado por partido.
- Telas: Quartel, Guerras, Guerra (placar ao vivo).
- **Portão:** uma província troca de dono por guerra e outra por lei, sem erro de tesouro ou prédios.

### Fase 4 — Imprensa e mercado

- Artigos com voto ponderado, prêmio diário, jornais e comentários.
- Livro de ofertas por recurso, sem taxa, com embargo entre países.
- Transferência de dinheiro com limite diário.
- **Portão:** o artigo do dia é pago sozinho à meia-noite e uma oferta é comprada em partes.

### Fase 5 — Temporadas e retenção

- Fim normal e antecipado, vitória, hall da fama e mundo só leitura.
- Abertura automática de mundos por ocupação.
- Perfil global com títulos, medalhas e histórico.
- Missões diárias, diamantes e pílulas; premium só cosmético e de conforto.
- **Portão:** um mundo termina, gera o hall da fama e os jogadores entram num mundo novo.

### Fase 6 — Beta fechado

- Antiabuso (fila de multiconta, limites de ação) e painel de admin.
- Teste de carga com 300 jogadores num mundo.
- Ajuste dos números v0 com dados reais; push no navegador.
- **Portão:** uma temporada completa de 45 dias com jogadores reais, sem perda de dados.

---

## 3. Migração do código atual

O repositório hoje é um jogo de **partidas** (sala, nações, mapa, posição inicial, relógio econômico). O modelo novo é de **mundo persistente com jogadores individuais**. A migração é a Etapa 0, antes de qualquer sistema novo.

| Hoje | O que fazer | Vira |
|---|---|---|
| Cenário, `scenario_provinces`, `tools/mapdata`, `nordeste-regions.json` | Reaproveitar | Mapa do mundo |
| Tela de mapa (`MapScreen`, `ProvincePanel`, `projection`) | Reaproveitar e simplificar | Mapa SVG clicável |
| WebSocket (`RealtimeSender`, broadcasters) | Reaproveitar | Notificações e chat |
| `ProcessedCommand` (comandos idempotentes) | Reaproveitar | Proteção contra clique duplo em todas as ações |
| `EconomyClock` e `EconomyScheduler` | Reaproveitar | Agendador da virada do dia e dos prazos |
| `MatchEventLog` | Reaproveitar | Log de eventos do mundo |
| Leitura e validação do `game-rules.json` (`GameRules`, `GameRulesValidator`) | Reaproveitar | Regras v0 |
| `Match` | Transformar | `World` (status, início, fim) |
| `MatchParticipant` | Transformar | `Player` (um por conta por mundo) |
| `MatchProvince` | Transformar | `Province` (país dono, índices, cotas) |
| `MatchProvinceStock` | Transformar | Cota diária da província |
| `Room`, `RoomCommand`, sala `dev` | Descartar | Lobby de mundos |
| `MatchUnit` com movimento | Descartar | Unidades no quartel do jogador |
| Nações de teste, construções antigas e eras no `game-rules.json` | Descartar | — |

A produção, o consumo e a falta de comida por província (PR #39) já foram revertidos.

---

## 4. Estratégia de testes

### 4.1 Testes funcionais

- **Mundo:** criação, entrada, saída, um mundo ativo por conta, isolamento por `world_id`.
- **Energia e trabalho:** HP calculado pelo tempo, custo do turno, cota esgotada, salário pago.
- **Habilidades:** custo, timer, um upgrade por vez, teto e retorno decrescente.
- **Prédios e índices:** custo crescente, ranking recalculado na virada do dia.
- **Política:** Hamilton, voto único e imutável, maioria por tipo de lei, calendário de fundação.
- **Guerra:** soma de dano, vencedor, saque, destruição de prédios, felicidade.
- **Mercado:** compra parcial, oferta única por recurso, embargo.
- **Temporada:** fim normal, fim antecipado por 60% em 72 h, hall da fama, nada mecânico levado adiante.
- **Persistência:** reinício do servidor no meio de prazos (upgrade, guerra, eleição, virada do dia).

### 4.2 Testes de abuso

- trabalhar duas vezes com o mesmo HP por requisições simultâneas;
- subir duas habilidades ao mesmo tempo;
- votar duas vezes ou depois do fechamento;
- comprar a mesma oferta em paralelo além da quantidade;
- transferir dinheiro acima do limite diário em várias requisições;
- causar dano em guerra encerrada ou antes da preparação terminar;
- eleger dois chefes de Estado do mesmo partido;
- entrar em dois mundos com a mesma conta;
- reenviar o mesmo `commandId` com outra intenção.

---

## 5. Parâmetros configuráveis

Ficam em `game-rules.json`, nunca fixos no código:

- HP máximo, regeneração e custo do turno;
- produção por turno, salário mínimo, XP por turno e curva de nível;
- níveis para votar, fundar partido e ser eleito;
- custo e tempo de habilidade, teto e início do retorno decrescente;
- recursos, requisitos e custo de abertura de fábricas;
- cota diária por província e recurso;
- custo e escala de preço dos prédios;
- unidades (poder, Quartel mínimo, custo) e fórmula de vagas;
- durações de guerra, preparação, eleição e votação de lei;
- limiares de felicidade, rebelião e independência;
- calendário da temporada (fundação, primeira eleição, liberação de guerra, fim);
- condições de vitória (60% por 72 h);
- limite de jogadores por mundo e ocupação para abrir o próximo;
- custo e tempo de viagem;
- limite diário de transferência.

---

## 6. Riscos e medidas preventivas

| Risco | Consequência | Medida |
|---|---|---|
| Migração longa demais | Nenhum sistema novo avança | Etapa 0 com portão pequeno e bem definido |
| Economia inflacionada | Dinheiro perde valor no meio da temporada | Cotas diárias, salário mínimo e preços configuráveis; portão de 7 dias na Fase 1 |
| Mundo vazio | Política não acontece | Limite de 300 jogadores, abertura por ocupação, bônus para países vazios |
| Dominação por um grupo | Novatos desistem | Um chefe de Estado por partido, teto de habilidade, temporadas |
| Multiconta | Votos e economia manipulados | Login verificado, fila de revisão, limite de transferência |
| Prazos perdidos em reinício | Guerras ou eleições sem resultado | `termina_em` persistido e agendador com recuperação |
| Pay-to-win percebido | Comunidade rejeita o jogo | Premium só cosmético e de conforto |

---

## 7. Documentação

- `README.md` — visão rápida, estrutura e links;
- `Docs/01_CONTEXTO_DO_PROJETO.md` — regras do jogo, decisões e pendências;
- `Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md` — roadmap, portões, testes e riscos;
- `Docs/03_ARQUITETURA_E_STACK.md` — stack, arquitetura multi-mundo, contratos e segurança;
- `Docs/04_GUIA_DESENVOLVIMENTO_LOCAL.md` — instalação, execução e testes;
- `Docs/05_PIVO_SISTEMAS_ESTILO_DIPLOMACIA.md` — levantamento dos sistemas de referência (em elaboração);
- `Docs/Warzation — Análise do Diplomacia e plano de implementação.md` — análise que originou o pivô.

Toda mudança de regra atualiza primeiro o `01`, depois os portões e testes deste documento.

---

## 8. Orientação final à equipe

1. Migrar para o modelo de mundos antes de qualquer sistema novo.
2. Provar a economia com jogadores de verdade antes da política.
3. Provar a política antes da guerra: guerra depende de leis e de governo.
4. Só abrir o beta com uma temporada inteira testada do começo ao fim.

**Direção central:** o jogo é feito pelas decisões dos jogadores (quem governa, quais leis passam, quem entra em guerra), não pela quantidade de conteúdo. Cada fase deve deixar essas decisões mais possíveis e mais visíveis.
