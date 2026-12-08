# 06 — Fluxo de telas

Como o jogador navega no Diplomacia e no Warzation de hoje, e o que muda para o Warzation seguir o original. Complementa o Docs/05, que descreve o conteúdo de cada tela.

- **Fontes do Diplomacia:**
  - Observação do jogo em 08/12/2026, numa conta de nível 58, só olhando. O jogo estava em português, no visual "Clássico" (há também o "Novo", não visto), numa janela de 948 px.
  - Wiki oficial, para o primeiro acesso, que não dá para ver numa conta antiga.
- **Prints:** os números entre colchetes, como [001], são os prints em `Docs/prints-diplomacia/` (`NNN-nome.png`). A pasta fica **fora do Git**, porque o repositório é público e os prints mostram outros jogadores e o visual do original. Peça a pasta a quem tem.
- **Regra da Fase A:** copiar mecânica, fluxo e números; nada de nome, texto, arte ou visual do original.
- O que não foi visto está marcado **não visto**.

---

## 1. Diplomacia

### 1.1 Primeiro acesso (pela wiki)

```
Login com Google (Apple no iPhone)
  → idade (só 13+)
  → aceita os Termos de Uso
  → o jogo coloca o jogador numa região (não se escolhe)
  → escolhe a classe (Militar, Burocracia ou Acadêmico)
  → Início
```

- **Conta:** não há cadastro; a conta nasce no primeiro login, com um nome neutro. A primeira troca de nome é grátis.
- **Mundo e região:** há um mundo só. A cidadania é a do país dono da região onde o jogador caiu, ou a da própria região, se ela for independente. Os novos vão para regiões com poucos jogadores.
- **Caminho guiado:** as 6 tarefas iniciais. Não há tutorial separado.
- **Não visto no jogo:** esse fluxo, porque a conta usada é antiga.

### 1.2 Moldura fixa

- **Barra de abas embaixo**, fixa em todas as telas, com 6 abas [001]: **Início · Guerras · Mapa · Negócios · Imprensa · Perfil**.
  - Cada aba tem ícone e rótulo; a ativa fica destacada.
  - A aba de trabalho se chama "Negócios", e o título da tela é "Indústria".
- **Botão flutuante de chat** no canto de baixo, à direita, por cima de tudo, com contador de não lidas [001, 113].
  - Abre a central de chats, com as abas Todos, Salas (por idioma), DMs e Grupos.
- **Barra de cima:** muda em cada tela, não é fixa [001, 011, 072, 080, 094].
  - **Início:** jogadores ativos · nome do jogo · 🔍 busca · ✉ mensagens · ☰ menu (com contador).
  - **Guerras:** título + **DECLARAR GUERRA**.
  - **Negócios:** título + dinheiro e diamantes.
  - **Mapa:** nenhuma barra, só o seletor de modo.
  - **Telas internas:** "‹ VOLTAR" + título.
- **Não há HUD fixo.** Dinheiro e diamantes aparecem no Perfil, em Negócios e no menu lateral. Vida e XP aparecem no cartão do Início e no Perfil.
- **Faixa de guerra automática:** "GUERRA AUTO ATIVA" com o tempo que falta, logo acima das abas, só na tela de Guerras [011].

### 1.3 Menu lateral (☰) [004–010, 117]

É uma gaveta pela direita, por cima da tela, com ✕.

- **Topo:** avatar, nome, nível e classe, país, barra de XP. Abaixo, chips com dinheiro e os 4 recursos [010].
- **Rodapé:** volume da música e **SAIR**.
- **Contador do ☰:** o número de missões do dia ainda não concluídas.

| Seção | Itens (com subtítulo) |
|---|---|
| Missões | Missões "3/5": expande na própria gaveta, com cartões de dificuldade, progresso e prêmio [117] |
| Loja | Loja de diamantes · Acesso premium |
| Explorar | Mapa mundial · Província (a sua) |
| Gestão | Parlamento · Diplomacia |
| Competição | Rankings: mundial, de países, de reputação, da imprensa, de rebeldes · Jogadores inativos · Histórico de punições |
| Jogo | Roda do destino · Quartel · Inventário · Baús · Mercado · Banco · Partidos · Eleições · Passaporte · Impérios caídos |

### 1.4 Início [001–003]

De cima para baixo:
1. **Cartão do jogador:**
   - foto, [SIGLA] nome, chips do país e da região (os dois abrem a página);
   - classe e nível, barra de XP e "N XP para o próximo nível";
   - **IR PARA MINHA OPERAÇÃO**;
   - vida (barra e "0/100") e o tempo até a próxima pílula.
2. **Posição no país:** bandeira e "entre N jogadores do seu país".
3. **Situação mundial:** carrossel de números (guerras, regiões, países, partidos, blocos, jogadores, fábricas, ativos).
4. **Chat do país:**
   - links Regras e Moderadores;
   - mensagens com [SIGLA] nome, tempo e ⚑ denunciar; as suas ficam à direita;
   - campo de texto com foto e enviar.
5. **Últimas notícias mundiais:** selo do tipo (cessar-fogo, rebelião…), tempo e texto, com **MAIS NOTÍCIAS**.

**Não visto:** faixas de voo, de guerra e de tarefa inicial (a conta já fez as tarefas), anúncio do presidente e recompensa diária. No lugar da recompensa diária, o menu tem a **Roda do destino** [129].

### 1.5 Janelas

- **Subiu de nível:** nível antigo → novo, frase de parabéns e CONTINUAR [118].
- **Confirmação de ação:** modo automático ligado [077]; denunciar [020]; pré-visualização no Parlamento [044].
- **Não visto:** janela de tarefa concluída.

### 1.6 Guerras [011–037]

**Lista** [011–016], de cima para baixo:
1. Cartão do **Quartel**.
2. Cartão da **Operação militar** da região, com participantes e selo "ENTROU".
3. **Guerras ativas**, com contador.
4. Cartão da **Declaração de independência** da região, com o índice e um cadeado se estiver bloqueada.
5. Ordenação: novo · tamanho · restante · meu país.
6. Cartões de guerra: tempo, atacante × defensor com dano, tipo e barra de %.
7. **Guerras recentes**, com o resultado, e **TODO O HISTÓRICO** [037].

**DECLARAR GUERRA** abre o Parlamento, na proposta de Autorização de Guerra.

**Guerra aberta** [017–024]:
- tempo restante, lados e placar, barra de %;
- **PARTICIPANTES** e **VER LISTA DE DANOS**: pódio dos 3 primeiros, depois os outros, por jogador ou por partido [021–023];
- **SELECIONAR LADO**: dois cartões. **Não visto:** os botões de golpe, que devem aparecer depois de escolher o lado;
- objetivo de guerra;
- **GRÁFICO DE GUERRA** (dano por hora, em janela) [024];
- **Chat de guerra** (1 mensagem por hora);
- ⋯ denunciar.

**Operação militar** [032–034]:
- nome, região alvo e tempo;
- dano total, participantes, progresso e relógio do golpe automático;
- **SAIR DA OPERAÇÃO**;
- lista de participantes e as regras.

**Quartel** [025–031]:
- poder, unidades e capacidade (fixos no topo);
- links para o inventário militar e o relatório de baixas (48 h);
- composição do exército;
- nível do quartel, com a nota de que ele sobe por Habilidades;
- um cartão por unidade: custo, quantidade, +1/+10, **TREINAR** e **DISPENSAR**;
- **Exército de reserva**: À RESERVA / AO PRINCIPAL.

### 1.7 Mapa, província e país [050–068, 121, 144–145]

**Mapa:** tela cheia.
- **Modos:** países, educação, militar, desenvolvimento, saúde, guerra, bloco, fronteira.
- **Tocar numa região** mostra o dono embaixo, com **IR PARA PROVÍNCIA** e **IR PARA PAÍS** [056].

**Província:**
- **Topo:** brasão, selo capital/"AQUI", país, contadores de jogadores, fábricas e partidos (cada um abre uma lista), governador.
- **Blocos:**
  - infraestrutura (4 índices);
  - carreira acadêmica (CANDIDATAR);
  - receita de impostos;
  - história;
  - tesouro (HISTÓRICO e DOAR);
  - imposto e felicidade;
  - limites e bônus de recursos;
  - construções;
  - valor de recurso;
  - regiões fronteiriças;
  - **VIAJAR PARA ESTA PROVÍNCIA** e **SOLICITAR CIDADANIA**.

**País**, que é o centro do governo:
- **Topo:** bandeira, chips de forma de governo, ideologia e fronteiras; contadores de cidadãos, tesouro, fábricas e partidos; data de fundação; felicidade; faixa "em N guerras".
- **Blocos, na ordem:**
  1. Chefe de Estado.
  2. Jornal oficial.
  3. Bloco geopolítico.
  4. Economia (DOAR, tesouro, impostos).
  5. Custo de fronteira.
  6. Receita de impostos.
  7. História.
  8. **Gabinete**: ministros com salário e titular.
  9. **Grade de atalhos**: Parlamento · Diplomacia · Eleições · Pedido de visto · Cidadania.
  10. Regiões.
  11. Embargos.
  12. Eleições.

### 1.8 Negócios (Indústria) [072–079]

**Tela, de cima para baixo:**
1. Recursos, capacidade e **IR AO MERCADO**.
2. Produção de pílulas e a regeneração de vida da região.
3. **Salão de leilões** (não aberto).
4. **Bancos**.
5. **Fábrica ativa:**
   - resultado do último turno, nome e nível;
   - salário e bônus de nível;
   - vida e pílulas, estado (ex.: "HP insuficiente");
   - recurso da província;
   - **MODO AUTO** (ABRIR/FECHAR), que trabalha sozinho a cada 10 minutos por 24 horas.
6. Abas **Fábricas da região** (salário e vagas) e **Minhas fábricas** (melhorar, salário, orçamento, retirar, **CONSTRUIR NOVA FÁBRICA**).

**Fábrica aberta:**
- tipo e nível; dono, país e região;
- trabalhadores, orçamento, salário e XP;
- ganho esperado;
- **SAIR E ENTRAR AQUI** se você trabalha em outra;
- lista de trabalhadores.

### 1.9 Imprensa [080–093]

- **Abas:** Quente · Em alta · Guias · Jornais.
  - Nas três primeiras: lista numerada com imagem, título, jornal, autor, comentários, idioma e pontos.
  - Em **Jornais**: FUNDE SEU JORNAL, ranking e os mais lidos.
- **Escrever:** botão flutuante (pena). Tela: categoria, idioma, rascunho local, título (80), conteúdo (5.000) com formatação, enquete e mídia, prévia, **PUBLICAR**.
- **Artigo:** jornal, autor, pontos, texto, CURTIR/NÃO CURTIR, anúncio, comentários (traduzir, ⚑); campo de comentário fixo embaixo.
- **Jornal:**
  - número, lema, país, selo de oficial e ASSINAR;
  - contadores;
  - atalhos Arquivo · Estatísticas · Redação · Anúncios · Histórico;
  - manchete, últimas edições, redação com cargos, anúncios e conquistas.

### 1.10 Perfil [094–110]

**Próprio perfil:**
- **Topo:** ID, foto, nome, ranking, chips de país e região; ícones de governo, Telegram, busca de jogadores, notas e ⚙.
- **SALDO** abre o histórico econômico de 48 h, com filtros [099]. **DIAMANTES** tem 🛒.
- Nível e barra de XP; **Histórico de XP** [098].
- **Blocos:**
  - partido;
  - as 4 habilidades, em cartões que expandem com MELHORAR por dinheiro ou diamantes [101];
  - inventário;
  - estilo de nome;
  - passivas [100];
  - academia militar;
  - carreira acadêmica;
  - informações detalhadas;
  - guerra;
  - conquistas.

**Configurações (⚙)** [102–106]:
- **Perfil:** foto, nome, classe, nação, biografia, Telegram.
- **Identidade:** cidadania.
- **Notificações.**
- **Privacidade:** inclui "prefixo do partido".
- **Aparência:** tema, visual, idioma, moeda, fonte e tamanho do texto.
- **Sobre.**
- **Jogadores bloqueados.**
- **Conta:** reportar ao admin, baixar dados, trocar conta, sair, excluir.

**Perfil de outro jogador** [107–110]:
- abre pelo avatar ou pelo nome (endereço `/player/<id>`);
- **MENSAGEM** e **ENVIAR DINHEIRO** no topo, Telegram e bloquear nos ícones;
- **Posição política**: os cargos dele;
- o resto igual ao próprio perfil, sem saldo nem ⚙.

### 1.11 Mensagens e busca [111–116]

- **Mensagens (✉):** lista com a conferência do partido em cima e as conversas embaixo; + NOVA e LIMPAR. Na conversa, as suas mensagens ficam à direita, com TRADUZIR e ⚑.
- **Busca (🔍):** sobreposta à tela, com resultados agrupados por tipo (países, regiões, jogadores, fábricas, partidos).

### 1.12 Itens do menu lateral [038–049, 069–071, 119–143]

- **Parlamento:**
  - cadeiras (semicírculo) e composição;
  - abas Votando / Aprovadas / Rejeitadas / Vetadas.
  - **Proposta:** autor, texto, prazo, atual → proposta, votos, requisito, quem vota, lista de votos e comentários.
  - **PRÉ-VISUALIZAR:** para quem não é deputado; tipo (17) e depois o formulário.
- **Diplomacia:** abas Alianças, Embargos, Mensagens.
- **Mercado:** abas Mercado (filtro por recurso e COMPRAR) · Meus anúncios · Gráfico · Bolsa de diamantes; **+ VENDER**.
- **Partidos:**
  - ranking com busca;
  - página do partido: líder, histórico, atividade, edifícios, direção, salários, manifesto e membros.
- **Eleições:** abas Presidencial / Parlamento, contagem até a próxima e resultado.
- **Passaporte:** cartão do passaporte, vistos e + NOVA SOLICITAÇÃO; aba Cidadania.
- **Impérios caídos:** países extintos, quanto duraram e quem conquistou.
- **Rankings, Roda do destino, Baús, Bancos, Loja, Premium:** um print cada.

---

## 2. Warzation hoje

```
Token do jogador de teste
  → Lobby: lista de mundos, CRIAR MUNDO, escolher mundo e país
  → Tela do mundo, com 11 abas no topo
```

- **Já iguais ao original:** exército de reserva no Quartel, página do país (dentro de Política), perfil de outro jogador com mensagem, dinheiro, Telegram e bloquear.
- **Abas:** Início, Trabalho, Fábricas, Habilidades, Mercado, Imprensa, Guerra, Mapa, Política (país, parlamento, partido, eleições), Mensagens, Perfil.
- **Sem menu lateral, sem botão de chat flutuante, sem busca global.**
- **No teste local de 08/12/2026,** cada jogador criou um mundo e eles não conseguiram jogar juntos.

---

## 3. Diferenças e propostas

### 3.1 Entrada
| # | Diplomacia | Warzation hoje | Proposta |
|---|---|---|---|
| E1 | Um mundo; ninguém cria mundo | Qualquer conta cria mundo | Só o admin cria; o jogador entra direto no mundo aberto, sem lobby |
| E2 | O jogo escolhe a região | O jogador escolhe o país | Colocação automática na região com menos jogadores |
| E3 | Classe no primeiro acesso | Classe depois, no Perfil | Passo de classe logo ao entrar |

### 3.2 Moldura
| # | Diplomacia | Warzation hoje | Proposta |
|---|---|---|---|
| M1 | 6 abas embaixo | 11 abas no topo | As mesmas 6 abas, embaixo |
| M2 | Menu lateral com 6 seções | Não existe | Menu lateral; o que sai das abas vai para ele |
| M3 | Barra de cima por tela; 🔍 ✉ ☰ no Início | Cabeçalho fixo do jogador | Barra por tela, como no original |
| M4 | Chat flutuante (salas e DMs) | Chat do país dentro de Política; Mensagens numa aba | Botão flutuante com chat do país e mensagens |
| M5 | Busca global de jogador, país, região, fábrica e partido | Busca de jogador no Perfil | Busca global no Início |

### 3.3 Onde cada coisa fica
| # | Diplomacia | Warzation hoje | Proposta |
|---|---|---|---|
| L1 | Fábricas dentro de Negócios | Abas Trabalho e Fábricas | Juntar em Negócios |
| L2 | Habilidades dentro do Perfil | Aba Habilidades | Mover para o Perfil |
| L3 | Mercado no menu e em Negócios › IR AO MERCADO | Aba Mercado | Menu + atalho em Negócios |
| L4 | País como centro: chefe de Estado, gabinete, atalhos para Parlamento, Diplomacia e Eleições | Aba Política | Página do país aberta pelo chip do país; Parlamento, Diplomacia, Partidos e Eleições também no menu |
| L5 | DECLARAR GUERRA abre o Parlamento | Proposta só pelo Parlamento | Botão em Guerras que abre a proposta de guerra |
| L6 | Quartel e Operação como cartões em Guerras | Quartel dentro de Guerra | Igual ao original |
| L7 | Leilões e bancos em Negócios | Leilões em Mercado | Atalho de leilões em Negócios |
| L8 | Missões no menu, com contador no ☰ | Missões no Início | Missões no menu, com contador |

### 3.4 Telas que faltam ou mudam
| # | No Diplomacia | Proposta |
|---|---|---|
| T1 | Início com posição no país, situação mundial, chat do país e notícias mundiais | Refazer o Início nessa ordem |
| T2 | Guerra aberta com lista de danos (pódio, por partido), gráfico por hora e chat de guerra | Pódio e por partido; gráfico e chat de guerra **a decidir** |
| T3 | Modo auto de fábrica (24 h, a cada 10 min) | **A decidir:** entra no servidor de teste? |
| T4 | Histórico econômico de 48 h (toque no saldo) | Fazer (só existe o histórico de XP) |
| T5 | Página de província com contadores que abrem listas | Conferir com a tela atual |
| T6 | Janela "Subiu de nível" | Fazer |
| T7 | Roda do destino, bancos, bolsa de diamantes, baús, loja, premium, estilo de nome, rankings, impérios caídos, histórico de punições | **Fora do servidor de teste**, ou Fase B (rankings) |

---

## 4. Decisões do dono do projeto (08/12/2026)

- **T3, modo automático da fábrica:** entra, livre para todos os jogadores (no original é do jogo, sem premium).
- **T2, gráfico de dano por hora e chat de guerra:** entram agora.
- **Roda do destino:** fica fora do servidor de teste.

## 5. Feito

- **E1 a E3 (entrada):**
  - Só o admin abre mundo, em `POST /api/v1/admin/worlds` (cabeçalho `X-Admin-Token`).
  - O jogador clica em **Entrar no jogo** (`POST /api/v1/enter`). O servidor usa o mundo aberto em que ele já tem personagem; se não tem, o mundo aberto mais antigo com vaga.
  - Sem país escolhido, o jogador começa na província de menos jogadores ativos, entre as de países que existem e já foram fundados; no empate, a primeira na ordem do cenário. A cidadania é a do dono da província.
  - Na primeira entrada, a tela **Bem-vindo** pede a classe antes do resto do jogo.
  - **Provisório:** a rota `POST /worlds/{id}/join` ainda aceita `countryId`, para os testes automatizados; a tela não oferece mais escolha de país.
  - **Diferença que fica:** a wiki diz que comunidades de idioma começam nas próprias regiões. O Warzation tem um idioma só, então a regra não se aplica.

- **Painel do admin, parte 1:** rota `/admin` do site, com o token digitado na tela e guardado só na aba (sessionStorage). Abre mundo, abre guerra de evento, lista os mundos (inclusive encerrados) e os jogadores de cada um, e encerra mundo. Encerrar para a virada do dia, tira os jogadores ativos (o personagem fica guardado) e grava `WORLD_FINISHED`. Rotas novas: `GET /api/v1/admin/worlds`, `GET /api/v1/admin/worlds/{id}/players` e `POST /api/v1/admin/worlds/{id}/finish`.

- **M1 a M3 (moldura, parte 1):**
  - **6 abas fixas embaixo:** Início · Guerras · Mapa · Negócios · Imprensa · Perfil, com ícone e rótulo; a ativa fica destacada. Ícones de traço desenhados para o Warzation.
  - **Negócios** junta Trabalho e Minhas fábricas em abas internas (adianta parte do L1).
  - **Barra de cima por tela:** Início (nome do mundo, dia e jogadores, 🔍 busca de jogador, ✉ mensagens com não lidas, ☰ menu com o número de missões do dia não resgatadas); Guerras (**Declarar guerra**, que por enquanto abre o Parlamento; a proposta direta é o L5); Negócios (dinheiro e diamantes); Imprensa e Perfil (só o título); Mapa sem barra; telas internas com **‹ Voltar** e o título.
  - **Menu lateral (☰):** gaveta pela direita com nome, nível, país, XP, dinheiro, diamantes e os 4 recursos; seções Missões, Explorar (mapa, meu país), Gestão (Parlamento, Eleições, Partido), Jogo (Quartel, Mercado, Habilidades, Mensagens); **Sair do mundo** no rodapé. Fecha com ✕, Esc ou tocando fora.
  - **Saíram das abas:** Habilidades, Mercado, Política (agora País, Parlamento, Eleições e Partido pelo menu) e Mensagens (pelo ✉). As missões foram do Início para o menu (L8). O cartão do jogador ficou no Início, porque o original não tem HUD fixo.
  - **Ficam fora do menu:** Loja, Premium, Rankings, Roda do destino, Inventário, Baús, Banco e Impérios caídos (fora do servidor de teste ou Fase B). Diplomacia e Passaporte ficam para o L4, quando a página do país ganhar os atalhos.

- **M4 (chat flutuante):** botão redondo no canto de baixo, à direita, acima das abas, em todas as telas, com o total de não lidas (mensagens privadas não lidas + mensagens novas no chat do país desde a última vez que a sala foi aberta). Abre um painel por cima da tela com as salas **País** e **Mensagens**; fecha com ✕, Esc ou o próprio botão. O chat do país continua também no Início, como no original. Salas por idioma e grupos não existem no Warzation.

- **M5 (busca global):** o 🔍 do Início abre a busca por cima da tela, com resultados agrupados em Países, Províncias, Jogadores e Partidos; a busca ignora acento e maiúscula. País e província abrem o mapa com a província selecionada (o país abre na capital); jogador abre o perfil; partido mostra líder e membros, e o seu abre a tela do partido (página de outros partidos fica para o L4). **Fábricas ficam fora:** no Warzation fábrica não tem nome. Países, províncias e partidos são filtrados na tela; jogadores usam a busca por nome do servidor.

- **L1 a L8 (lugares):**
  - **L1, L3 e L7 (Negócios):** em cima, o armazém (uso, capacidade e os 4 recursos) com **Ir ao mercado** e **Leilões**; embaixo, as abas **Fábricas da região** e **Minhas fábricas**. Os leilões saíram do Mercado e viraram tela própria, aberta por Negócios e pelo menu. O Mercado continua no menu.
  - **L2:** Habilidades foram para o Perfil, logo abaixo do resumo do jogador, e saíram do menu.
  - **L4 (país como centro):** o nome do país no cartão do Início abre a página do país. A página ganhou a grade de atalhos **Parlamento · Diplomacia · Eleições · Partidos**. **Diplomacia** é uma seção nova da política, com os embargos (saíram da página do país); alianças e blocos não existem no Warzation. No menu, Gestão tem Parlamento, Diplomacia, Eleições e Partidos. O pedido de visto continua na página do país; a página de outros países fica para o T5.
  - **L5:** **Declarar guerra** (barra de cima de Guerras) abre o parlamento já em **Propor**, com **Autorização de guerra** escolhida.
  - **L6:** a tela Guerras mostra o cartão do **Quartel** em cima (poder, capacidade e **Abrir o quartel**) e as guerras embaixo, com a operação militar dentro delas; o Quartel virou tela própria (treinar, mover e dispensar), aberta pelo cartão e pelo menu.
  - **L8:** missões no menu com contador (feito na moldura).

- **T1 (Início):** de cima para baixo: cartão do jogador, emprego, fundação (quando houver), **posição no país** ("Nº N entre M jogadores de <país>", pelo XP total; o país abre a página do país), **situação mundial** (faixa que rola para o lado: guerras abertas, províncias, países com território, partidos, jogadores, fábricas e ativos hoje), chat do país e **últimas notícias mundiais** (10, com selo do tipo, tempo e texto; **Mais notícias** traz até 50). A lista de países com jogadores saiu do Início. As notícias são montadas no servidor (`GET /worlds/{id}/home` e `/news`) a partir do registro de eventos: guerra declarada e encerrada, guerra de evento, independência, país fundado, província entregue, eleição, forma de governo, coroação e partido fundado. Operação militar não vira notícia. **Não feito:** "IR PARA MINHA OPERAÇÃO", vida e pílula no cartão; regras e moderadores no chat.

- **T2 (sala da guerra):** cada guerra, aberta ou recente, tem **Abrir a guerra**. A sala mostra: placar com barra de % (laranja ataque, azul defesa), **pódio** dos 3 maiores danos, danos **por jogador** (com a sigla do partido) e **por partido** (cada lado; quem não tem partido entra em "Sem partido"; conta o partido atual do lutador), **gráfico de dano por hora** (últimas 24 horas, com dica ao passar o mouse e "Ver em tabela") e o **chat da guerra** (qualquer jogador do mundo escreve, com o mesmo intervalo e tamanho do chat do país; fecha quando a guerra acaba). O dano por hora começa a ser guardado agora (`war_damage_hours`, V53); guerras antigas não têm gráfico. A sala se atualiza a cada 15 s enquanto está aberta. Cada mensagem de outro jogador tem **⚑** (pede confirmação; cada jogador denuncia uma vez; a própria mensagem não tem). As denunciadas vão para a moderação do painel do admin, junto com o chat dos países, marcadas "chat da guerra"; apagar some da sala para todos (V55).

- **T3 (modo automático de fábrica):** entra no servidor de teste. No cartão do emprego (Negócios › Fábricas da região), **Ligar o automático**: por 24 horas do jogo, um turno a cada 10 minutos do jogo, rodado pelo tique do relógio do servidor (a cada minuto). Precisa de emprego e estar na província da fábrica para ligar; falta de HP não impede. Sem HP o turno é pulado e tenta no próximo. O automático para sozinho, e mostra o motivo, se o jogador fica sem emprego, sai da província, viaja, sai do mundo ou se o caixa não cobre o salário fixo. Turnos perdidos com o servidor parado não são repostos. Rotas: `GET/POST /me/work/auto` e `POST /me/work/auto/stop` (V54).

- **T6 (Subiu de nível):** quando o nível do jogador sobe (trabalho, guerra, missão, qualquer XP), abre por cima a janela **Subiu de nível!** com nível antigo → novo, uma frase de parabéns e **Continuar** (Esc ou tocar fora também fecham). Se subir dois níveis antes de fechar, mostra do primeiro ao último. A primeira carga da tela não abre a janela. Só frontend: compara o nível de cada atualização do jogador.

- **T4 (histórico econômico):** tocar no saldo (cartão do jogador no Início ou barra de cima de Negócios) abre **Histórico econômico**: saldo, quanto entrou e saiu nas últimas 48 horas e a lista de movimentos (motivo, hora, valor e saldo depois), com filtro **Todos · Entradas · Saídas** e por motivo. Motivos: trabalho, fábrica (construção, caixa e a parte do dono), mercado, leilão, exército, guerra (prêmio de evento), viagem, missão, transferência, partido, jornal, província (doação), habilidade e ajuste do admin. Todo `earn`/`pay` do jogador agora pede o motivo; um listener do JPA grava os movimentos na mesma transação (`money_moves`, V56). O tique do relógio apaga os de mais de 3 dias. Só conta dali em diante: o que aconteceu antes deste PR não aparece.

- **T5 (páginas de província, país e partido):**
  - **Província** (painel do mapa): **Ir para o país**, governador e os contadores **jogadores** (quem está nela, com sigla do partido e nível) e **partidos** (com sede nela), que abrem as listas. As fábricas já vinham logo abaixo, com a contagem. Rota nova: `GET /provinces/{id}/people`.
  - **País de outro jogador:** página só de leitura com forma de governo, felicidade, chefe de Estado, primeiro-ministro, gabinete, parlamento, partidos e governadores. O próprio país continua abrindo a página com as ações.
  - **Partido de outro jogador:** página só de leitura com sigla, ideologia, sede, fundação, tipo de entrada, manifesto e membros com cargo. O próprio partido continua abrindo a tela do partido.
  - A busca global agora abre a página do país (antes ia ao mapa) e a de qualquer partido.
  - **Não feito:** os outros blocos da província do original (história, receita de impostos, valor de recurso), que o Warzation não tem.

## 6. Ordem sugerida

1. ~~**Entrada** (E1–E3)~~: feita (seção 5).
2. ~~**Moldura** (M1–M5)~~: feita (seção 5).
3. ~~**Lugares** (L1–L8)~~: feitos (seção 5).
4. ~~**Telas** (T1–T6)~~: feitas (seção 5). T7 fica fora do servidor de teste.

---

## 7. Ainda não visto

- Versão de celular estreita e o visual "Novo".
- Primeiro acesso, faixas do Início (voo, guerra, tarefa), anúncio do presidente, janela de tarefa concluída.
- Botões de golpe depois de escolher o lado.
- Salão de leilões por dentro.
- Diplomacia do próprio país.
- Modos de mapa militar, desenvolvimento e saúde.

---

## 8. Painel do admin

Pedido do dono do projeto em 08/12/2026, para rodar o teste de 2 semanas sem chamar rotas à mão. Fica na rota `/admin` do próprio site; o token é o `ADMIN_TOKEN` do servidor, digitado na tela e guardado só na aba. Em partes:

1. ~~**Mundos e eventos:** abrir mundo, guerra de evento, listar mundos e jogadores, encerrar mundo.~~ Feita (seção 5).
2. ~~**Métricas do portão:** os números da linha de base da Etapa A5 (Docs/02).~~ Feita (seção 8.1).
3. ~~**Moderação:** expulsar ou banir jogador, apagar artigo e mensagem.~~ Feita (seção 8.2).
4. ~~**Ajustes e avisos:** dar ou tirar dinheiro, aviso para todos.~~ Feita (seção 8.3). Com ela, o painel fica completo.

O site ainda não tem hospedagem configurada. Quando tiver, a hospedagem precisa devolver o `index.html` em `/admin` (o Vite em modo dev já faz isso).

### 8.1 Métricas do portão (parte 2)

Aba **Métricas** do painel. São os números da tabela "Pontos fracos e melhorias" da análise que o clone já consegue medir, calculados na hora para um mundo. Dias são datas UTC do relógio real, não dias do mundo.

| Métrica | Como é calculada | Ponto fraco da análise |
| --- | --- | --- |
| Ativos no dia e nos últimos 7 dias | Jogadores que abriram o jogo (tabela `player_active_days`, marcada ao entrar no mundo e ao abrir o jogo) | Base para todas |
| Retenção dia 1, 7 e 30 | Entre quem entrou há pelo menos N dias, quantos abriram o jogo exatamente no dia N | Mundo único e permanente |
| Novatos com cargo | Entre quem está no mundo e entrou há até 30 dias, quantos são chefe de Estado, primeiro-ministro, ministro, governador ou deputado | Mundo único e permanente |
| Top 10% ÷ mediana do dano | Dano somado por jogador em todas as guerras; média do top 10% dividida pela mediana | Habilidades sem teto prático |
| XP de guerra por jogador e conquistas sem dano de ataque | XP com fonte `GUERRA` ÷ jogadores no mundo; conquistas fechadas com dano de ataque zero | Guerras combinadas entre aliados |
| Felicidade dos países em guerra | Média da felicidade dos países com guerra aberta (sem as de evento), ao lado da média de todos | O povo paga pela guerra de fachada |
| Partidos diferentes no poder | Partidos distintos dos chefes de Estado dos países vivos | Um partido governa vários países |
| Revoltas vencidas | Revoltas com vitória do ataque | Revoltas encenadas |

- **Fotos diárias** (tabela `metric_snapshots`, migration `V50`): o tique do relógio guarda a primeira foto de cada mundo aberto em cada dia UTC; o botão **Guardar foto agora** substitui a de hoje. A aba lista as fotos e baixa um CSV com uma linha por dia.
- **Ainda não medido:** "revoltas por quem não era do governo" conta só as revoltas vencidas, sem olhar o cargo do rebelde nos 7 dias antes; diamantes gastos e satisfação com compras ficam fora (premium e baús fora do servidor de teste); contas sinalizadas dependem de um sistema de multiconta que não existe; o tempo entre evento e reação é métrica das notificações (Fase B).
- Rotas: `GET /api/v1/admin/worlds/{id}/metrics`, `GET .../metrics/history` e `POST .../metrics/snapshot`.

### 8.2 Moderação (parte 3)

- **Expulsar** (lista de jogadores, aba Mundos e jogadores): tira o jogador do mundo, com o personagem guardado; ele pode voltar pelo **Entrar no jogo**. Grava `PLAYER_KICKED`.
- **Banir** (mesma lista, com motivo opcional de até 200 caracteres): a conta sai do mundo em que está e não entra em mundo nenhum até ser liberada; ao tentar entrar, recebe `403 BANNED` com o motivo. Grava `PLAYER_BANNED`. Fica na conta (`accounts.banned_at` e `ban_reason`, migration `V51`), não no mundo.
- **Aba Moderação:**
  - **Chat dos países:** as últimas 100 mensagens de todos os países do mundo, as denunciadas primeiro com o número de denúncias (as denúncias já existiam no chat, parte 7a da A2). Apagar marca a mensagem como removida por `admin` e atualiza o chat de quem está nele. Desde o T2, a lista também traz as últimas 100 mensagens dos chats de guerra, marcadas "chat da guerra", com as denúncias do ⚑ da sala da guerra; a mesma rota de apagar serve para as duas.
  - **Artigos:** os últimos 100, em todos os idiomas. Apagar leva junto votos e comentários e tira a manchete do jornal, como a retirada de texto do jornal. Grava `ARTICLE_REMOVED` sem o título.
  - **Contas banidas:** lista com motivo e **Liberar**.
- **Fora:** mensagens privadas não aparecem no painel, porque não há denúncia de mensagem privada e o admin não deve ler conversa privada sem ela. Fica anotado para quando existir "reportar ao admin" (Docs/06, seção 2, Conta).
- Rotas: `POST /api/v1/admin/worlds/{id}/players/{conta}/kick`, `POST /api/v1/admin/accounts/{conta}/ban` e `/unban`, `GET /api/v1/admin/bans`, `GET /api/v1/admin/worlds/{id}/chat` e `POST .../chat/{mensagem}/remove`, `GET /api/v1/admin/worlds/{id}/articles` e `POST .../articles/{artigo}/delete`.

### 8.3 Ajustes e avisos (parte 4)

- **Dinheiro** (lista de jogadores): dá (valor positivo) ou tira (negativo) dinheiro do jogador, com motivo obrigatório de até 200 caracteres. Não deixa o saldo negativo (`409 NOT_ENOUGH_MONEY`). Grava `ADMIN_MONEY` com valor e motivo no histórico público do mundo, para ficar transparente.
- **Aba Aviso:** um texto de até 500 caracteres numa faixa no topo da tela do mundo, para todos os jogadores, até o admin tirar. Chega na hora pelo canal em tempo real (vai no `WorldView`, campo `notice`). Publicar de novo troca o aviso. Grava `ADMIN_NOTICE`. Fica no mundo (`worlds.admin_notice`, migration `V52`).
- Rotas: `POST /api/v1/admin/worlds/{id}/players/{conta}/money` (`amount`, `reason`) e `POST /api/v1/admin/worlds/{id}/notice` (`text`; vazio tira).
