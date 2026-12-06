# WARZATION — DIREÇÃO DE DESENVOLVIMENTO

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Plano de execução após o pivô para jogo focado em sistemas.  
**Documentos de referência:** `01_CONTEXTO_DO_PROJETO.md` (regras), `03_ARQUITETURA_E_STACK.md` (arquitetura) e `05_INTERFACE_E_TELAS.md` (telas).

Este documento transforma as regras em etapas de entrega, com critérios de aceitação, testes e riscos.

---

## 1. Objetivo

Entregar um jogo de estratégia política para navegador em que o ciclo principal seja:

**entrar num mundo → escolher um país → trabalhar e investir → subir habilidades → entrar num partido e votar → governar, legislar e escrever → lutar pelas províncias → terminar a temporada no hall da fama → entrar num mundo novo.**

### 1.1 Princípios

- **Servidor autoritativo:** o cliente envia comandos; o servidor valida e decide.
- **Tempo persistente:** prazos avançam sem jogadores conectados.
- **Dados configuráveis:** custos, tempos e limiares ficam em `game-rules.json`.
- **Sistemas antes de conteúdo:** cada sistema fecha com testes antes do próximo.
- **Painéis antes de gráficos:** toda funcionalidade nasce como painel; o mapa SVG é a única tela gráfica.
- **Rastreabilidade:** todo evento importante entra no log do mundo.

---

## 2. Escopo do beta fechado

A versão para teste fechado (fim da Fase 6) contém:

| Sistema | Escopo |
|---|---|
| Mundos | Lobby, temporada de 45 dias, abertura automática, hall da fama |
| Mapa | Nordeste com 24 províncias, mapa SVG clicável |
| Jogador | Conta, nível e XP, HP, cidadania, localização, viagem |
| Economia | Trabalho, fábricas, aço, petróleo e eletrônicos, cotas, impostos |
| Habilidades | Quartel, Técnicas de Guerra, Cientista, Suprimento |
| Províncias | Quatro prédios, índices, governador |
| Política | Partidos, eleições, parlamento, leis básicas e de guerra, gabinete |
| Guerra | Cinco unidades, vagas, conquista, rebelião, independência, paz |
| Imprensa | Artigos, votos ponderados, prêmio diário, jornais |
| Mercado | Livro de ofertas, embargo, transferência com limite |
| Comunicação | Chats, mensagens, notificações, moderação |
| Retenção | Missões diárias, diamantes, pílulas, premium cosmético |
| Integridade | Antiabuso e painel de admin |

### 2.1 Fora do escopo do beta

- Eras, árvore de pesquisa e marcos de era.
- Movimento de tropas no mapa, estradas como conexões, logística de comida, cercos.
- Cenário das Américas inteiras (vem depois do beta, com o mesmo motor).
- Aplicativo nativo; o jogo é web responsivo.
- Itens de combate temporários e baús.

---

## 3. Etapas

Cada etapa termina num **portão**: um teste que prova que ela funciona. Não se começa a próxima com o portão aberto.

### Etapa 0 — Fundação do modelo novo (concluída)

Objetivo: trocar o modelo de partidas pelo de mundo persistente, reaproveitando a base (ver `03`, seção Migração).

- `Account` (conta global) e `World` (a partir de `Match`), com status `SCHEDULED`, `OPEN`, `RUNNING`, `FINISHED`, `ARCHIVED`.
- `Player` (a partir de `MatchParticipant`): um por conta por mundo, com cidadania e localização.
- `Country` criado a partir dos estados do cenário; `Province` com país dono.
- Lobby de mundos: listar, entrar escolhendo país, sair.
- Remover sala de desenvolvimento, eras e construções antigas; `game-rules.json` com as regras v0.
- Mapa SVG colorido pelo país dono, com painel da província.
- **Portão:** criar um mundo, entrar com duas contas em países diferentes, ver o mapa colorido e abrir uma província; reiniciar o Backend e ver o mesmo estado.
- **Entregue:** PRs #43 (Backend), #44 (Frontend) e o da limpeza. Além do previsto, o relógio do #38 virou a virada do dia de cada mundo (`DayClock`), base da Etapa 1. O portão é coberto por `WorldPersistenceAfterRestartTests` e pelo smoke com PostgreSQL do CI.

### Etapa 1 — Núcleo econômico

- HP calculado na leitura; pílulas.
- Fábricas: abrir, salário, caixa, nível; turno de trabalho com produção e salário.
- Aço, petróleo e eletrônicos com requisitos de Cientista e depósito.
- Cota diária por província.
- Quatro habilidades com timer, XP e nível.
- Viagem entre províncias.
- Prédios e índices pagos pelo tesouro provisório do país.
- Virada do dia: zera cotas, recalcula índices.
- Notificações básicas (upgrade pronto, HP cheio).
- Telas: Início, Trabalho, Habilidades, Província, Fábrica, Perfil.
- **Portão:** 20 jogadores de teste trabalham, sobem habilidade e constroem por 7 dias sem bug de economia (nenhum saldo negativo, nenhuma produção acima da cota, nenhum upgrade duplicado).

### Etapa 2 — Política e comunicação

- Governo provisório, calendário de fundação (dias 0 a 7).
- Cidadania e troca de cidadania.
- Partidos com cargos e tesouro.
- Eleições com Hamilton; formas de governo.
- Parlamento com as leis básicas; gabinete.
- Impostos de renda e de província; felicidade.
- Chats de mundo, país e partido; mensagem privada; moderação.
- Telas: País, Partido, Parlamento, Eleição, Mensagens.
- **Portão:** um mundo novo passa pela fundação, elege governo em todos os países e aprova uma lei de imposto que muda o salário líquido.

### Etapa 3 — Guerra

- Quartel, cinco unidades, vagas, desmontar.
- Leis de autorização de guerra, paz, cessar-fogo e aliança.
- Conquista com 24 horas de dano acumulado; saque e destruição de prédios.
- Rebelião e independência.
- Limite de um chefe de Estado por partido.
- Telas: Quartel, Guerras, Guerra (placar).
- **Portão:** uma província troca de dono por guerra e outra por lei, sem erro de tesouro ou de prédios; uma rebelião troca o chefe de Estado.

### Etapa 4 — Imprensa e mercado

- Artigos, votos ponderados, comentários, prêmio diário.
- Jornais com equipe e assinantes.
- Livro de ofertas, embargo, histórico de preço.
- Transferência de dinheiro com limite.
- Telas: Imprensa, Artigo, Editor, Jornal, Mercado.
- **Portão:** o artigo do dia é pago sozinho à meia-noite; uma oferta é comprada em partes por dois jogadores ao mesmo tempo sem vender mais do que existe.

### Etapa 5 — Temporadas e retenção

- Calendário completo, fim normal e antecipado, hall da fama, modo só leitura.
- Abertura automática de mundos por ocupação.
- Perfil global com títulos, medalhas e histórico.
- Missões diárias, diamantes e premium cosmético.
- **Portão:** um mundo acelerado termina, gera o hall da fama e os jogadores entram num mundo novo com tudo zerado, menos o perfil global.

### Etapa 6 — Beta fechado

- Antiabuso: fila de multiconta, limites de ação.
- Painel de admin: buscar jogador, ver log, silenciar, suspender.
- Teste de carga com 300 jogadores simulados num mundo.
- Ajuste dos números v0 com dados reais; push no navegador.
- **Portão:** uma temporada completa de 45 dias com jogadores reais, sem perda de dados.

---

## 4. Critérios de aceitação por sistema

### 4.1 Mundo e jogador

- Uma conta não entra em dois mundos ativos.
- Um mundo cheio recusa entradas com erro explícito.
- HP nunca passa de 100 nem fica negativo; o valor lido é o mesmo antes e depois de reiniciar.

### 4.2 Economia

- Trabalhar sem 100 HP é recusado.
- A soma produzida numa província num dia nunca passa da cota.
- O salário sai do caixa da fábrica; fábrica sem caixa não aceita trabalho.
- Fábrica de petróleo só abre com Cientista 25 em província com depósito.

### 4.3 Habilidades

- Só um upgrade ativo por jogador; o segundo é recusado.
- O upgrade termina no horário salvo, mesmo com o servidor desligado no meio.
- O custo é cobrado uma vez, mesmo com comando reenviado.

### 4.4 Política

- Voto duplicado é recusado; voto é imutável.
- A distribuição de cadeiras bate com o método Hamilton em casos de teste com empate.
- Lei só tem efeito depois de aprovada e no horário do fim da votação.
- Trocar de cidadania remove cargo e partido conforme a regra.

### 4.5 Guerra

- Guerra sem lei de autorização é recusada.
- Província sem fronteira com o alvo não pode atacar.
- Ataque sem vagas preenchidas causa dano zero, não erro.
- O vencedor é decidido pela soma de dano no fim das 24 horas, mesmo com o servidor reiniciado durante a guerra.

### 4.6 Imprensa e mercado

- Segundo artigo antes de 60 minutos é recusado.
- Voto de nível 1 vale 1; de nível 50, vale 10.
- Compra de mais unidades do que a oferta tem compra só o que existe.

### 4.7 Persistência

- Todo estado sobrevive a reinício.
- Prazos vencidos durante o desligamento são processados na volta, na ordem.

---

## 5. Estratégia de testes

### 5.1 Testes automatizados

- Unidade: fórmulas (HP, dano, felicidade, Hamilton, custo de habilidade).
- Integração: comandos com banco H2, incluindo reenvio e concorrência.
- Tempo: relógio controlado para upgrades, virada do dia, eleições e guerras.
- WebSocket: dois clientes recebem a mesma notificação.

### 5.2 Testes de abuso

- Clique duplo e reenvio em todo comando que gasta dinheiro.
- Duas compras simultâneas da mesma oferta.
- Dois votos simultâneos do mesmo jogador.
- Trabalho em província onde o jogador não está.
- Comando com `playerId` forjado no corpo.
- Transferências acima do limite diário em várias chamadas.

### 5.3 Modo acelerado

`GAME_SPEED` acelera todos os prazos (upgrades, virada do dia, eleições, guerras, temporada) para testar uma temporada em horas.

---

## 6. Parâmetros configuráveis

Todos em `game-rules.json`:

- calendário da temporada e limite de jogadores por mundo;
- HP, regeneração, custo de trabalho, produção base, salário mínimo;
- XP por ação e curva de nível; níveis para votar e fundar partido;
- custo e tempo de habilidades, teto e retorno decrescente;
- recursos, requisitos de fábrica, custo de abertura, cotas;
- custo e efeito de prédios, cálculo de índice;
- unidades, vagas, custo de ataque;
- prazos de eleição, lei, guerra, preparação, paz;
- fórmulas de felicidade e limiares de rebelião e independência;
- imprensa: intervalo de artigo, peso do voto, prêmio;
- mercado: limite de oferta, limite de transferência;
- viagem: custo e tempo.

---

## 7. Riscos

| Risco | Prevenção |
|---|---|
| Mundo vazio no começo, política sem gente | Limite de 300 por mundo; só abrir mundo novo com o anterior a 80%; beta com grupo fechado |
| Economia inflacionada | Cotas por província, salário do caixa da fábrica, testes de 7 dias no portão da Etapa 1 |
| Um partido dominar o mundo | Um chefe de Estado por partido; temporada com fim |
| Multicontas | Login verificado, fila de revisão, limites de transferência |
| Escopo crescer de novo | Seção 2.1; qualquer volta de era ou movimento exige decisão em `01`, seção 0 |
| Prazos perdidos com servidor desligado | Tudo por `termina_em`, processado na volta (ver `03`) |

---

## 8. Documentação

- Regras novas ou alteradas entram primeiro em `01`.
- Rotas e mensagens novas entram em `03`.
- Telas novas entram em `05`.
- Cada PR que muda regra cita a seção do `01`.

---

## 9. Decisões pendentes

- Valor da cota diária por província (Etapa 1).
- Custo de subir nível de fábrica (Etapa 1).
- Se o ataque exige estar perto da frente (hoje: qualquer lugar).
- Preço do premium (Etapa 5).
- Idiomas da imprensa no beta (proposta: só português).
