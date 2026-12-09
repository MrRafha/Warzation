# Warzation

Uma sala de operações no celular e no PC: mapa, números e prazos primeiro, enfeite nenhum.

Warzation é um jogo de estratégia política multiplayer jogado no navegador, em português do Brasil. **Celular e PC são plataformas de mesmo peso**: nenhuma é a versão reduzida da outra. O celular (390 × 844) pede uma coluna e o polegar; o PC (1440 × 900) aproveita a largura para mostrar mais coisa ao mesmo tempo. O jogador entra várias vezes ao dia por poucos minutos, em qualquer um dos dois. Por isso o visual parte de duas perguntas que **toda tela** responde à primeira olhada:

1. **O que dá para fazer agora?** — uma ação principal por tela, em `brand`.
2. **Quanto falta?** — toda coisa em andamento (viagem, obra, melhoria, eleição, guerra) mostra contagem regressiva em `timer` e uma barra de progresso.

Esta é a primeira versão do sistema, feita a partir do briefing de telas (sem marca, logo ou código de estilo anteriores). Cores, fontes e medidas abaixo são propostas para os mockups e podem mudar.

## Princípios

- **Painel de operações, não pôster de guerra.** O tema é guerra e política, mas a tela é uma ferramenta: fundo escuro e calmo, cor só onde há informação (lado da guerra, recurso, estado).
- **Números são o conteúdo.** Saldos, dano, preços e prazos usam `figure` / `timer` (mono), alinhados à direita em listas. Valores longos como `R$ 12.345.678` cabem sem quebrar.
- **Linhas, não sombras.** Cartões e listas se separam com `line` de 1px sobre `surface-100`. Profundidade só para o que fica por cima (menu lateral, busca, chat, confirmação).
- **Cantos quase retos.** `radius-sm` em cartões e botões; `radius-pill` só em chips de recurso e contadores.
- **Atacante × defensor sempre igual.** `attack` (laranja) à esquerda, `defense` (azul) à direita, em toda lista, placar e gráfico. Laranja × azul continua distinguível para daltônicos; mesmo assim, cada lado leva também o nome do país.

## Voz e textos

- Português do Brasil, direto, verbo no imperativo nos botões: **Trabalhar**, **Viajar para esta província**, **Dar lance**, **Atacar**.
- Botão com custo mostra o custo dentro dele: `Atacar · R$ 1.200`.
- Bloqueio sempre diz o motivo e o prazo: "Você está viajando, faltam 12 min"; "Vida insuficiente".
- Tempo relativo curto: "há 3 h", "faltam 2 d 4 h".
- Estado vazio = frase + ação: "Nenhuma guerra aberta." **Declarar guerra**.
- Nomes de até 50 caracteres truncam com reticências numa linha; o nome completo aparece no toque/perfil.

## Cor

Dois temas. O **escuro** ("Sala de guerra") é o padrão; o **claro** ("Carta de papel") existe para quem joga de dia ou em ambiente claro. Os dois temas valem igual no celular e no PC.

| Papel | Tokens | Regra |
| --- | --- | --- |
| Base | `bg`, `surface-100/200/300`, `line`, `line-strong` | 90% da tela. |
| Texto | `ink`, `ink-muted` | `ink-muted` só para metadados, nunca para valores. |
| Ação | `brand`, `on-brand` | Uma ação principal por tela; aba ativa; barra de XP. |
| Guerra | `attack`, `defense` | Só para os lados da guerra. Não usar como "perigo" ou "info". |
| Estado | `positive`, `negative`, `notice` | Sempre com sinal (+ / −) ou ícone junto. |
| Recursos | `res-money`, `res-diamond`, `res-gold`, `res-oil`, `res-leather`, `res-trm` | Só no ícone do recurso. O número fica em `ink`. Petróleo usa o mesmo azul de `defense`: nunca os dois no mesmo componente. |
| Destaques | `highlight-bg`, `auto-bg`/`auto-line`, `alert-war-*`, `alert-danger-*` | O que é seu (Seu emprego), o que roda sozinho (trabalho automático), aviso de guerra, censura e confirmação de denúncia. |
| Situação mundial | `tile-*-bg`, `tile-*-line`, `tile-label` | Só nos 7 blocos da Situação mundial. |
| Jogadores e países | `avatar-1..8`, `avatar-ink`, `country-1..10` | Iniciais sem foto; cores de país são exemplo, o jogo gera as reais. |

**Mapa:** províncias pintadas pela cor do país dono (cores dos países ficam fora deste sistema, geradas pelo jogo), contorno em `bg` de 1px, capital com marcador em `ink`, posição do jogador com anel `brand`.

## Tipografia

Três famílias do Google Fonts:

- **Big Shoulders Display** (`display`) — condensada e firme, para placar, títulos e rótulos em caixa alta (`label`).
- **IBM Plex Sans** (`sans`) — texto, listas, chat e artigos.
- **IBM Plex Mono** (`mono`) — todo número que muda: saldo, dano, preço, quantidade e contagem regressiva.

Carregar: `https://fonts.googleapis.com/css2?family=Big+Shoulders+Display:wght@700;800&family=IBM+Plex+Mono:wght@500&family=IBM+Plex+Sans:wght@400;600&display=swap`

## Celular e PC

Toda tela é desenhada nas duas larguras. Mesmas telas, mesma navegação e mesmos dados; muda a arrumação.

| | Celular (< `bp-tablet`) | Tablet (`bp-tablet`–`bp-desktop`) | PC (≥ `bp-desktop`) |
| --- | --- | --- | --- |
| Navegação | 6 abas embaixo (`tabbar-h`) | 6 abas embaixo | Trilho lateral fixo à esquerda (`sidebar-w`) com as 6 seções e, abaixo delas, as seções do menu (Tarefas, Mundo, Gestão, Atividades) |
| Barra de cima | título, ‹ Voltar, busca, notificações, mensagens, menu | igual | título, campo de busca aberto, chips de recurso, notificações, mensagens |
| Conteúdo | uma coluna, margem `space-4` | duas colunas quando a tela tem blocos independentes | grade de até 3 colunas, margem `space-6`, largura máx. `content-max` |
| Painéis | abrem em tela cheia ou de baixo para cima | idem | abrem ao lado (painel da província à direita do mapa; chat do país fixo à direita) |
| Chat | botão flutuante | botão flutuante | coluna à direita, recolhível |

- **Celular:** alvos de toque de no mínimo `tap-min` (44px); ação principal ao alcance do polegar (fim da tela ou do cartão).
- **PC:** estados de hover e foco visíveis em toda linha clicável (`surface-300`); atalhos de teclado nas ações frequentes (busca com `/`, Esc fecha painéis); tabelas podem mostrar colunas que no celular ficam escondidas (ex.: saldo depois no Histórico econômico, dono e salário lado a lado nas fábricas).
- **Mapa e sala da guerra** usam a largura toda no PC; no celular, mapa em tela cheia com o painel por cima.
- Os mockups saem sempre em par: 390 × 844 e 1440 × 900.

## Espaço e medidas

- Margem lateral: `space-4` no celular, `space-6` no PC. Entre seções: `space-6`.
- Aba ativa (celular) e item ativo do trilho (PC) = ícone e rótulo em `brand` + traço de 2px (em cima na aba, à esquerda no trilho).

## Padrões que se repetem

- **Chip de recurso:** ponto/ícone na cor `res-*`, número em `figure`, fundo `surface-200`, `radius-pill`.
- **Contador (badge):** `brand` com `on-brand`, `radius-pill`, mínimo 18px.
- **Barra de progresso:** trilho `surface-300`, preenchimento `brand` (ou `attack`/`defense` na guerra), 4px de altura, com `timer` ao lado.
- **Placar de guerra:** duas barras proporcionais `attack` | `defense` numa só linha, dano em `display` em cima de cada lado.
- **Faixas de aviso no topo:** fundo `surface-200`, ícone na cor do estado (`notice`, `negative`), texto em `ink` e, se houver, a ação à direita ("Tentar de novo").
- **Confirmação** antes de declarar guerra, denunciar ou gastar diamantes: janela com custo destacado em `figure` e botão principal com o verbo ("Declarar guerra"), nunca "OK".

## Regras do jogo que mudam a interface

- **Diamante não tem mercado.** O Mercado negocia petróleo, ouro, couro e TRM; diamante só nos Leilões (com aviso e link no Mercado). Fábricas de diamante existem e aparecem nas vagas e nos leilões.
- **Um emprego por vez.** A fábrica onde o jogador trabalha aparece separada, em `highlight-bg` com borda `brand` e o rótulo "Seu emprego", com o único botão **Trabalhar**. As outras vagas têm **Trocar** (secundário). O trabalho automático roda na fábrica do emprego.
- **Tesouros guardam recursos.** Tesouro de país, de província e de partido mostram dinheiro + os 5 recursos, com Doar (escolhendo o que doar) e extrato em que cada linha diz o dinheiro e os recursos que entraram ou saíram.
- **Obras custam dinheiro, recursos e tempo.** Todo custo de construção ou melhoria lista os três, com o ícone de cada recurso.
- **Partido tem porta-voz.** Página do partido (o seu e o de outros) mostra manifesto e uma seção própria "Artigos do porta-voz". O presidente escolhe o porta-voz.
- **Artigo pode ser avulso.** Jogador publica no próprio jornal ou no próprio nome. Avulso leva o selo **Avulso** (`res-diamond`) no lugar do nome do jornal; jornal oficial leva **Oficial** (`brand`) e o ícone do governo no lugar da foto.

## Jogadores: foto e identidade

Para ninguém confundir pessoas de nome parecido, todo lugar que mostra o que alguém disse ou fez mostra também quem:

- **Foto** em quadrado com `radius-avatar`: `avatar-sm` (24) em listas, rankings e lances; `avatar-md` (32) em chat e comentários; `avatar-lg` (64) no perfil do celular; `avatar-xl` (96) no perfil do PC.
- **Sem foto:** iniciais em `avatar-ink` sobre `avatar-1..8`, cor fixa por pessoa.
- **Id** (`id #2041`) no perfil, na busca e no cabeçalho de artigo.
- Sigla do partido ao lado do nome em chat, comentários, ranking e Parlamento, com a borda na cor do partido.
- Mensagens que você mesmo envia ficam à direita, sem foto.

## Situação mundial

Sete blocos em grade (3 em cima, 4 embaixo), cada um com fundo `tile-*-bg`, borda `tile-*-line`, número em `figure` e um desenho de traço a 40% no canto: espadas (guerras), área com marcador (províncias), bandeira (países), medalha (partidos), pessoas (jogadores), fábrica (fábricas), pulso (ativos hoje). O desenho nunca passa do número.

## Mais padrões

- **Abas de seção** (sala da guerra, Meu país, Meu partido, Imprensa): texto 13px, ativa em `brand` com traço de 2px embaixo. No celular rolam para o lado quando não cabem.
- **Filtros** em pílula (`radius-pill`): ativo em `surface-300`, os outros só com borda `line`.
- **Confirmação no lugar** para ações pequenas e sem volta (denunciar mensagem): caixa `alert-danger-bg` logo abaixo do item, com Cancelar e o verbo. Ações caras (declarar guerra, gastar diamantes) usam janela com `scrim` atrás.
- **Área do mapa** antes de carregar: caixa tracejada `line-strong` sobre `map-area`, com ícone e "Mapa do jogo". A legenda, o seletor Mapa/Lista e o zoom ficam por cima.
- **Tema claro** em uso: todas as telas existem nos dois temas; os tons novos acima têm versão clara própria.

## Entrada, tutorial e conta

- **Login:** e-mail e senha, com abas **Entrar | Criar conta** logo abaixo do título (as abas trocam o formulário). Não existe escolha de mundo: conta nova entra no mundo mais recente.
- **Marca no celular:** capacete de soldado com uma caneta atravessada, em `brand`, sobre o nome em Big Shoulders 800.
- **Globo no PC:** globo 3D pontilhado em WebGL (biblioteca [cobe](https://github.com/shuding/cobe)), estilo radar: pontos azul-petróleo, brilho suave, rotação lenta, grande e cortado no canto inferior esquerdo, com nome e texto em cima. As regiões que já existem no jogo brilham em `brand` (hoje: o Nordeste); cada região nova do mapa entra na lista de regiões acesas. Para quem pediu menos movimento, o globo fica parado; sem WebGL, mostra um aviso.
- **Tutorial após o primeiro login:** 6 passos com barra de progresso. Passo 1 é o perfil, numa janela por cima: foto, nome no jogo (id único ao lado) e classe (escolha única, cartões 2×2 no celular, 4 em linha no PC). Os passos seguintes destacam uma área de cada vez: o resto escurece (`scrim`), a área ganha borda `brand` e um balão explica, com Pular tour, Voltar e Próximo.

## Missões, mensagens e notificações

- **Missões** ficam no menu lateral: no celular abrem dentro do próprio menu; no PC num painel ao lado do menu. Diárias (com tempo até renovar) e de início, cada uma com barra, recompensa e **Receber**; recebidas ficam riscadas e apagadas.
- **Mensagens:** lista com foto, sigla, última mensagem e contador; conversa com foto, id e "online" no topo; as suas à direita em `tile-country-bg`, as dos outros em `surface-200`.
- **Notificações:** lista agrupada por dia, com ícone por tipo (guerra em `attack`, dinheiro em `positive`, lance coberto em `negative`…), ponto `brand` nas não lidas, ação curta quando existe (Ir para a guerra, Receber, Dar lance), filtros e "Marcar todas como lidas". No PC abrem como painel sob o sino.

## Carregando e vazio

- **Carregando:** esqueleto com a forma da tela (blocos `surface-200` pulsando devagar; parados para quem pediu menos movimento) e uma linha de status. Nunca um spinner sozinho no meio da tela.
- **Vazio:** ícone de traço em `line-strong`, título em Big Shoulders, uma frase dizendo por que está vazio e a ação que resolve como botão principal (ex.: "Nenhuma guerra aberta" → **Declarar guerra**), mais um atalho secundário.

## Admin (só PC)

- Menu próprio (Painel, Jogadores, Moderação, Avisos e eventos, Mundos, Modo observador) e o rótulo "Painel do admin" em `negative`.
- **Moderação:** cada denúncia mostra onde foi, autor com foto e sigla, o conteúdo e quantas denúncias tem, com Ver no contexto, Ignorar, Remover e Banir (este em `negative`).
- **Modo observador:** o admin vê o mundo como jogador, com conta admin e sem perfil no mundo. Faixa `alert-danger-bg` fixa no topo com Capturar tela e Voltar ao painel; ações de jogo ficam apagadas; perfis e partidos denunciados ganham um quadro com as denúncias e Capturar, Advertir e Banir.

## Iconografia

Ícones de traço de 1.5px, cantos retos, 20px nas listas e 24px nas abas (ex.: a biblioteca Lucide, licença ISC). Cada recurso tem um ícone fixo na sua cor `res-*`: cédula, pedra, barra, galão, pedaço de couro e frasco químico (grupo de assets **Recursos**). Recurso aparece sempre com ícone, nunca com bolinha de cor. A marca é o **capacete com caneta** (grupo de assets **Marca**), usado no celular; no PC o nome **Warzation** em Big Shoulders Display 800 aparece sozinho, com o globo.

## Acessibilidade

- Texto 4.5:1 nos dois temas (`ink-muted` incluído); bordas de campo e foco 3:1 (`line-strong`).
- Nada depende só de cor: ganho/perda com sinal, lados da guerra com nome, recursos com ícone.
- Contagens regressivas atualizam visualmente a cada segundo, mas só anunciam para leitor de tela ao terminar.
