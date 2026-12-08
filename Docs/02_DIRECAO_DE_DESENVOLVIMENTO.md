# WARZATION — DIREÇÃO DE DESENVOLVIMENTO

**Versão:** 4.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Plano em três fases: A (clone fiel do Diplomacia), B (melhorias medidas) e C (apresentação à Targan Labs).  
**Documentos de referência:** `Warzation — Análise do Diplomacia e plano de implementação.md` (plano e análise), `01_CONTEXTO_DO_PROJETO.md` (regras), `03_ARQUITETURA_E_STACK.md` (arquitetura) e `05_INTERFACE_E_TELAS.md` (telas).

Este documento transforma o plano em etapas de entrega, com critérios de aceitação, testes e riscos.

---

## 1. Objetivo

1. **Fase A:** um clone que se comporte igual ao Diplomacia, com os mesmos sistemas, regras e números.
2. **Fase B:** testar uma melhoria de cada vez contra esse clone, com métricas.
3. **Fase C:** levar à Targan Labs um documento em inglês com problemas, mudanças e resultados medidos, junto com o protótipo.

Como a Fase A é igual ao original, qualquer diferença medida na Fase B vem da melhoria.

### 1.1 Princípios

- **Servidor autoritativo:** o cliente envia comandos; o servidor valida e decide.
- **Tempo persistente:** prazos avançam sem jogadores conectados.
- **Dados configuráveis:** custos, tempos e limiares ficam em `game-rules.json`.
- **Sem número inventado na Fase A:** o que não foi levantado fica marcado em `01` e é medido no jogo antes de implementar. Valor provisório só quando o sistema precisa de um número para funcionar, sempre marcado.
- **Melhoria por configuração:** cada melhoria da Fase B liga e desliga sem mudar código, para comparar com e sem.
- **Painéis antes de gráficos:** toda funcionalidade nasce como painel; o mapa SVG é a única tela gráfica.
- **Rastreabilidade:** todo evento importante entra no log do mundo.

---

## 2. Etapas da Fase A

Cada etapa termina num **portão**: um teste que prova que ela funciona. Não se começa a próxima com o portão aberto.

### Etapa A0 — Limpeza e fundação (concluída)

- Remover os sistemas antigos (sala, partidas, eras, comida, unidades no mapa).
- `World`, `Player`, `Country` e `Province` com `world_id`.
- Mapa clicável do Nordeste com país dono e painel da província.
- **Portão:** duas contas entram no mundo, veem o mapa e o estado sobrevive a reinício.
- **Entregue:** PRs #43, #44 e #45. Além do previsto, a virada do dia de cada mundo (`DayClock`). Depois do novo plano, a temporada ficou desligada por configuração (`world.seasonEnabled: false`, migration `V13`): o mundo não acaba e o cadastro fica sempre aberto.

### Etapa A1 — Economia

- HP calculado na leitura, pílulas, diamante → pílulas (**parte 1 entregue no #46**: HP, pílulas, nível e viagem).
- Fábricas de diamante, couro, TRM, petróleo e ouro: abrir, nível pago em diamantes, vagas de trabalhador (**parte 2, #48**).
- Trabalho com salário fixo ou porcentagem da produção; cota diária por província; armazém (**parte 2, #48**).
- Quatro habilidades com timer e as passivas (**parte 3, #49**); carreira acadêmica (**parte 4**).
- Prédios, tesouro da província e índices (**parte 4**); viagem (**parte 1**).
- Virada do dia: zera cotas, recalcula índices.
- Telas: Início, Trabalho, Habilidades, Província, Fábrica, Perfil (**parte 5**).
- **Portão:** os ganhos de um turno batem com os do Diplomacia para o mesmo nível, fábrica e habilidades. **Fechado:** `ProductionTests` reproduz no real um turno de R$ 21.602 (jogador nível 50, fábrica 141, Cientista 100) e a base de outras fábricas de Buenos Aires. Ficam a levantar: bônus da região no mapa próprio, produção das fábricas de recurso, classes e éditos.

### Etapa A2 — Política

- Partidos, eleições (Hamilton), parlamento com os tipos de lei, gabinete, formas de governo, fronteiras, transferência de província.
- Chat do país, anúncio do chefe de Estado, mensagens.
- Partes:
  1. Partidos: fundar, entrar e pedidos, cargos, caixa com livro-caixa e dissolução (**parte 1**, migration `V18`).
  2. Eleições e parlamento (Hamilton) (**parte 2**, migration `V19`).
  3. Leis, com a de imposto (**parte 3**, migration `V20`).
  4. Gabinete e governador (**parte 4a**, migration `V21`): ministros, governadores, quem constrói e carreira acadêmica com aprovação. Na **parte 4b** (migration `V22`): a virada do dia da política, com salário do Estado em diamantes, salários e diamantes do partido para os membros de elite e inatividade de 14 dias. Na **parte 4c** (migration `V23`): prédios de partido (com a manutenção antes dos salários) e mudança de sede.
  5. Telas (**parte 5**): aba Política com País (governo, gabinete, governadores, impostos), Parlamento (hemiciclo, leis em votação com voto e veto, propor lei, histórico), Eleição (cédulas, parcial e resultado pelo Hamilton, lista pública de votos) e Partido (sem partido: entrar ou fundar; com partido: membros, caixa e salários, prédios, sede), no celular e no desktop, na direção visual dos mockups v2. O `/me` passa a dizer o partido do jogador, `/rules` expõe a seção `politics`, as views de política trazem o nome das províncias, e o novo chefe de Estado na república deixa os ministérios vagos (Docs/01, seção 8.4). Na **parte 5b** (migration `V24`): nomear ministros e governadores e responder a carreira acadêmica pela tela País (rota de cidadãos do país), barra de progresso da obra do partido, hora de cada voto na lista pública e o custo da mudança de sede calculado pelo servidor para a província onde o líder está.
  6. Parlamentarismo, monarquia, ditadura, fronteiras e transferência, em blocos (regras em Docs/01, seção 8.1):
     - **6a** (migration `V25`): lei Forma de governo entre república e parlamentarismo (maioria absoluta, sem veto, fora da votação da eleição, trava de 7 dias), primeiro-ministro pelo último parlamento e depois de cada eleição, presidente simbólico (candidato é o vice, não é deputado nem vota, nomeia o Ministro do Interior), devolução de lei no lugar do veto (60% de sim), moção de censura e o salário do Estado no parlamentarismo (25% e 10%). As maiorias + 70% e + 80% já existiam e entram em uso na 6b e na 6c.
     - **6b** (migration `V26`): monarquia pela lei Forma de governo (absoluta + 70%, com o candidato a monarca), primeiro-ministro, só eleição parlamentar, o monarca vota, prestígio dinástico na virada do dia (+2 com voto, −3 sem), lei Aprovação de herdeiro (dois postos), regente depois de 48 h sem voto do monarca, sucessão (7 dias fora do jogo, saída ou troca de cidadania) e fim da monarquia sem herdeiro, títulos (3 duques, 5 condes, 10 barões), primeiro-ministro interino e o salário do monarca pelo prestígio. Os termos de felicidade, guerra perdida e revolta entram com esses sistemas.
     - **6c** (migration `V27`): lei Declaração de ditadura (chefe de Estado da república, Estado com 14 dias, absoluta + 80%), parlamento dissolvido, outras leis rejeitadas e eleição cancelada; só o ditador propõe e vota e as leis dele passam na hora (o Ministro da Economia segue com o imposto); Declaração de república, que passa na hora e abre a eleição; salários do Estado pela metade durante a ditadura e por 7 dias depois. Autorização de guerra pelos ministros de Defesa e Relações Exteriores, revolta e guerra de independência entram com esses sistemas.
     - **6d** (sem migration): lei Transferência de província (maioria absoluta no país que entrega; não a capital, não a última, uma por província, 72 h depois de trocar de forma) e a Aprovação de transferência que abre sozinha no país que recebe (maioria simples em 1 h, com o voto do chefe do governo). A província passa com prédios, tesouro e fábricas; o governador sai; os partidos com sede ali vão junto.
     - **6d2** (migration `V30`): lei Independência de província (absoluta + 70%, sem veto nem devolução; não a capital nem a última). A província vira na hora um país sem governo, e a eleição de fundação abre 72 h depois (24 h): votam os jogadores na província, concorrem os líderes dos partidos com sede ali, e o vencedor funda "<Província> (Provisório)", república de 20 cadeiras, com os eleitores de cidadãos; sem votos, adia 3 dias. Os 5 dias de paz entram com a guerra.
     - **6e** (migration `V31`): lei Política de fronteiras (maioria simples), visto pedido pelo estrangeiro e decidido pelo chefe de Estado ou pelo Ministro das Relações Exteriores (aprovar, recusar, revogar; até 3 aprovados, o 4º derruba o mais antigo; sem prazo), viagem bloqueada ao entrar em país fechado sem visto e taxa noturna das fronteiras fechadas, tirada do tesouro das províncias (valor provisório).
  7. Comunicação (Docs/01, seção 12):
     - **7a** (migration `V28`): chat do país no painel Início (só cidadãos ativos, espera entre mensagens, denúncia por mensagem), moderação e anúncio fixo pelo governo (chefe de Estado, primeiro-ministro e Ministro do Interior) e o aviso `COUNTRY_CHAT` no WebSocket só para os cidadãos.
     - **7b** (migration `V29`): mensagens privadas com qualquer jogador ativo do mundo (aba Mensagens, com o número de não lidas) e a mensagem de Estado do Ministro do Interior a todos os cidadãos (200 caracteres, 1 a cada 24 h), com o aviso `INBOX` no WebSocket só para quem recebe. O chat de guerra entra com a guerra (A3).
- **Portão:** uma eleição completa forma governo e aprova uma lei de imposto. **Fechado:** `LawTests` elege chefe de Estado e parlamento, aprova o imposto de 10% sobre diamante no fim das 24 horas, e o turno seguinte paga R$ 157 ao tesouro do país. As partes 4 a 6 completam a política (gabinete, telas e as outras formas de governo).

### Etapa A3 — Guerra

- Quartel e unidades; conquista com 24 horas de dano; zona de guerra; guerra automática; operações militares; rebelião; independência; paz e cessar-fogo.
- Partes (regras das páginas Birimler & Silahlar, Kışla e Savaş Mekaniği da wiki):
  1. **3a** (migration `V32`): exército do jogador, principal e reserva; treino na hora com dinheiro e recursos do armazém, liberação pelo Quartel, capacidade 400 + Quartel (reserva com metade), dispensa e movimento; 200 infantarias e 100 caças de início; desconto do Suprimento.
  2. **3b** (migration `V33`): guerra de conquista: lei Autorização de guerra, 30 min de preparação e 24 h de luta, zona de guerra, ataque grátis por hora ou por 100 HP, fórmula de dano, XP de guerra, baixas e reposição pela reserva, conquista (prédios, saque, capital, extinção do país).
  3. **3c** (migration `V34`): guerra automática e operação militar.
  4. **3d1** (migration `V35`): felicidade do povo e revolta.
  5. **3d2** (migration `V36`): guerra de independência com assinaturas.
  6. **3e** (migration `V37`): cessar-fogo nas guerras de conquista. Aliança, mensagem diplomática e chat da guerra ficam a levantar (a wiki não tem as páginas).
- **Portão:** uma província troca de dono por guerra e outra por lei, sem erro de tesouro ou de prédios. Atendido: `ConquestTests` (guerra) e `ProvinceTransferTests` (lei).

### Etapa A4 — Imprensa e mercado

- Artigos com voto ponderado, prêmio diário, jornais; livro de ofertas, embargo; leilões, bancos e bolsa de diamantes.
- Partes (regras das páginas Pazar, Basın ve Gazeteler e Bağış & Para Transferi da wiki):
  1. **4a** (migration `V38`): mercado de recursos com compra parcial, cancelamento e histórico a cada 2 horas.
  2. **4b** (migration `V39`): embargo na aba de diplomacia do país e transferência de dinheiro entre jogadores.
  3. **4c** (migration `V40`): artigos pessoais com voto ponderado, reputação, comentários, enquete e prêmio diário.
  4. **4d:** jornais, em duas partes:
     - **4d1** (migration `V41`): criar, equipe por convite, um texto por membro a cada dia, manchete, assinantes, retirar texto e fechar.
     - **4d2** (migration `V42`): anúncios, caixa e salários, mudança de sede e fechar só sem anúncio ativo.
     - **4d3** (migration `V43`): censura por lei, jornal oficial e imprensa do partido.
  5. **4e** (migration `V44`): leilão de diamantes (lote de 500 a cada hora) e leilão de fábricas de nível 100+ por diamantes (2 por dia às 15:00 UTC, 24 horas, lances de nível 60+, taxa de 5%). Bancos e bolsa de diamantes ficam a levantar (a wiki não tem as páginas).
- **Portão:** o artigo do dia é pago sozinho e uma oferta é comprada em partes sem vender mais do que existe. A segunda metade fica atendida na 4a (`MarketTests`); a primeira, na 4c (`PressTests`).

### Etapa A5 — Retenção e linha de base

- Missões, premium, baús e itens temporários, guerras de evento. Em partes:
  - **5a:** missões diárias com resgate e virada às 00:00 UTC, as 6 tarefas de início e o histórico de XP das últimas 24 horas (Docs/01, seção 13.1).
  - **5b:** curva de nível, XP do trabalho e armazém por recurso iguais aos da wiki. O XP de guerra (dano ÷ 10, mínimo 5), o +3% de dano e o +0,75% de renda por nível já batiam.
  - **5c:** classes e insígnias, em duas partes (páginas Sınıf Sistemi e Rozetler & Başarımlar da wiki):
    - **5c1** (migration `V46`): classes (Askeriye, Kalemiye, İlmiye, İsyancı), com bônus da primeira escolha, trava de 7 dias e efeitos no turno, no dano, no tempo das habilidades e na assinatura da independência.
    - **5c2** (migration `V47`): insígnias dadas sozinhas pelas conquistas (social, economia, política e guerra), só prestígio, no perfil.
  - **Perfil de outros jogadores** (sem migration): perfil público, busca por nome e nomes clicáveis (Docs/01, seção 13.3).
  - **Perfil, parte 2** (migration `V48`): biografia, Telegram, bloquear, sigla do partido, coroa do rei, históricos e lista de contribuição de guerra (Docs/01, seção 13.3). Os estilos de nome dos reis saíram do servidor de teste (decisão de 08/12/2026).
  - **5e** (migration `V49`): guerras de evento abertas pelo admin, com lado fixo, XP multiplicado e prêmio ao lado vencedor pela porcentagem do dano (Docs/01, seção 9.4).
  - **Fora do servidor de teste** (decisão do dono do projeto, 08/12/2026): premium, preços da loja de diamantes, baús e os itens que saem deles. Não entram no clone de teste nem na linha de base.
- Rodar o clone com jogadores de teste por pelo menos 2 semanas e **guardar as métricas de linha de base**. O painel do admin calcula e guarda uma foto por dia (Docs/06, seção 8.1).
- **Portão:** métricas do clone coletadas e comparadas com o comportamento observado no Diplomacia.

---

## 3. Fase B — Melhorias

- Uma melhoria por vez, ligada por configuração.
- Cada uma roda o mesmo período da linha de base e registra as mesmas métricas.
- Ordem sugerida: guerras combinadas, um chefe de Estado por partido, itens duráveis, teto de habilidade, mundos com temporada (a maior mudança fica por último; o código da temporada já existe, desligado).
- **Portão:** cada melhoria tem resultado medido, positivo ou negativo, registrado.

A tabela de problemas, evidências, melhorias e métricas fica na análise, seção "Pontos fracos e melhorias".

### 3.1 Ideias anotadas para amadurecer

**Combate por coalizões, com tropas no mapa** (pedido do usuário em 07/12/2026, inspirado no combate de Supremacy; ideia ainda crua, a amadurecer antes de entrar na ordem acima). Substitui o combate da Fase A (golpes numa guerra de 24 h por província) num mundo com a melhoria ligada:

- **Coalizão:** existe só enquanto está montada: desfeita, acaba tudo que era dela. Tem chat próprio e o que mais precisar.
- **Declaração:** a guerra continua começando pela lei de Autorização de guerra. Só depois de o país estar em guerra o governador pode formar a coalizão contra o outro país.
- **Quem forma:** o governador da província.
- **Apoio do governo:** o presidente e os ministros apoiam com as próprias tropas e/ou com dinheiro do país, comprando bônus para as tropas da coalizão: R$ 1.000.000 por +10% de HP ou de ataque, preço fixo, sem escalar. O dinheiro sai do tesouro da província-mãe da coalizão, e o bônus dura todo o ataque ou cerco.
- **Quem entra:** todo jogador do país que esteja na província onde a coalizão é formada.
- **Como entra:** ao formar a coalizão, esses jogadores recebem um aviso de nova guerra a caminho, com a província alvo e uma breve descrição escrita por quem criou a coalizão. Cada um decide se entra ou não, e escolhe quantas e quais tropas manda. O aviso vale até um comandante decretar o início do ataque.
- **Comandantes:** o criador escolhe os comandantes (ele incluso). "Mover as tropas" é decidir se as tropas da coalizão saem para o ataque e qual província atacam; só os comandantes fazem isso e decretam o início do ataque.
- **Início do ataque:** quando um comandante decreta o ataque, o governo e os jogadores da província alvo recebem um aviso de ataque a caminho.
- **Saída:** o jogador só sai da coalizão antes de ela partir para o ataque ou depois de o ataque terminar.
- **Tropas:** cada tropa tem HP e ataque próprios e vida própria: perde HP em combate e pode morrer. HP por unidade (proposta provisória, 10 HP por ponto de poder): Infantaria 10, Tanque 20, Navio 30, Caça 40, Míssil 50. Com isso, o exército inicial (200 infantarias e 100 caças, 600 de poder) tem 6.000 HP: dois exércitos iguais se desgastam em cerca de 10 rodadas, um cerco de meio dia.
- **Volta das tropas:** terminado o ataque, as tropas que sobraram voltam andando para a província-mãe da coalizão (com o mesmo tempo de movimento) e lá são devolvidas a cada jogador.
- **Combate em rodadas:** a chegada à província alvo abre um cerco que roda de hora em hora. Em cada rodada, cada lado causa dano pela fórmula da Fase A (poder das tropas presentes com os bônus do Docs/01, seção 9.2), e esse dano tira HP das tropas inimigas, repartido pela quantidade de cada tipo; a unidade que zera o HP morre. Tropas que chegam no meio do cerco entram na rodada seguinte. O cerco acaba quando um lado fica sem tropas na província ou os comandantes recuam.
- **Pilhar ou capturar:** a província só muda de dono se a coalizão estiver marcada para captura. Sem a marca, vencer o cerco só pilha: a coalizão leva o saque e a província fica com o dono. Proposta provisória: a pilhagem leva os mesmos 30% do valor dos prédios e derruba a mesma metade deles da conquista.
- **Movimento:** duração = distância (km) ÷ 5.000 km/h. Se der menos de 1 hora, arredonda para cima até 1 hora; acima disso vale o tempo calculado. O defensor tem ao menos 1 hora para se preparar.
- **Saque compartilhado:** o criador pode marcar a coalizão com saque compartilhado. Aí, na conquista, metade do saque da província vai aos membros na proporção do dano de cada um, e a outra metade ao tesouro (proporção provisória, para compensar as tropas perdidas).
- **Estado de guerra:** a guerra é um estado entre países, não uma sessão de batalha. Dura sem prazo, até as partes fecharem um cessar-fogo ou um lado perder todas as suas províncias; se a coalizão se desfaz, a guerra entre os países continua. Enquanto dura:
  - os países podem aplicar sanções um ao outro (embargo e as demais pressões do Docs/01, seção 5.4);
  - abre-se um chat entre os presidentes e os ministros ligados ao conflito (Defesa, Relações Exteriores), como ponte de comunicação;
  - a fronteira entre os dois fica fechada para os moradores do outro país: só entra quem tem a cidadania do país ou um visto de fugitivo de guerra.
- **Métricas:** perguntar aos jogadores do playtest, que já jogam o sistema atual do original, qual combate preferiram.
- **Defesa:** só defendem a província atacada os jogadores que se alistarem na defesa do país. Quem se alista escolhe quantas e quais tropas manda, como na coalizão; se não está na província atacada, as tropas vão andando até lá (com o tempo de movimento). Tropas da defesa não se movem depois: só defendem a província atacada. No fim do cerco, as que sobraram voltam andando ao jogador, como as da coalizão.
- **Visto de fugitivo de guerra:** o jogador pede, e o ministro responsável (Relações Exteriores) aprova.
- Copiar a mecânica, não nome, textos, artes ou visual do outro jogo.

**Sistema de notificações** (pedido do usuário em 08/12/2026; o usuário confirmou que o Diplomacia original não tem notificações, então fica fora da Fase A). Hoje o jogador só vê o que mudou quando abre a tela certa; a ideia é avisar no sino (já previsto no topo, Docs/05) e por toast quando algo acontece com ele:

- **Imprensa:** edição nova de um jornal que assino, convite para equipe de jornal, prêmio do artigo do dia.
- **Política:** eleição aberta no meu país, lei votada, nomeação para cargo, pedido de carreira respondido.
- **Guerra:** guerra declarada contra meu país, ataque à minha província, proposta de cessar-fogo.
- **Economia:** oferta minha vendida no mercado, transferência recebida, embargo novo.
- Cada aviso fica guardado (tabela `notification` do Docs/03: jogador, tipo, dados, lida), chega em tempo real pelo WebSocket e pode ser marcado como lido.
- **Métricas:** retorno diário dos jogadores e tempo entre o evento e a reação (votar na eleição, defender a província), com e sem notificações.

## 4. Fase C — Apresentação

- Documento curto em inglês: problema, evidência, mudança e resultado medido, para cada melhoria.
- Protótipo acessível para o time da Targan Labs testar.
- **Portão:** proposta enviada.

---

## 5. Critérios de aceitação por sistema

### 5.1 Mundo e jogador

- Uma conta não entra em dois mundos ativos.
- HP nunca passa de 100 nem fica negativo; o valor lido é o mesmo antes e depois de reiniciar.
- Clique duplo e reenvio não gastam duas vezes.

### 5.2 Economia

- Trabalhar sem 100 HP é recusado.
- A soma produzida numa província num dia nunca passa da cota.
- O salário sai do caixa da fábrica; fábrica sem caixa não aceita trabalho.
- Fábricas de couro, TRM, petróleo e ouro só abrem com Cientista 100.

### 5.3 Habilidades

- Só um upgrade ativo por jogador; o segundo é recusado.
- O upgrade termina no horário salvo, mesmo com o servidor desligado no meio.
- O custo é cobrado uma vez, mesmo com comando reenviado.

### 5.4 Política

- Voto duplicado é recusado; voto é imutável.
- A distribuição de cadeiras bate com o método Hamilton em casos de teste com empate.
- Lei só tem efeito depois de aprovada e no horário do fim da votação.

### 5.5 Guerra

- Guerra sem lei de autorização é recusada.
- Província sem fronteira com o alvo não pode atacar.
- Jogador fora da zona de guerra não luta.
- O vencedor é decidido pela soma de dano no fim das 24 horas, mesmo com o servidor reiniciado durante a guerra.

### 5.6 Imprensa e mercado

- Segundo artigo antes da recarga é recusado.
- Voto de nível baixo vale 1; de nível alto, até 10.
- Compra de mais unidades do que a oferta tem compra só o que existe.

### 5.7 Persistência

- Todo estado sobrevive a reinício.
- Prazos vencidos durante o desligamento são processados na volta, na ordem.

---

## 6. Estratégia de testes

### 6.1 Testes automatizados

- Unidade: fórmulas (HP, dano, felicidade, Hamilton, custo de habilidade).
- Integração: comandos com banco H2, incluindo reenvio e concorrência.
- Tempo: relógio controlado para upgrades, virada do dia, eleições e guerras.
- WebSocket: dois clientes recebem a mesma notificação.

### 6.2 Comparação com o original

- Para cada número levantado, um teste com o caso real observado no Diplomacia (ex.: ganho de um turno numa fábrica de diamantes nível 141).

### 6.3 Testes de abuso

- Clique duplo e reenvio em todo comando que gasta dinheiro.
- Duas compras simultâneas da mesma oferta.
- Dois votos simultâneos do mesmo jogador.
- Trabalho em província onde o jogador não está.
- Comando com `playerId` forjado no corpo.

### 6.4 Modo acelerado

`GAME_SPEED` acelera todos os prazos (upgrades, virada do dia, eleições, guerras) para testar semanas de jogo em horas.

---

## 7. Riscos

| Risco | Prevenção |
|---|---|
| Número inventado tomado como do original | Marcar "a levantar" ou "provisório" em `01`; teste de comparação para cada número levantado |
| Mundo vazio, política sem gente | Grupo fechado de testadores; mapa pequeno |
| Melhoria misturada no clone | Toda melhoria atrás de configuração e registrada na análise |
| Escopo crescer | Seguir as etapas; o que não está no Diplomacia vai para a Fase B |
| Prazos perdidos com servidor desligado | Tudo por `termina_em`, processado na volta (ver `03`) |

---

## 8. Documentação

- Regras novas ou alteradas entram primeiro em `01`.
- Rotas e mensagens novas entram em `03`.
- Telas novas entram em `05`.
- Cada PR que muda regra cita a seção do `01`.

---

## 9. Decisões pendentes

- Números marcados "a levantar" em `01` (curva de XP, fórmula do turno, cotas, curvas de fábrica, custos de unidades, tempo de construção dos prédios, viagem).
- Primeiro governo no mundo de teste: decisão provisória em `01`, seção 8.1 (primeira eleição aberta na criação do mundo).
