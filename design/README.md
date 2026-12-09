# Design do Warzation

Mockups do redesign feitos a partir de `Docs/05_INTERFACE_E_TELAS.md` / briefing de telas. Tudo aqui é referência visual para implementar no `Frontend/`: as telas, a navegação e os dados continuam os do jogo; muda a aparência.

Origem: canvas "Warzation — Moldura e Início" e design system "Warzation" no Claude (artefatos). Esta pasta é uma cópia de 09/12/2026.

## O que tem aqui

| Pasta | Conteúdo |
| --- | --- |
| `design-system/README.md` | **Leia primeiro.** Livro da marca: princípios, cores e quando usar cada uma, tipografia, celular × PC, padrões de componentes, regras do jogo que mudam a interface, estados, admin. |
| `design-system/tokens.json` | Todos os tokens (64 cores nos temas escuro e claro, tipografia, espaçamento, cantos, medidas). Fonte da verdade. |
| `design-system/assets/` | Ícones dos 6 recursos (SVG) e a marca (capacete com caneta). |
| `Frontend/src/styles/tokens.css` | Variáveis CSS geradas dos tokens (mudou de lugar: agora está no Frontend). Tema escuro padrão; claro com `data-theme="light"` no `<html>`. |
| `Frontend/src/styles/ui.css` | Peças comuns: `.lbl`, `.fig`, `.btn`, `.btn2`, `.sm`, `.mut`, `.atk`, `.def`, `progress.bar`. |
| `telas/escuro/`, `telas/claro/` | 90 telas em cada tema, celular (390×844) e PC (1440×900). |
| `telas/canvas.json` | Posição e título de cada tela no canvas original. |

## Como implementar

- CSS puro, um arquivo por área em `Frontend/src/styles/`, importado pelo componente. Sem Tailwind, sem CSS-in-JS, sem biblioteca de UI.
- Cores, fontes e medidas só pelas variáveis de `tokens.css` (`var(--surface-100)`, `var(--font-mono)`, `var(--space-4)`…).
- Não existem mais variáveis próprias por área (`--frame-*`, `--pol-*`): tudo usa direto as do `tokens.css`.
- Tema: o botão **Tema claro / Tema escuro** fica no rodapé do menu lateral; a escolha fica em `localStorage` (`warzation.theme`) e é aplicada no `<html>` antes de montar o app (`Frontend/src/lib/theme.ts`).
- Erro ao carregar: use `ErrorState` (`features/states/States.tsx`), a faixa com "Tentar de novo".
- Celular primeiro (390 × 844); PC a partir de 1200px, com o menu lateral fixo de 240px.

## Como ler as telas

Cada `.html` é um "Design Component" do canvas do Claude: HTML com estilos inline, mais as tags `<x-dc>`, `<helmet>`, `<sc-if>` e um `<script type="text/x-dc">`. Fora do canvas, abrir no navegador mostra o layout quase todo, mas sem o runtime (`support.js`) o que é dinâmico não funciona. Use como referência de **estrutura, medidas, cores e textos**, não como componente pronto.

Convenções que valem para todas:

- Celular: barra de cima 52px, 6 abas embaixo 64px, margem 16px, alvo de toque ≥ 44px.
- PC: menu lateral fixo de 240px (6 seções + seções do menu), barra de cima com busca aberta e chips de recurso, conteúdo em até 3 colunas.
- Números em IBM Plex Mono; títulos em Big Shoulders Display; texto em IBM Plex Sans.
- Os textos, nomes, números e eventos são **de exemplo**.

## Pontos que são mockup (trocar pelos reais)

- **Classes** (Estrategista, Industrial, Orador, Comerciante) e **habilidades** (Trabalho pesado, Logística, Tática, Oratória). O README do projeto cita outras habilidades (Quartel, Técnicas de Guerra, Cientista, Suprimento): seguir o jogo.
- Missões, recompensas, prédios do partido, custos, requisitos da fundação de país, tipos de notificação.
- **Mapa:** as telas mostram só a área reservada ("Mapa do jogo"); o mapa real das províncias entra ali.

## Globo do login (PC)

`telas/escuro/LoginPC.html` usa a biblioteca [cobe](https://github.com/shuding/cobe) 0.6.3 (WebGL). No projeto: `npm install cobe`. As opções estão no script da tela (`start()`): pontos azul-petróleo, Nordeste em dourado pela lista `REGIOES` (adicionar regiões conforme o mapa crescer), `phi` 5.6 / `theta` −0.4 para começar com o Nordeste de frente, rotação parada com `prefers-reduced-motion`.

## Índice das telas

### Tema escuro

| Tela | Arquivo | Tamanho |
| --- | --- | --- |
| Início — celular | `telas/escuro/Main.html` | 390×844 |
| Início — PC 1440 | `telas/escuro/InicioPC.html` | 1440×900 |
| Moldura — menu lateral (celular) | `telas/escuro/Menu.html` | 390×844 |
| Moldura — busca global (celular) | `telas/escuro/Busca.html` | 390×844 |
| Moldura — painel de chat (celular) | `telas/escuro/Chat.html` | 390×844 |
| Moldura — faixas de aviso e Subiu de nível | `telas/escuro/Avisos.html` | 390×844 |
| Moldura — busca global aberta (PC) | `telas/escuro/BuscaPC.html` | 1440×900 |
| Moldura — faixas de aviso e Subiu de nível (PC) | `telas/escuro/AvisosPC.html` | 1440×900 |
| Guerras — lista (celular) | `telas/escuro/GuerrasLista.html` | 390×844 |
| Guerras — sala da guerra (celular) | `telas/escuro/GuerraSala.html` | 390×844 |
| Guerras — Quartel (celular) | `telas/escuro/Quartel.html` | 390×844 |
| Guerras — declarar guerra (celular) | `telas/escuro/DeclararGuerra.html` | 390×844 |
| Guerras — lista + sala da guerra (PC) | `telas/escuro/GuerrasPC.html` | 1440×900 |
| Guerras — sala, aba Dano por hora (celular) | `telas/escuro/GuerraSalaGrafico.html` | 390×844 |
| Guerras — sala, aba Chat com denúncia (celular) | `telas/escuro/GuerraSalaChat.html` | 390×844 |
| Guerras — Quartel (PC) | `telas/escuro/QuartelPC.html` | 1440×900 |
| Guerras — declarar guerra + confirmação (PC) | `telas/escuro/DeclararGuerraPC.html` | 1440×900 |
| Mapa — com província selecionada (celular) | `telas/escuro/MapaCel.html` | 390×844 |
| Mapa — painel da província aberto (celular) | `telas/escuro/ProvinciaCel.html` | 390×844 |
| Mapa — mapa + painel da província (PC) | `telas/escuro/MapaPC.html` | 1440×900 |
| Mapa — modo Lista (celular) | `telas/escuro/MapaLista.html` | 390×844 |
| Negócios — fábricas da região (celular) | `telas/escuro/NegociosCel.html` | 390×844 |
| Negócios — minhas fábricas (celular) | `telas/escuro/MinhasFabricasCel.html` | 390×844 |
| Negócios — Mercado (celular) | `telas/escuro/MercadoCel.html` | 390×844 |
| Negócios — Leilões (celular) | `telas/escuro/LeiloesCel.html` | 390×844 |
| Negócios — Histórico econômico (celular) | `telas/escuro/HistoricoCel.html` | 390×844 |
| Negócios (PC) | `telas/escuro/NegociosPC.html` | 1440×900 |
| Negócios — Histórico econômico (PC) | `telas/escuro/HistoricoPC.html` | 1440×900 |
| Negócios — Mercado (PC) | `telas/escuro/MercadoPC.html` | 1440×900 |
| Negócios — Leilões (PC) | `telas/escuro/LeiloesPC.html` | 1440×900 |
| Perfil — meu perfil (celular) | `telas/escuro/PerfilCel.html` | 390×844 |
| Perfil — outro jogador (celular) | `telas/escuro/OutroJogadorCel.html` | 390×844 |
| Perfil — meu perfil (PC) | `telas/escuro/PerfilPC.html` | 1440×900 |
| Perfil — outro jogador (PC) | `telas/escuro/OutroJogadorPC.html` | 1440×900 |
| Política — Meu país — visão geral (celular) | `telas/escuro/MeuPais.html` | 390×844 |
| Política — Meu país — governo (celular) | `telas/escuro/MeuPaisGoverno.html` | 390×844 |
| Política — Parlamento (celular) | `telas/escuro/Parlamento.html` | 390×844 |
| Política — Eleições (celular) | `telas/escuro/Eleicoes.html` | 390×844 |
| Política — Diplomacia (celular) | `telas/escuro/Diplomacia.html` | 390×844 |
| Política — Partidos — sem partido / fundando (celular) | `telas/escuro/SemPartido.html` | 390×844 |
| Política — Meu partido — início (celular) | `telas/escuro/MeuPartido.html` | 390×844 |
| Política — Meu partido — membros (celular) | `telas/escuro/PartidoMembros.html` | 390×844 |
| Política — Outro país (monarquia) (celular) | `telas/escuro/OutroPais.html` | 390×844 |
| Política — Outro partido (celular) | `telas/escuro/OutroPartido.html` | 390×844 |
| Política — Meu país, tesouro (celular) | `telas/escuro/MeuPaisTesouro.html` | 390×844 |
| Política — Meu partido, tesouro (celular) | `telas/escuro/PartidoTesouro.html` | 390×844 |
| Política — Meu partido, prédios (celular) | `telas/escuro/PartidoPredios.html` | 390×844 |
| Política — Meu país (PC) | `telas/escuro/MeuPaisPC.html` | 1440×900 |
| Política — Parlamento (PC) | `telas/escuro/ParlamentoPC.html` | 1440×900 |
| Política — Eleições (PC) | `telas/escuro/EleicoesPC.html` | 1440×900 |
| Política — Diplomacia (PC) | `telas/escuro/DiplomaciaPC.html` | 1440×900 |
| Política — Meu partido — tesouro, prédios e sede (PC) | `telas/escuro/MeuPartidoPC.html` | 1440×900 |
| Política — Outro país (monarquia) (PC) | `telas/escuro/OutroPaisPC.html` | 1440×900 |
| Política — Outro partido (PC) | `telas/escuro/OutroPartidoPC.html` | 1440×900 |
| Imprensa — recentes (celular) | `telas/escuro/ImprensaCel.html` | 390×844 |
| Imprensa — jornais (celular) | `telas/escuro/JornaisCel.html` | 390×844 |
| Imprensa — artigo (celular) | `telas/escuro/ArtigoCel.html` | 390×844 |
| Imprensa — meu jornal (celular) | `telas/escuro/MeuJornalCel.html` | 390×844 |
| Imprensa — escrever artigo (celular) | `telas/escuro/EscreverArtigoCel.html` | 390×844 |
| Imprensa — país com censura (celular) | `telas/escuro/ImprensaCensuraCel.html` | 390×844 |
| Imprensa — artigos de jogadores (celular) | `telas/escuro/ArtigosAvulsosCel.html` | 390×844 |
| Imprensa — recentes (PC) | `telas/escuro/ImprensaPC.html` | 1440×900 |
| Imprensa — artigo com comentários (PC) | `telas/escuro/ArtigoPC.html` | 1440×900 |
| Imprensa — escrever com pré-visualização (PC) | `telas/escuro/EscreverArtigoPC.html` | 1440×900 |
| Imprensa — artigos de jogadores (PC) | `telas/escuro/ArtigosAvulsosPC.html` | 1440×900 |
| Entrar (celular) | `telas/escuro/Login.html` | 390×844 |
| Criar conta (switch ligado) (celular) | `telas/escuro/CriarConta.html` | 390×844 |
| Tutorial 1 · perfil, nome, classe e foto (celular) | `telas/escuro/TutorialPerfil.html` | 390×844 |
| Tutorial 3 · tour pelas abas (celular) | `telas/escuro/TutorialTour.html` | 390×844 |
| Missões no menu lateral (celular) | `telas/escuro/MenuMissoes.html` | 390×844 |
| Mensagens · conversas (celular) | `telas/escuro/MensagensLista.html` | 390×844 |
| Mensagens · conversa aberta (celular) | `telas/escuro/Conversa.html` | 390×844 |
| Fundação de país (celular) | `telas/escuro/FundacaoPais.html` | 390×844 |
| Entrar / criar conta (clique nas abas) (PC) | `telas/escuro/LoginPC.html` | 1440×900 |
| Tutorial 1 · perfil (PC) | `telas/escuro/TutorialPerfilPC.html` | 1440×900 |
| Tutorial 3 · tour (PC) | `telas/escuro/TutorialTourPC.html` | 1440×900 |
| Missões no menu (PC) | `telas/escuro/MissoesPC.html` | 1440×900 |
| Mensagens (PC) | `telas/escuro/MensagensPC.html` | 1440×900 |
| Fundação de país (PC) | `telas/escuro/FundacaoPC.html` | 1440×900 |
| Admin · painel, métricas e mundos (PC) | `telas/escuro/AdminPainel.html` | 1440×900 |
| Admin · jogadores (PC) | `telas/escuro/AdminJogadores.html` | 1440×900 |
| Admin · moderação (PC) | `telas/escuro/AdminModeracao.html` | 1440×900 |
| Admin · aviso para todos e guerra de evento (PC) | `telas/escuro/AdminAvisos.html` | 1440×900 |
| Admin · modo observador (PC) | `telas/escuro/AdminObservador.html` | 1440×900 |
| Estado · carregando (celular) | `telas/escuro/Carregando.html` | 390×844 |
| Estado · vazio com ação (celular) | `telas/escuro/Vazio.html` | 390×844 |
| Notificações (celular) | `telas/escuro/Notificacoes.html` | 390×844 |
| Estado · carregando (PC) | `telas/escuro/CarregandoPC.html` | 1440×900 |
| Estado · vazio com ação (PC) | `telas/escuro/VazioPC.html` | 1440×900 |
| Notificações (PC) | `telas/escuro/NotificacoesPC.html` | 1440×900 |

### Tema claro

| Tela | Arquivo | Tamanho |
| --- | --- | --- |
| Início — celular | `telas/claro/InicioClaro.html` | 390×844 |
| Início — PC 1440 | `telas/claro/InicioPCClaro.html` | 1440×900 |
| Moldura — menu lateral (celular) | `telas/claro/MenuClaro.html` | 390×844 |
| Moldura — busca global (celular) | `telas/claro/BuscaClaro.html` | 390×844 |
| Moldura — painel de chat (celular) | `telas/claro/ChatClaro.html` | 390×844 |
| Moldura — faixas de aviso e Subiu de nível | `telas/claro/AvisosClaro.html` | 390×844 |
| Moldura — busca global aberta (PC) | `telas/claro/BuscaPCClaro.html` | 1440×900 |
| Moldura — faixas de aviso e Subiu de nível (PC) | `telas/claro/AvisosPCClaro.html` | 1440×900 |
| Guerras — lista (celular) | `telas/claro/GuerrasClaro.html` | 390×844 |
| Guerras — sala da guerra (celular) | `telas/claro/GuerraSalaClaro.html` | 390×844 |
| Guerras — Quartel (celular) | `telas/claro/QuartelClaro.html` | 390×844 |
| Guerras — declarar guerra (celular) | `telas/claro/DeclararGuerraClaro.html` | 390×844 |
| Guerras — lista + sala da guerra (PC) | `telas/claro/GuerrasPCClaro.html` | 1440×900 |
| Guerras — sala, aba Dano por hora (celular) | `telas/claro/GuerraSalaGraficoClaro.html` | 390×844 |
| Guerras — sala, aba Chat com denúncia (celular) | `telas/claro/GuerraSalaChatClaro.html` | 390×844 |
| Guerras — Quartel (PC) | `telas/claro/QuartelPCClaro.html` | 1440×900 |
| Guerras — declarar guerra + confirmação (PC) | `telas/claro/DeclararGuerraPCClaro.html` | 1440×900 |
| Mapa — com província selecionada (celular) | `telas/claro/MapaClaro.html` | 390×844 |
| Mapa — painel da província aberto (celular) | `telas/claro/ProvinciaCelClaro.html` | 390×844 |
| Mapa — mapa + painel da província (PC) | `telas/claro/MapaPCClaro.html` | 1440×900 |
| Mapa — modo Lista (celular) | `telas/claro/MapaListaClaro.html` | 390×844 |
| Negócios — fábricas da região (celular) | `telas/claro/NegociosClaro.html` | 390×844 |
| Negócios — minhas fábricas (celular) | `telas/claro/MinhasFabricasCelClaro.html` | 390×844 |
| Negócios — Mercado (celular) | `telas/claro/MercadoCelClaro.html` | 390×844 |
| Negócios — Leilões (celular) | `telas/claro/LeiloesCelClaro.html` | 390×844 |
| Negócios — Histórico econômico (celular) | `telas/claro/HistoricoCelClaro.html` | 390×844 |
| Negócios (PC) | `telas/claro/NegociosPCClaro.html` | 1440×900 |
| Negócios — Histórico econômico (PC) | `telas/claro/HistoricoPCClaro.html` | 1440×900 |
| Negócios — Mercado (PC) | `telas/claro/MercadoPCClaro.html` | 1440×900 |
| Negócios — Leilões (PC) | `telas/claro/LeiloesPCClaro.html` | 1440×900 |
| Perfil — meu perfil (celular) | `telas/claro/PerfilClaro.html` | 390×844 |
| Perfil — outro jogador (celular) | `telas/claro/OutroJogadorCelClaro.html` | 390×844 |
| Perfil — meu perfil (PC) | `telas/claro/PerfilPCClaro.html` | 1440×900 |
| Perfil — outro jogador (PC) | `telas/claro/OutroJogadorPCClaro.html` | 1440×900 |
| Política — Meu país — visão geral (celular) | `telas/claro/MeuPaisClaro.html` | 390×844 |
| Política — Meu país — governo (celular) | `telas/claro/MeuPaisGovernoClaro.html` | 390×844 |
| Política — Parlamento (celular) | `telas/claro/ParlamentoClaro.html` | 390×844 |
| Política — Eleições (celular) | `telas/claro/EleicoesClaro.html` | 390×844 |
| Política — Diplomacia (celular) | `telas/claro/DiplomaciaClaro.html` | 390×844 |
| Política — Partidos — sem partido / fundando (celular) | `telas/claro/SemPartidoClaro.html` | 390×844 |
| Política — Meu partido — início (celular) | `telas/claro/MeuPartidoClaro.html` | 390×844 |
| Política — Meu partido — membros (celular) | `telas/claro/PartidoMembrosClaro.html` | 390×844 |
| Política — Outro país (monarquia) (celular) | `telas/claro/OutroPaisClaro.html` | 390×844 |
| Política — Outro partido (celular) | `telas/claro/OutroPartidoClaro.html` | 390×844 |
| Política — Meu país, tesouro (celular) | `telas/claro/MeuPaisTesouroClaro.html` | 390×844 |
| Política — Meu partido, tesouro (celular) | `telas/claro/PartidoTesouroClaro.html` | 390×844 |
| Política — Meu partido, prédios (celular) | `telas/claro/PartidoPrediosClaro.html` | 390×844 |
| Política — Meu país (PC) | `telas/claro/MeuPaisPCClaro.html` | 1440×900 |
| Política — Parlamento (PC) | `telas/claro/ParlamentoPCClaro.html` | 1440×900 |
| Política — Eleições (PC) | `telas/claro/EleicoesPCClaro.html` | 1440×900 |
| Política — Diplomacia (PC) | `telas/claro/DiplomaciaPCClaro.html` | 1440×900 |
| Política — Meu partido — tesouro, prédios e sede (PC) | `telas/claro/MeuPartidoPCClaro.html` | 1440×900 |
| Política — Outro país (monarquia) (PC) | `telas/claro/OutroPaisPCClaro.html` | 1440×900 |
| Política — Outro partido (PC) | `telas/claro/OutroPartidoPCClaro.html` | 1440×900 |
| Imprensa — recentes (celular) | `telas/claro/ImprensaCelClaro.html` | 390×844 |
| Imprensa — jornais (celular) | `telas/claro/JornaisCelClaro.html` | 390×844 |
| Imprensa — artigo (celular) | `telas/claro/ArtigoCelClaro.html` | 390×844 |
| Imprensa — meu jornal (celular) | `telas/claro/MeuJornalCelClaro.html` | 390×844 |
| Imprensa — escrever artigo (celular) | `telas/claro/EscreverArtigoCelClaro.html` | 390×844 |
| Imprensa — país com censura (celular) | `telas/claro/ImprensaCensuraCelClaro.html` | 390×844 |
| Imprensa — artigos de jogadores (celular) | `telas/claro/ArtigosAvulsosCelClaro.html` | 390×844 |
| Imprensa — recentes (PC) | `telas/claro/ImprensaPCClaro.html` | 1440×900 |
| Imprensa — artigo com comentários (PC) | `telas/claro/ArtigoPCClaro.html` | 1440×900 |
| Imprensa — escrever com pré-visualização (PC) | `telas/claro/EscreverArtigoPCClaro.html` | 1440×900 |
| Imprensa — artigos de jogadores (PC) | `telas/claro/ArtigosAvulsosPCClaro.html` | 1440×900 |
| Entrar (celular) | `telas/claro/LoginClaro.html` | 390×844 |
| Criar conta (switch ligado) (celular) | `telas/claro/CriarContaClaro.html` | 390×844 |
| Tutorial 1 · perfil, nome, classe e foto (celular) | `telas/claro/TutorialPerfilClaro.html` | 390×844 |
| Tutorial 3 · tour pelas abas (celular) | `telas/claro/TutorialTourClaro.html` | 390×844 |
| Missões no menu lateral (celular) | `telas/claro/MenuMissoesClaro.html` | 390×844 |
| Mensagens · conversas (celular) | `telas/claro/MensagensListaClaro.html` | 390×844 |
| Mensagens · conversa aberta (celular) | `telas/claro/ConversaClaro.html` | 390×844 |
| Fundação de país (celular) | `telas/claro/FundacaoPaisClaro.html` | 390×844 |
| Entrar / criar conta (clique nas abas) (PC) | `telas/claro/LoginPCClaro.html` | 1440×900 |
| Tutorial 1 · perfil (PC) | `telas/claro/TutorialPerfilPCClaro.html` | 1440×900 |
| Tutorial 3 · tour (PC) | `telas/claro/TutorialTourPCClaro.html` | 1440×900 |
| Missões no menu (PC) | `telas/claro/MissoesPCClaro.html` | 1440×900 |
| Mensagens (PC) | `telas/claro/MensagensPCClaro.html` | 1440×900 |
| Fundação de país (PC) | `telas/claro/FundacaoPCClaro.html` | 1440×900 |
| Admin · painel, métricas e mundos (PC) | `telas/claro/AdminPainelClaro.html` | 1440×900 |
| Admin · jogadores (PC) | `telas/claro/AdminJogadoresClaro.html` | 1440×900 |
| Admin · moderação (PC) | `telas/claro/AdminModeracaoClaro.html` | 1440×900 |
| Admin · aviso para todos e guerra de evento (PC) | `telas/claro/AdminAvisosClaro.html` | 1440×900 |
| Admin · modo observador (PC) | `telas/claro/AdminObservadorClaro.html` | 1440×900 |
| Estado · carregando (celular) | `telas/claro/CarregandoClaro.html` | 390×844 |
| Estado · vazio com ação (celular) | `telas/claro/VazioClaro.html` | 390×844 |
| Notificações (celular) | `telas/claro/NotificacoesClaro.html` | 390×844 |
| Estado · carregando (PC) | `telas/claro/CarregandoPCClaro.html` | 1440×900 |
| Estado · vazio com ação (PC) | `telas/claro/VazioPCClaro.html` | 1440×900 |
| Notificações (PC) | `telas/claro/NotificacoesPCClaro.html` | 1440×900 |

## Endpoints que o frontend já usa (backend por fazer)

As telas abaixo já estão prontas no `Frontend/` e chamam estas rotas. Enquanto o
backend não tiver a rota, a tela cai num estado seguro (aviso, vazio ou segue sem
salvar), então nada quebra.

### Conta (telas `Login`, `CriarConta`, `LoginPC`) — feito no Backend
| Método e rota | Corpo | Resposta |
|---|---|---|
| `POST /api/v1/auth/login` | `{ email, password }` | `{ token }`; 401 se errado |
| `POST /api/v1/auth/register` | `{ name, email, password }` | `{ token }`; 409 se e-mail ou nome já existe |
| `POST /api/v1/auth/forgot-password` | `{ email }` | 204 (sempre, para não revelar contas) |

O `token` é o mesmo usado hoje: o frontend guarda e valida em `GET /api/v1/players/me`.
Sem conta com mundo ativo, o frontend chama `POST /api/v1/enter` sozinho (não há escolha
de mundo). Não há mais login por token de teste. `POST /api/v1/auth/logout` encerra a sessão.
"Esqueci minha senha" não manda e-mail: o pedido vai para o painel do admin, que gera uma senha provisória.

### Tutorial, passo 1 (`TutorialPerfil`)
| Método e rota | Corpo |
|---|---|
| `POST /api/v1/worlds/{w}/me/name` | `{ commandId, name }` (até 50 caracteres; pode repetir) |
| `POST /api/v1/worlds/{w}/me/photo` | `{ commandId, image }` (data URL JPG/PNG, até 2 MB) |

Depois disso o `PlayerView` (e o perfil público) ganha `photoUrl`; o componente
`Avatar` já aceita `photoUrl` e usa as iniciais enquanto não houver foto.
O tour (passos 2 a 6) é só do frontend; fica marcado em `localStorage`.

### Notificações (`Notificacoes`, `NotificacoesPC`)
| Método e rota | Resposta |
|---|---|
| `GET /api/v1/worlds/{w}/me/notifications` | `{ items: [{ id, kind, title, body, at, read, action?, target? }], unread }` |
| `POST /api/v1/worlds/{w}/me/notifications/read-all` | mesmo formato |
| `POST /api/v1/worlds/{w}/me/notifications/{id}/read` | mesmo formato |

`kind`: `GUERRA`, `MENSAGEM`, `DINHEIRO`, `LEI`, `MISSAO`, `LEILAO`, `IMPRENSA`, `PARTIDO`.
`target.screen`: uma aba (`guerras`, `negocios`, `imprensa`, `perfil`, `inicio`) ou tela
interna (`missoes`, `leiloes`, `mensagens`, `parlamento`, `partido`, `historico`, `mercado`).

### Fundação de país (`FundacaoPais`, `FundacaoPC`)
| Método e rota | Corpo |
|---|---|
| `GET /api/v1/worlds/{w}/foundations/here` | projeto na província do jogador, ou 404 |
| `POST /api/v1/worlds/{w}/foundations` | `{ commandId, countryName }` |
| `POST /api/v1/worlds/{w}/foundations/{id}/join` | `{ commandId }` |
| `POST /api/v1/worlds/{w}/foundations/{id}/donate` | `{ commandId, money }` |
| `POST /api/v1/worlds/{w}/foundations/{id}/invite` | `{ commandId, accountId }` |

Resposta: `{ id, countryName, province, openedBy, endsAt, requirements: [{ label, detail, done }],
founders: [{ accountId, name, level }], slots, minLevel, treasuryMissing, iAmFounder }`.

### Modo observador do admin (`AdminObservador`, só PC)
O painel abre o jogo com o cabeçalho `X-Admin-Token` em todas as leituras
(`GET /api/v1/worlds/{w}/...`). O backend precisa aceitar esse cabeçalho nas rotas de
leitura do jogo e devolver em `GET /api/v1/worlds/{w}/me` um `PlayerView` de observador
(sem cidadania de verdade, sem aparecer em listas). Toda escrita é bloqueada no
próprio frontend.
