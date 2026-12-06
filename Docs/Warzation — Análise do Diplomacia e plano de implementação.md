# Warzation — Análise do Diplomacia e plano de implementação

Dec 6, 2026 · @Rafhael Hanry

## Resumo

O Warzation pode reaproveitar quase todo o desenho do Diplomacia: jogadores reais governando países por partidos, eleições, parlamento, imprensa e guerras que acumulam dano em 24 horas. O diferencial é rodar em **mundos (servidores) separados com início e fim**, para que um jogador novo não caia num mapa já dominado.

No Diplomacia, um mundo único e permanente faz a diferença entre veteranos e novatos só crescer. Em dezembro de 2026, um partido (Fuerza Azteca) governava os 5 maiores países do bloco sul-americano, e jogadores veteranos tinham habilidades acima do nível 350 enquanto novatos começam no 1.

O plano abaixo mapeia os sistemas do jogo, descreve as regras levantadas na wiki e nas telas, propõe uma arquitetura multi-mundo para a stack do Warzation (Spring Boot, PostgreSQL, React + Vite) e um roadmap em fases, começando pelo mapa do Nordeste.

## Decisões de design (06/12)

- **Interface de painéis, não interface rica.** Telas de painel, listas e formulários, como o Diplomacia, mais **um mapa SVG simples** do Nordeste com províncias clicáveis e coloridas pelo dono. Sem animação nem unidades andando no mapa.
- **Sem eras históricas.** O jogo começa no presente. A guerra evolui aos poucos porque unidades fortes são **caras e têm requisitos**: nível do Quartel e recursos que só saem de fábricas com Cientista alto.
- **Capacidade do quartel é obrigatória.** Cada jogador tem vagas de unidade que crescem com o Quartel. Com vagas sobrando, a infantaria é a mais eficiente por ponto de poder; com vagas cheias, só dá para crescer trocando por caças e mísseis, que têm mais poder por vaga. No Diplomacia, o míssil custa \~R$41 mil por ponto contra \~R$18 mil do caça e só vale por causa desse limite.
- **Navios só em províncias litorâneas**, o que dá valor estratégico ao litoral.

| Unidade | Poder | Libera com | Papel |
| --- | --- | --- | --- |
| Infantaria | 1 | Quartel 1 | Começo; melhor preço por ponto |
| Tanque | 2 | Quartel intermediário | Meio de jogo |
| Navio | 3 | Quartel intermediário | Só no litoral |
| Caça | 4 | Quartel alto | Fim de jogo |
| Míssil teleguiado | 5 | Quartel muito alto | Endgame; melhor poder por vaga |

As regras ficam em `Docs/01_CONTEXTO_DO_PROJETO.md` e o roadmap em `Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md`.

## Sistemas do Diplomacia

O jogo tem 9 sistemas que se alimentam: a economia gera dinheiro e recursos, que viram habilidades, exército e prédios; a política decide guerras e impostos; a imprensa move a opinião.

| Sistema | O que o jogador faz | Prioridade no Warzation |
| --- | --- | --- |
| Economia (fábricas) | Trabalha em fábrica gastando HP; ganha dinheiro, recurso ou diamante | MVP |
| Habilidades | Sobe 4 habilidades com dinheiro ou diamante, uma por vez, com timer | MVP |
| Províncias e índices | Governador e governo constroem escola, base, estrada, hospital | MVP |
| Militar | Treina 5 tipos de unidade no quartel; poder = soma das unidades × bônus | Fase 3 |
| Guerra | Conquista, rebelião e independência com 24h de dano acumulado | Fase 3 |
| Política | Partidos, eleições a cada \~8 dias, parlamento com 20+ tipos de lei, gabinete | Fase 2 |
| Imprensa | Artigos pessoais, jornais com equipe, votos ponderados por nível, prêmio diário | Fase 4 |
| Mercado | Livro de ofertas por recurso, sem taxa, embargo entre países | Fase 4 |
| Itens, baús e missões | Itens temporários, missões diárias, roda da sorte, premium | Fase 5 |

## Regras levantadas

Os números abaixo vêm da wiki oficial e das telas do jogo em 06/12/2026. Servem de ponto de partida para balancear o Warzation, não para copiar.

### Economia e energia

- Cada turno de trabalho custa 100 HP; o HP máximo é 100 e regenera de 3 a 7 a cada 6 minutos, conforme o índice de Saúde da província.
- Pílulas recarregam o HP na hora (1 pílula = 1 HP; 1 diamante = 5 pílulas), com espera de 10 minutos entre usos.
- O dono da fábrica escolhe salário fixo por turno ou porcentagem da produção.
- Cada província tem uma **cota diária por recurso**, dividida entre todos que trabalham nela; acabou, ninguém produz até a meia-noite.
- Fábricas de couro, ouro, petróleo e TRM exigem a habilidade Cientista no 100; a de diamante, não.

### Habilidades

- Quatro habilidades de 1 a 999: Quartel (+0,3% de poder e +1 de capacidade por nível), Técnicas de Guerra (+0,5% de dano), Cientista (+0,5% de produção) e Suprimento (+0,25% de XP, −0,05% no custo de tropas).
- Só uma sobe por vez. O custo cresce linear com o nível; o tempo cresce bem mais rápido (dobrar o nível multiplica o tempo por \~5,7).
- Pontos passivos: 1 por nível do jogador, em 4 trilhas (Propaganda, Impostos, Voo, Armazém).

### Províncias e índices

- Quatro prédios: Escola, Base Militar, Estrada e Hospital, pagos pelo tesouro do país com dinheiro e recursos; o preço sobe 10% a cada 25 prédios do tipo.
- O índice de 0 a 10 é um **ranking mundial** pela contagem de prédios. Educação reduz tempo de habilidade, Militar aumenta dano, Desenvolvimento aumenta renda de fábrica, Saúde acelera o HP.
- Felicidade da província = 100 − (impostos da província × 0,5); abaixo de 70, ou com índices somando menos de 15, abre declaração de independência.

### Militar e guerra

- Cinco unidades (poder 1 a 5): Infantaria, Tanque, Navio, Caça e Míssil, liberadas pelo nível do Quartel; custam dinheiro + recursos.

```latex
\text{dano} = \text{poder bruto} \times (1 + \text{b\^onus aditivos}) \times (1 + \text{\'indice militar}) \times (1 + \text{classe}) \times (1 + \text{QG do partido})
```

- Conquista: lei de Autorização de Guerra; a província atacante precisa fazer fronteira com o alvo; 30 minutos de preparação e 24 horas de luta; vence quem somar mais poder.
- Quem conquista leva a província, o tesouro dela e 30% do valor dos prédios; metade dos prédios é destruída.
- Rebelião: abre quando a felicidade do país cai abaixo de 50%; o rebelde mais forte vira chefe de Estado. Felicidade do país = 100 − (impostos × 0,2) − 20 por guerra atacando − 10 por guerra defendendo.
- Independência: 3 assinaturas de jogadores nível 20+ presentes na província, 250 diamantes cada; o dano cai com a distância (até −70%).
- Operações militares: o jogador entra e causa dano automático a cada hora por 24 horas.

### Política

- Formas de governo: república, república parlamentarista, monarquia constitucional e ditadura (sem eleições).
- Eleições: votação de 24h a cada \~8 dias; candidatura só por partido; voto a partir do nível 15; cadeiras pelo método Hamilton, para membros nível 20+. Parlamento de 50 a 200 cadeiras.
- Parlamento: mais de 20 tipos de lei (impostos, orçamento, fronteiras, censura, transferência de território, forma de governo). Maioria simples na maioria; 70% para independência; 80% para declarar ditadura.
- Transferência de província: 24h de votação no país que entrega + 1h de aprovação no que recebe; nada é destruído.
- Gabinete de 8 cargos com poderes próprios (Defesa declara guerra, Economia define impostos, Interior aprova cidadania).
- Partidos: fundação a partir do nível 20, 5 cargos, 4 prédios de partido (XP, dano, viagem, jornal) e salários pagos pelo tesouro do partido.
- Fronteiras fechadas custam ao país uma taxa por província que **sobe conforme mais países fecham**.

### Imprensa

- Artigo pessoal a cada 60 minutos (até 30 com a habilidade Propaganda), de 10 a 5.000 caracteres, em 16 idiomas.
- Voto vale de 1 a 10 pontos conforme o nível do eleitor; a nota vira reputação do autor.
- Todo dia o artigo com mais pontos em cada idioma ganha diamantes.
- Jornais com dono, editores e repórteres, assinantes, anúncios pagos e selo de censura.

### Mercado

- Uma oferta ativa por recurso, até 40.000 unidades; compra parcial; **sem taxa**.
- Preço exibido = média ponderada das 10 ofertas mais baratas; gráfico com ponto a cada 2 horas.
- Embargo esconde as ofertas do país embargado.

### Itens, baús e retenção

- Itens militares temporários (1 a 30 dias, a maioria 1 a 3), que somam tempo se forem do mesmo tipo.
- Missões diárias (trabalhar 1, 3 e 5 vezes, entrar numa guerra, curtir 5 autores) com dinheiro, XP e diamantes.
- Premium: trabalho automático por 24h, upgrade automático, 25% de desconto em habilidades.

Fontes: [Rotinas diárias](https://wiki.diplomacia.com.tr/wiki/G%C3%BCnl%C3%BCk_Rutinler), [Trabalho](https://wiki.diplomacia.com.tr/wiki/%C3%87al%C4%B1%C5%9Fma_Sistemi), [Habilidades](https://wiki.diplomacia.com.tr/wiki/Beceri_Sistemi), [Prédios](https://wiki.diplomacia.com.tr/wiki/Binalar_%26_Altyap%C4%B1), [Unidades](https://wiki.diplomacia.com.tr/wiki/Birimler_%26_Silahlar), [Guerra](https://wiki.diplomacia.com.tr/wiki/Sava%C5%9F_Mekani%C4%9Fi), [Troca de província](https://wiki.diplomacia.com.tr/wiki/B%C3%B6lgenin_El_De%C4%9Fi%C5%9Ftirmesi), [Eleições](https://wiki.diplomacia.com.tr/wiki/Se%C3%A7imler), [Parlamento](https://wiki.diplomacia.com.tr/wiki/Parlamento), [Partidos](https://wiki.diplomacia.com.tr/wiki/Siyasi_Partiler), [Imprensa](https://wiki.diplomacia.com.tr/wiki/Bas%C4%B1n_ve_Gazeteler), [Mercado](https://wiki.diplomacia.com.tr/wiki/Pazar).

## Arquitetura multi-mundo

Um mundo é uma linha na tabela world, e todo dado de jogo leva uma coluna world\_id: abrir um servidor novo é criar o registro e copiar o mapa, sem mexer nos outros. Escolhi coluna em vez de schema por mundo porque as migrações do Flyway rodam uma vez só, o JPA não precisa trocar de schema e o código atual já funciona assim com match\_id. As contas, o perfil e as conquistas ficam em tabelas globais e acompanham o jogador entre temporadas.

&#91;embedded content: arquitetura multi-mundo · 5 componentes\]

O cliente fala com o lobby para escolher o mundo e depois com a API daquele mundo; o agendador roda as regras de tempo (virada do dia, fim de guerra, eleições) e grava direto no schema do mundo.

### Modelo de dados por mundo

| Tabela | Campos principais | Observação |
| --- | --- | --- |
| world | id, nome, início, fim, status | Tabela global; um registro por temporada |
| player | id, account\_id, nível, xp, hp, dinheiro, diamantes, cidadania, localização | Um por conta por mundo; todas as tabelas de jogo levam world\_id |
| skill | player\_id, tipo, nível, upgrade\_termina\_em | Só um upgrade ativo por jogador |
| province | id, nome, país, índices, cotas do dia, paz\_até | O Nordeste em 2 a 3 províncias por estado |
| building | province\_id, tipo, quantidade | Índice recalculado na virada do dia |
| factory | id, dono, província, tipo, nível, salário, caixa | Cota da província limita a produção |
| country | id, nome, forma de governo, tesouro, impostos, felicidade, fronteiras | Felicidade calculada, não digitada |
| party, party\_member | ideologia, cargos, tesouro, prédios | Cargo de chefe de Estado limitado por partido |
| election, vote | tipo, abre\_em, fecha\_em; eleitor, candidato | Voto imutável e público |
| law, law\_vote | tipo, parâmetros (JSON), regra de maioria, fecha\_em | A regra de maioria vem do tipo da lei |
| war, war\_hit | atacante, defensor, província, tipo, fim; jogador, lado, dano | Vencedor = maior soma de dano no fim |
| article, article\_vote | autor, idioma, texto; eleitor, peso | Peso do voto pelo nível do eleitor |
| market\_listing | vendedor, recurso, preço, quantidade | Uma oferta ativa por recurso por jogador |

### Como os ticks funcionam

- Tudo que tem prazo guarda um `termina_em`; o agendador busca o que venceu e aplica a regra, em vez de rodar um loop por segundo.
- A virada do dia zera cotas, paga salários, recalcula índices e escolhe o artigo do dia, numa única transação por mundo.
- O HP não precisa de tick: é calculado na leitura a partir do último valor salvo e do tempo passado.

## Ciclo de vida de um mundo

Um mundo dura uma temporada de **45 dias**. Tudo nela é pensado para que quem chega no dia 1 tenha espaço político de verdade, e quem chega depois ainda consiga entrar. Os prazos abaixo são proposta v0 e ficam em `game-rules.json`.

| Período | O que acontece |
| --- | --- |
| Dia 0 | Mundo abre. Cadastro aberto até o dia 15. |
| Dias 0–3 — Fundação | Paz total. Os países são os **9 estados do Nordeste**, cada um com suas províncias, sob um governo provisório do sistema (imposto fixo de 10%). Jogadores escolhem cidadania e fundam partidos. |
| Dia 3 | Primeira eleição em todos os países (24 horas). |
| Dias 4–7 | Governos eleitos operam: impostos, orçamento, prédios, fronteiras. Guerra ainda bloqueada. |
| Dia 7 em diante | Guerras, rebeliões e independências liberadas. Eleições a cada 8 dias. |
| Dia 43 | Nenhuma guerra nova pode ser declarada; as abertas terminam normalmente. |
| Dia 45 | Mundo congela, gera o hall da fama e fica só leitura por 30 dias. |

### Entrada de jogadores

- **Uma conta tem um mundo ativo por vez.** Para entrar num mundo novo, sai do atual (ou espera ele terminar).
- Cada mundo aceita até **300 jogadores** no mapa de 24 províncias. Quando um mundo passa de 80% de ocupação, o sistema agenda a abertura do próximo.
- Na entrada, o jogador escolhe o país. Países com menos jogadores dão um bônus de dinheiro inicial, para equilibrar a distribuição.
- Quem entra depois do dia 7 ganha bônus de XP decrescente, para alcançar o nível de voto e de partido rápido.

### Como a temporada termina

- **Fim normal:** no dia 45 vence o país com mais províncias; empate desempata por tesouro e depois por poder militar total.
- **Fim antecipado:** se um país controlar 60% das províncias por 72 horas seguidas, o mundo termina na hora.
- **Rankings do hall da fama:** país, partido e jogador (dano em guerra, imprensa, riqueza e XP).

### O que o jogador leva para o próximo mundo

- Conta, perfil, histórico de temporadas, títulos e medalhas (ex.: "Chefe de Estado — Mundo 3", "Artigo do dia × 5").
- Cosméticos.
- **Nada mecânico:** dinheiro, habilidades, nível, itens e diamantes ficam no mundo. Todo mundo recomeça igual.

### Limites contra a dominação

- Um partido pode ter no máximo **um chefe de Estado** no mesmo mundo.
- Habilidades têm teto de **100 por temporada**, com retorno decrescente acima de 80.

## Números iniciais (v0)

Valores de partida para a Fase 1 e a Fase 3. Todos são **provisórios**, vivem em `Backend/data/rules/game-rules.json` e serão ajustados com os testes. A régua usada: um jogador ativo, numa temporada de 45 dias, deve conseguir levar uma habilidade a \~100 ou as quatro a \~60.

### Energia, trabalho e XP

| Regra | Valor v0 |
| --- | --- |
| HP máximo | 100 |
| Regeneração | 5 HP a cada 6 min (3 a 7 conforme o índice de Saúde) |
| Custo de um turno de trabalho | 100 HP → até 12 turnos por dia sem pílula |
| Produção por turno | 10 unidades × (1 + Cientista × 0,5%) |
| Salário mínimo por turno | R$ 500, definido pelo dono da fábrica |
| Dinheiro inicial | R$ 5.000 |
| XP por turno de trabalho | 20 |
| XP para o próximo nível | 50 × nível atual |
| Nível para votar | 3 (\~1 dia de jogo) |
| Nível para fundar partido e ser eleito | 5 (\~2 dias de jogo) |

### Habilidades

| Regra | Valor v0 |
| --- | --- |
| Custo para subir ao nível n | R$ 500 × n |
| Tempo para subir ao nível n | 0,2 × n² minutos (nível 10: 20 min; nível 50: \~8 h; nível 100: \~33 h) |
| Teto por temporada | 100, com retorno decrescente acima de 80 |
| Upgrades simultâneos | 1 por jogador |

### Recursos e fábricas

| Recurso | Fábrica exige | Abrir fábrica |
| --- | --- | --- |
| Aço | Nada | R$ 20.000 |
| Petróleo | Cientista 25 e depósito na província | R$ 60.000 |
| Eletrônicos | Cientista 50 | R$ 150.000 |

Cada província tem uma **cota diária por recurso**, dividida entre quem trabalha nela. O valor da cota é calibrado no teste da Fase 1.

### Unidades e vagas

| Unidade | Poder | Quartel mínimo | Custo | Custo aprox. por ponto |
| --- | --- | --- | --- | --- |
| Infantaria | 1 | 1 | R$ 1.000 | R$ 1.000 |
| Tanque | 2 | 10 | R$ 3.000 + 10 aço | \~R$ 1.750 |
| Navio (só no litoral) | 3 | 20 | R$ 6.000 + 20 aço + 10 petróleo | \~R$ 2.800 |
| Caça | 4 | 40 | R$ 12.000 + 30 petróleo + 10 eletrônicos | \~R$ 5.100 |
| Míssil teleguiado | 5 | 70 | R$ 20.000 + 20 petróleo + 30 eletrônicos | \~R$ 7.000 |

- **Vagas no quartel:** 20 + 2 por nível de Quartel (nível 100 = 220 vagas).
- Com as vagas cheias, trocar 220 infantarias (poder 220) por 220 mísseis (poder 1.100) é o único jeito de crescer. É isso que leva o fim de jogo para caças e mísseis.
- Custos aproximados por ponto consideram aço a R$ 50, petróleo a R$ 150 e eletrônicos a R$ 400.

### Prédios de província

- Escola, Base Militar, Estrada e Hospital: R$ 50.000 + 200 aço cada, pagos pelo tesouro do país.
- O preço sobe 10% a cada 25 prédios do mesmo tipo no país.
- O índice de 0 a 10 continua sendo um ranking dentro do mundo.

## Comunicação e notificações

No Diplomacia, metade do jogo acontece no chat. Sem isso, partido e governo não funcionam.

- **Canais:** mundo, país, partido e mensagem privada. Comentários em artigos ficam na imprensa.
- **Notificações no jogo** (via o WebSocket que já existe), com lista de não lidas:
  - upgrade de habilidade pronto e HP cheio;
  - guerra declarada contra o seu país ou na sua província;
  - eleição aberta e resultado;
  - lei em votação, para quem tem cadeira;
  - oferta vendida no mercado;
  - mensagem privada e menção.
- **Push no navegador** fica para depois da Fase 4.
- **Moderação:** denúncia de mensagem, silenciar por 24 horas (moderadores), filtro básico de palavras, modo lento no chat do mundo e histórico guardado por 30 dias.

## Viagem e fronteiras

- O jogador sempre está numa província. **Trabalha e abre fábrica onde está.** Vota, escreve e luta de qualquer lugar.
- Viajar para uma província vizinha custa R$ 200 e leva 10 minutos por salto.
- **Fronteira fechada:** só cidadãos do país entram nas províncias dele.
- **Trocar de cidadania:** pedido aprovado pelo ministro do Interior (ou automático se o cargo estiver vago por 24 horas), com espera de 7 dias entre trocas. Quem troca perde o cargo de governo e sai do partido, se o partido for de outro país.
- Assinar uma declaração de independência exige estar na província.

## Monetização e antiabuso

### O que o premium vende

- Cosméticos: bandeira, moldura e cor do perfil, selos no jornal.
- Conforto: fila de **um** próximo upgrade de habilidade (não acelera nada), estatísticas detalhadas e notificações push.
- **Não vende:** dinheiro, diamante, pílula, item de combate, aceleração de timer ou trabalho automático.
- Diamantes e pílulas só vêm de missões diárias e do prêmio da imprensa.

### Antiabuso

- Login com Google ou e-mail verificado; **uma conta por pessoa por mundo**.
- Sinais de multiconta viram fila de revisão do admin, sem banimento automático: mesmo IP ou dispositivo, transferências sempre num só sentido, votos sempre iguais.
- Transferência direta de dinheiro entre jogadores tem limite diário; o resto passa pelo mercado.
- Limite de ações por minuto por conta e token de sessão curto, para atrapalhar bots.
- Todo evento importante (trabalho, transferência, voto, dano) fica no log de eventos do mundo, que é auditável.
- Painel de admin: buscar jogador, ver o log, silenciar, suspender.

## Migração do código atual

O repositório hoje é um jogo de **partidas** (sala, 3 a 6 nações, economia de comida em ciclos de 60 minutos, unidades se movendo). O modelo novo é de **mundo persistente com jogadores individuais**. Boa parte da base serve.

| Hoje | O que fazer | Vira |
| --- | --- | --- |
| Cenário, `scenario_provinces`, `tools/mapdata`, `nordeste-regions.json` | Reaproveitar | Mapa do mundo |
| Tela de mapa (`MapScreen`, `ProvincePanel`, `projection`) | Reaproveitar e simplificar | Mapa SVG clicável |
| WebSocket (`RealtimeSender`, broadcasters) | Reaproveitar | Notificações e chat |
| `ProcessedCommand` (comandos idempotentes) | Reaproveitar | Proteção contra clique duplo em todas as ações |
| `EconomyClock` e `EconomyScheduler` (ciclos com recuperação) | Reaproveitar | Agendador da virada do dia e dos prazos |
| `MatchEventLog` | Reaproveitar | Log de eventos do mundo |
| Validação do `game-rules.json` | Reaproveitar | Regras v0 deste doc |
| `Match` | Transformar | `World` (status, início, fim) |
| `MatchParticipant` | Transformar | `Player` (um por conta por mundo) |
| `MatchProvince` | Transformar | `Province` (país dono, índices, cotas) |
| `MatchBuilding` | Transformar | `Building` com os 4 prédios novos |
| `MatchProvinceStock` | Transformar | Cota diária da província |
| `Room`, `RoomCommand`, `devRoom` | Descartar | Substituído pelo lobby de mundos |
| `MatchUnit` com movimento | Descartar | Unidades no quartel do jogador |
| Eras, Curral, Acampamento, comida e fome (`V9`) | Descartar | — |

A migração é feita numa etapa própria (Etapa 0 do roadmap), antes de qualquer sistema novo, para o resto do trabalho já nascer no modelo certo.

## Roadmap

Sete etapas, em ordem. Cada uma termina num **portão**: um teste que prova que ela funciona antes de começar a próxima. Tudo roda no mapa do Nordeste com os números v0 deste doc.

### Etapa 0 — Fundação do modelo novo

- Criar `Account`, `World`, `Player` e `Province` com `world_id`, a partir das tabelas de partida (ver Migração do código atual).
- Lobby de mundos: listar, entrar, sair (um mundo ativo por conta).
- Remover sala, eras, comida e fome; trocar o `game-rules.json` pelas regras v0.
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

### Decisões ainda em aberto

- Valor da cota diária por província (calibrar na Fase 1).
- Quais províncias têm depósito de petróleo.
- Se a guerra exige estar perto da frente ou pode ser de qualquer lugar (hoje: qualquer lugar).
- Preço do premium.

## O que não copiar

Os maiores problemas do Diplomacia vêm do mundo único e sem fim; quase todos se resolvem com temporadas e alguns limites.

| Problema observado | Efeito no jogador | Solução no Warzation |
| --- | --- | --- |
| Mundo único e permanente | Novato cai num mapa já dividido, sem espaço político | Mundos com temporada de duração fixa e novos mundos abrindo |
| Habilidades até 999 sem teto prático | Veterano com 350+ é imbatível para quem chega | Teto por temporada e retorno decrescente acima de um nível |
| Guerras combinadas entre aliados ("guerra de XP") | XP e ranking inflados; o povo paga com felicidade | XP de guerra só contra países fora do bloco, ou limitado por par de países |
| Um partido governa vários países | O bloco vira um só jogador; política perde sentido | Limite de cargos de chefe de Estado por partido no mesmo mundo |
| Revoltas e transições encenadas | Rebelião vira ferramenta da elite | Rebelião exige jogadores sem cargo no governo nos últimos dias |
| Itens de baú que duram 1 a 3 dias | Diamante gasto sem efeito duradouro; sensação de pay-to-win | Itens cosméticos ou que duram a temporada inteira |
| Contas secundárias permitidas | Um jogador vale por dois na economia e no voto | Uma conta por pessoa por mundo |

O que vale manter: imprensa com voto ponderado e prêmio diário, transferência de província por lei, cota de recurso por província, taxa de fronteira que sobe com o número de países fechados e o mercado sem taxa.
