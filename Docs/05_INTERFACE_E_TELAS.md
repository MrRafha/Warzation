# WARZATION — INTERFACE E TELAS

**Versão:** 1.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Inventário de telas do jogo. Regras em `01`, etapas em `02`, contratos em `03`. Telas da Etapa A1 entregues (ver seção 8).

---

## 1. Princípios

- **Painéis, listas e formulários.** O jogo é lido, não assistido. Nenhuma animação de jogo e nenhuma unidade desenhada no mapa.
- **Uma tela gráfica só:** o mapa SVG do cenário, com províncias clicáveis e coloridas pelo país dono.
- **Mobile first.** Tudo cabe numa coluna de 360 px; no desktop, a coluna central ganha uma lateral com chat e notícias.
- **Toda ação mostra o custo antes** (HP, dinheiro, recursos, tempo) e o resultado depois, vindo do servidor.
- **Tempo sempre relativo e ao vivo:** "termina em 12 min", "+5 HP em 3 min".
- **Nada de número inventado no cliente:** o que a tela mostra vem do estado do servidor.

---

## 2. Referência: o que o Diplomacia faz

Levantado nas telas do Diplomacia em 6/12/2026, versão web em português:

- **Barra inferior fixa** com seis abas: Início, Guerras, Mapa, Negócios, Imprensa e Perfil.
- **Início** em cartões empilhados:
  - aviso de guerra do país no topo, com atalho para a guerra;
  - cartão do jogador com tag do partido, nome, país e província, patente e nível, barra de XP;
  - HP com contador de regeneração e pílulas disponíveis;
  - posição no ranking do país;
  - situação mundial: guerras, regiões, países, partidos, jogadores, fábricas, ativos;
  - chat do país com regras e moderadores, anúncio do chefe de Estado e últimas notícias mundiais (guerras, alianças, cessar-fogo).
- **Negócios → Trabalho:**
  - cartão da fábrica com caixa, nível e ganhos esperados por turno (dinheiro e XP);
  - HP, recurso restante da província (ex.: 1650/1700), contador da próxima pílula, taxa salarial e bônus de nível;
  - botão de trabalhar e modo automático;
  - inventário de recursos.

O Warzation segue a mesma ideia de cartões e barra inferior, com outra identidade visual e sem o modo automático (premium não automatiza ações).

---

## 3. Estrutura de navegação

### 3.1 Cabeçalho fixo

Nome, nível e barra de XP, HP com contador, dinheiro e avatar (abre o Perfil); o sino de notificações só entra na Fase B, porque o original não tem notificações (Docs/02 §3.1). Mostra também o mundo e o dia ("Mundo 1 · dia 12"; com temporada, na Fase B, "dia 12/45").

### 3.2 Barra inferior

| Aba | Telas dentro |
|---|---|
| **Início** | Painel, missões diárias (notificações só na Fase B) |
| **Economia** | Trabalho, fábricas, habilidades, mercado, inventário |
| **Mapa** | Mapa SVG, província, viagem |
| **Política** | País, governo, parlamento, eleições, partido, gabinete |
| **Guerra** | Quartel, guerras abertas, placar de guerra |
| **Imprensa** | Artigos, editor, jornais |

Perfil, mensagens, configurações e hall da fama abrem pelo cabeçalho.

---

## 4. Telas

Cada tela lista o conteúdo, as ações (comandos) e a etapa em que nasce.

### 4.1 Entrada no jogo — Etapa A0, refeita depois da A5 (Docs/06, E1 a E3)

- Como no Diplomacia, não há lista de mundos nem escolha de país: um botão **Entrar no jogo** (`POST /api/v1/enter`). O servidor escolhe o mundo aberto e a província de menos jogadores; quem já tem personagem volta para ele.
- Sem mundo aberto, aparece o aviso do servidor. Só o admin abre mundo (`POST /api/v1/admin/worlds`).
- Primeiro acesso: antes do resto do jogo, a tela **Bem-vindo** mostra onde o jogador começa e pede a classe (`FirstClassStep`).
- (Fase B) Mundo encerrado: link para o hall da fama.

### 4.2 Início — Etapas 0 a 2

- Aviso de guerra ou eleição aberta no topo.
- Cartão do jogador (nível, XP, HP, localização, partido).
- Atalhos: trabalhar, upgrade em andamento, votar.
- Chat do país, anúncio do chefe de Estado, eventos do mundo.

### 4.3 Trabalho — Etapa A1

- Fábrica onde o jogador trabalha: dono, recurso, salário, caixa.
- Ganho esperado do turno: salário líquido, produção, XP.
- HP, cota restante da província para o recurso.
- Ação: trabalhar. Trocar de fábrica (lista das fábricas da província, ordenadas por salário).

### 4.4 Minhas fábricas — Etapa A1

- Lista das fábricas do jogador com caixa, nível, salário, trabalhadores do dia.
- Ações: abrir fábrica (mostra requisito de Cientista e depósito), depositar no caixa, mudar salário, subir nível.

### 4.5 Habilidades — Etapa A1

- As quatro habilidades com nível, efeito atual e efeito do próximo nível.
- Upgrade em andamento com contador.
- Ação: iniciar upgrade (mostra custo e tempo).

### 4.6 Mapa — Etapa A0

- SVG do cenário, cores por país, legenda, província do jogador destacada.
- Toque numa província abre o painel dela.

### 4.7 Província — Etapas A0 e A1

- País dono, governador, felicidade, imposto, litoral, depósitos.
- Índices (Educação, Militar, Desenvolvimento, Saúde) e prédios.
- Cotas do dia por recurso.
- Fábricas da província.
- Ações: viajar até aqui (custo e tempo), pedir obra (governador).

### 4.8 Mercado — Etapa A4

- Abas por recurso: ofertas ordenadas por preço, preço médio, gráfico de 2 em 2 horas.
- Minha oferta ativa.
- Ações: comprar (quantidade parcial), criar ou cancelar oferta.

### 4.9 País — Etapa A2

- Forma de governo, chefe de Estado, gabinete, tesouro, impostos, fronteira, felicidade.
- Províncias e cidadãos.
- Leis em votação e histórico de leis.
- Ação: pedir cidadania.

### 4.10 Parlamento — Etapa A2

- Cadeiras por partido (gráfico de barras simples).
- Leis em votação com prazo e placar.
- Ações: propor lei (formulário por tipo), votar.

### 4.11 Eleição — Etapa A2

- Listas por partido, prazo, regra (direta ou parlamentar).
- Ação: votar. Depois do fim: resultado e distribuição de cadeiras.

### 4.12 Partido — Etapa A2

- Nome, país, ideologia, membros, cargos, tesouro.
- Chat do partido.
- Ações: fundar, entrar, sair, nomear cargos, montar lista eleitoral.

### 4.13 Quartel — Etapa A3

- Vagas usadas/total, poder total, dano por ataque.
- Unidades com quantidade; unidades bloqueadas mostram o nível de Quartel que falta.
- Ações: recrutar (custo e vagas), desmontar.

### 4.14 Guerras — Etapa A3

- Guerras abertas do mundo, com lado do meu país em destaque.
- Placar de cada guerra (dano por lado, tempo restante, maiores contribuintes).
- Ação: atacar (custo de HP, dano previsto).
- Guerras de evento (Etapa A5, parte 5e): placar com os nomes dos lados, multiplicador de XP, prêmio e tempo restante; escolher o lado pede confirmação, porque ele não muda; depois, um botão de golpe pelo lado escolhido; no fim, quem venceu.

### 4.15 Imprensa — Etapa A4

- Abas: hoje, semana, meus artigos, jornais.
- Cartão do artigo: título, autor, categoria, pontos, comentários.
- Editor: título, categoria, texto com negrito e imagem por link, contador de caracteres e de tempo até o próximo artigo.
- Ações: publicar, votar, comentar.

### 4.16 Mensagens — Etapa A2

- Conversas privadas e canais (mundo, país, partido).
- Ações: enviar, denunciar.

### 4.17 Perfil — Etapas A1 e A5

- Do mundo: nível, habilidades, quartel, artigos, histórico de cargos.
- De outro jogador (`PlayerProfile`, aberto pelo nome em qualquer tela com `PlayerLink`, ou pela busca do Perfil): cartões da página Oyuncu Profili, sem saldo nem diamantes, com coroa do rei, biografia, históricos (`ProfileHistory`), mensagem, envio de dinheiro, Telegram e bloquear (Docs/01, seção 13.3).
- Configurações do perfil (`ProfileSettings`, na aba Perfil): biografia, Telegram e a sigla do partido antes do nome.
- Global (Fase B): temporadas jogadas, títulos, medalhas.

### 4.18 Missões diárias — Etapa A5

- Lista de missões com progresso e recompensa.
- Ação: resgatar.

### 4.19 Hall da fama — Fase B

- País vencedor, rankings de país, partido e jogador.

### 4.20 Admin — depois da Fase A

- Busca de jogador, log de eventos, fila de antiabuso.
- Ações: silenciar, suspender.

---

## 5. Componentes comuns

| Componente | Uso |
|---|---|
| Cartão | Bloco padrão de qualquer tela |
| Barra de progresso | XP, HP, cota, vagas, placar de guerra |
| Contador | Qualquer `termina_em` |
| Botão de ação com custo | Mostra HP, dinheiro e recursos gastos; desabilita com motivo quando não dá |
| Lista com filtro | Fábricas, ofertas, artigos, jogadores |
| Confirmação | Ações caras ou irreversíveis (abrir fábrica, declarar guerra, trocar cidadania) |
| Toast | Resultado de comando (e notificação nova, na Fase B) |

---

## 6. Estado e tempo real no cliente

- O estado vem de `PLAYER_STATE` e das rotas do mundo; o cliente não soma nem desconta saldo sozinho.
- Contadores rodam no cliente a partir do `termina_em` do servidor; ao zerar, o cliente pede o estado de novo.
- O HP exibido usa a mesma fórmula do servidor, só para animar o contador; a ação sempre é validada no servidor.
- Cada comando gera um `commandId` no cliente e é reenviado com o mesmo id em caso de erro de rede.

---

## 7. O que reaproveitar do Frontend atual

- `features/map` (`MapScreen`, `ProvincePanel`, `projection`, `labels`): base do mapa SVG.
- `lib/realtimeClient`, `lib/apiClient`, `lib/playerSession`: conexão, reconexão e token.
- `features/world` (`WorldLobby`, `WorldScreen`): lobby e tela do mundo da Etapa A0, nascidos do antigo lobby de partidas.
- `features/match` e `features/devRoom` saíram na Etapa A0.

---

## 8. Estado da implementação (Etapa A1)

- `features/world/WorldScreen`: cabeçalho do jogador (nível e XP, HP com o contador da regeneração, dinheiro, diamantes, pílulas, local e viagem) e as abas **Início, Trabalho, Fábricas, Habilidades, Mapa e Perfil**. As abas de Política, Guerra e Imprensa entram nas etapas delas.
- `features/economy`:
  - `WorkTab` (4.3): emprego, turno com o motivo quando não dá, último turno, pílulas e armazém. Sem emprego, lista as fábricas da província por salário.
  - `FactoriesTab` (4.4): caixa, salário, nível e abrir fábrica (com o requisito de Cientista).
  - `SkillsTab` (4.5): efeito atual e do próximo nível, custo e tempo, upgrade com contador, passivas e carreira acadêmica.
  - `ProvinceActions` (4.7, dentro do Mapa): índices e prédios com o preço do próximo, tesouro, construir, doar, fábricas, viagem com custo e carreira acadêmica.
  - `ProfileTab` (4.17): dados do jogador no mundo.
- Quando um prazo vence (próximo HP, chegada da viagem, fim do upgrade), o cliente pede `GET /me` de novo.
- Fora da A1 por enquanto: cotas do dia no painel da província (o servidor ainda não expõe) e o "ganho esperado" do turno (o servidor ainda não calcula antes de trabalhar).
