# WARZATION — CONTEXTO DO PROJETO

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Pivô aprovado: jogo de sistemas políticos e econômicos em mundos com temporada. Números são **v0, provisórios para teste**.  
**Finalidade:** Fonte única das regras do jogo para todos os membros da equipe — pessoas e ferramentas de desenvolvimento. Roadmap e portões ficam em `02_DIRECAO_DE_DESENVOLVIMENTO.md`; arquitetura e stack em `03_ARQUITETURA_E_STACK.md`.

> **Pivô de 06/12/2026.** A versão 2.x descrevia um jogo de partidas entre nações, com eras históricas, comida, abastecimento e exércitos andando no mapa. Esse desenho foi abandonado. A análise que originou a mudança está em `Docs/Warzation — Análise do Diplomacia e plano de implementação.md`.

---

## 1. Visão geral

O Warzation é um jogo multiplayer de navegador, persistente, em que **cada jogador é uma pessoa** dentro de um país. Os jogadores trabalham, sobem habilidades, fundam partidos, disputam eleições, votam leis, escrevem na imprensa e lutam em guerras que acumulam dano ao longo de 24 horas.

O jogo roda em **mundos separados (servidores) com início e fim**. Cada mundo é uma temporada de 45 dias; quem chega num mundo novo encontra o mapa aberto, e não um mundo já dominado por veteranos.

**Princípio central: não basta conquistar o mundo; é preciso conseguir governá-lo.**

### 1.1 Referência

O desenho parte dos sistemas do Diplomacia (jogo de navegador de política e guerra). A referência orienta os sistemas e o ritmo; o Warzation não copia conteúdo, interface nem números, e corrige os problemas que vêm do mundo único e sem fim (seção 12).

### 1.2 Interface

- **Painéis, listas e formulários**, não interface rica.
- **Um mapa SVG simples** do Nordeste, com províncias clicáveis e coloridas pelo país dono.
- Sem animação e sem unidades andando no mapa.

---

## 2. Mundo e mapa

- O mapa é o **Nordeste**: os 9 estados viram os **9 países** do mundo, cada um com 2 ou 3 províncias, **24 províncias** no total (cenário `nordeste-teste`).
- As fronteiras seguem divisas municipais reais (ver `Backend/data/README.md`). Balanceamento é feito por recursos e regras, nunca inventando fronteiras.
- Províncias litorâneas (`coastal`) são as únicas onde se usam navios.
- Cada mundo aceita até **300 jogadores**.

---

## 3. Sistemas

| Sistema | O que o jogador faz | Fase |
|---|---|---|
| Economia (fábricas) | Trabalha em fábrica gastando HP; ganha dinheiro e recursos | 1 |
| Habilidades | Sobe 4 habilidades com dinheiro, uma por vez, com timer | 1 |
| Províncias e índices | Governo constrói Escola, Base Militar, Estrada e Hospital | 1 |
| Política | Partidos, eleições, parlamento, leis e gabinete | 2 |
| Comunicação | Chats de mundo, país e partido; mensagens privadas | 2 |
| Militar | Treina 5 tipos de unidade no quartel, limitado por vagas | 3 |
| Guerra | Conquista, rebelião e independência com 24 h de dano acumulado | 3 |
| Imprensa | Artigos, votos ponderados por nível, prêmio diário, jornais | 4 |
| Mercado | Livro de ofertas por recurso, sem taxa, embargo entre países | 4 |
| Temporadas e retenção | Fim de mundo, hall da fama, missões diárias | 5 |

---

## 4. Jogador, energia e trabalho

- O jogador tem **nível, XP, HP, dinheiro, diamantes, cidadania e localização** (sempre está numa província).
- **HP:** máximo 100; regenera 5 a cada 6 min (3 a 7, conforme o índice de Saúde da província). O HP é calculado na leitura, sem tick.
- **Trabalho:** um turno custa 100 HP (até ~12 turnos por dia), rende 20 XP e produz `10 × (1 + Cientista × 0,5%)` unidades do recurso da fábrica.
- **Fábricas:** têm dono, província, tipo, nível, salário e caixa. O dono escolhe o salário (mínimo R$ 500 por turno).
- **Cota diária por província e por recurso**, dividida entre todos que trabalham nela. Esgotou, ninguém produz até a virada do dia.
- **XP:** próximo nível exige `50 × nível atual`. Votar a partir do nível 3; fundar partido e ser eleito a partir do nível 5.
- **Dinheiro inicial:** R$ 5.000.

### 4.1 Recursos e fábricas

| Recurso | Fábrica exige | Abrir fábrica |
|---|---|---|
| Aço | Nada | R$ 20.000 |
| Petróleo | Cientista 25 e depósito de petróleo na província | R$ 60.000 |
| Eletrônicos | Cientista 50 | R$ 150.000 |

---

## 5. Habilidades

| Habilidade | Efeito por nível |
|---|---|
| Quartel | +0,3% de poder e +2 vagas de unidade |
| Técnicas de Guerra | +0,5% de dano |
| Cientista | +0,5% de produção; libera fábricas |
| Suprimento | +0,25% de XP e −0,05% no custo de tropas |

- Só **uma** sobe por vez.
- Custo para o nível `n`: `R$ 500 × n`. Tempo: `0,2 × n²` minutos (nível 10: 20 min; 50: ~8 h; 100: ~33 h).
- **Teto de 100 por temporada**, com retorno decrescente acima de 80.
- Régua de balanceamento: um jogador ativo leva uma habilidade a ~100 ou as quatro a ~60 em 45 dias.

---

## 6. Províncias, prédios e índices

- Quatro prédios: **Escola, Base Militar, Estrada e Hospital**, pagos pelo tesouro do país: R$ 50.000 + 200 aço cada; o preço sobe 10% a cada 25 prédios do mesmo tipo no país.
- O índice de 0 a 10 de cada tipo é um **ranking dentro do mundo** pela contagem de prédios: Educação reduz o tempo de habilidade, Militar aumenta o dano, Desenvolvimento aumenta a renda das fábricas, Saúde acelera o HP.
- Felicidade da província = `100 − impostos da província × 0,5`. Abaixo de 70, ou com índices somando menos de 15, abre declaração de independência.

---

## 7. Militar e guerra

### 7.1 Unidades e vagas

| Unidade | Poder | Quartel mínimo | Custo |
|---|---|---|---|
| Infantaria | 1 | 1 | R$ 1.000 |
| Tanque | 2 | 10 | R$ 3.000 + 10 aço |
| Navio (só no litoral) | 3 | 20 | R$ 6.000 + 20 aço + 10 petróleo |
| Caça | 4 | 40 | R$ 12.000 + 30 petróleo + 10 eletrônicos |
| Míssil teleguiado | 5 | 70 | R$ 20.000 + 20 petróleo + 30 eletrônicos |

- **Não há eras.** A guerra evolui porque unidades fortes são caras e exigem Quartel alto e recursos de fábricas com Cientista alto.
- **Vagas no quartel: 20 + 2 por nível de Quartel** (nível 100 = 220). Com vagas sobrando, a infantaria tem o melhor preço por ponto; com vagas cheias, só dá para crescer trocando por caças e mísseis.
- As unidades ficam no quartel do jogador; não se movem pelo mapa.

### 7.2 Dano

```
dano = poder bruto × (1 + bônus aditivos) × (1 + índice militar) × (1 + classe) × (1 + QG do partido)
```

### 7.3 Guerras

- **Conquista:** exige lei de autorização de guerra e fronteira entre a província atacante e o alvo; 30 min de preparação e **24 h de luta**; vence quem somar mais dano. Quem conquista leva a província, o tesouro dela e 30% do valor dos prédios; metade dos prédios é destruída.
- **Rebelião:** abre quando a felicidade do país cai abaixo de 50%. Felicidade do país = `100 − impostos × 0,2 − 20 por guerra atacando − 10 por guerra defendendo`. Rebelião exige jogadores sem cargo no governo nos últimos dias.
- **Independência:** assinaturas de jogadores presentes na província; o dano cai com a distância.
- **Operações militares:** o jogador entra e causa dano automático a cada hora por 24 h. Por ora, luta-se de qualquer lugar.

---

## 8. Política

- **Países** têm forma de governo, tesouro, impostos, felicidade (calculada) e fronteiras.
- **Formas de governo:** república, república parlamentarista, monarquia constitucional e ditadura (sem eleições).
- **Eleições:** votação de 24 h a cada 8 dias; candidatura só por partido; cadeiras pelo método Hamilton. Voto imutável e público.
- **Parlamento:** leis de imposto, orçamento, fronteira, transferência de província, forma de governo, autorização de guerra etc. Maioria simples na maioria; 70% para independência; 80% para ditadura. A regra de maioria vem do tipo da lei.
- **Transferência de província por lei:** 24 h de votação no país que entrega + 1 h de aprovação no que recebe; nada é destruído.
- **Gabinete:** cargos com poderes próprios (Defesa declara guerra, Economia define impostos, Interior aprova cidadania).
- **Partidos:** cargos, tesouro, prédios de partido e salários. **Um partido pode ter no máximo um chefe de Estado no mesmo mundo.**
- **Fronteira fechada:** só cidadãos entram; custa ao país uma taxa por província que sobe conforme mais países fecham.

---

## 9. Viagem e cidadania

- O jogador **trabalha e abre fábrica onde está**; vota, escreve e luta de qualquer lugar.
- Viajar para uma província vizinha custa R$ 200 e leva 10 min por salto.
- Trocar de cidadania: pedido aprovado pelo ministro do Interior (automático se o cargo estiver vago por 24 h), com 7 dias entre trocas. Quem troca perde o cargo e sai do partido de outro país.

---

## 10. Imprensa, mercado e comunicação

- **Artigos:** um a cada 60 min, de 10 a 5.000 caracteres. Voto de 1 a 10 pontos conforme o nível do eleitor. O artigo do dia em cada idioma ganha diamantes. Jornais com dono, editores e repórteres.
- **Mercado:** uma oferta ativa por recurso por jogador, compra parcial, **sem taxa**; preço exibido = média ponderada das 10 ofertas mais baratas; embargo esconde as ofertas do país embargado.
- **Transferência direta de dinheiro** tem limite diário; o resto passa pelo mercado.
- **Chats:** mundo, país, partido e mensagem privada, com moderação (denúncia, silenciar 24 h, filtro, modo lento, histórico de 30 dias).
- **Notificações no jogo:** upgrade pronto, HP cheio, guerra, eleição, lei em votação, oferta vendida, mensagem e menção.

---

## 11. Ciclo de vida de um mundo

| Período | O que acontece |
|---|---|
| Dia 0 | Mundo abre. Cadastro aberto até o dia 15. |
| Dias 0–3 — Fundação | Paz total. Governo provisório do sistema em cada país (imposto fixo de 10%). Jogadores escolhem cidadania e fundam partidos. |
| Dia 3 | Primeira eleição em todos os países. |
| Dias 4–7 | Governos eleitos operam. Guerra bloqueada. |
| Dia 7 em diante | Guerras, rebeliões e independências liberadas. Eleições a cada 8 dias. |
| Dia 43 | Nenhuma guerra nova; as abertas terminam normalmente. |
| Dia 45 | Mundo congela, gera o hall da fama e fica só leitura por 30 dias. |

- **Uma conta tem um mundo ativo por vez.**
- Na entrada, países com menos jogadores dão bônus de dinheiro inicial. Quem entra depois do dia 7 ganha bônus de XP decrescente.
- Passando de 80% de ocupação, o sistema agenda a abertura do próximo mundo.
- **Vitória:** no dia 45 vence o país com mais províncias (desempate por tesouro e depois por poder militar). Se um país controlar 60% das províncias por 72 h seguidas, o mundo termina na hora.
- **Hall da fama:** país, partido e jogador (dano, imprensa, riqueza, XP).
- **O que passa para o próximo mundo:** conta, perfil, histórico, títulos, medalhas e cosméticos. **Nada mecânico** (dinheiro, habilidades, nível, itens, diamantes).

---

## 12. O que não copiar do Diplomacia

| Problema | Solução no Warzation |
|---|---|
| Mundo único e permanente | Temporadas de duração fixa e novos mundos |
| Habilidades até 999 | Teto de 100 por temporada com retorno decrescente |
| Guerras combinadas entre aliados para farmar XP | XP de guerra limitado por par de países |
| Um partido governando vários países | Um chefe de Estado por partido por mundo |
| Rebeliões encenadas pela elite | Rebelião exige jogadores sem cargo recente |
| Itens de baú de 1 a 3 dias | Itens cosméticos ou que duram a temporada |
| Contas secundárias | Uma conta por pessoa por mundo |

---

## 13. Monetização e antiabuso

- **Premium vende só cosmético e conforto:** bandeira, moldura, cor de perfil, selos; fila de **um** próximo upgrade (não acelera), estatísticas e push.
- **Não vende:** dinheiro, diamante, pílula, item de combate, aceleração de timer nem trabalho automático. Diamantes e pílulas só vêm de missões diárias e do prêmio da imprensa.
- Login com Google ou e-mail verificado; uma conta por pessoa por mundo.
- Sinais de multiconta (mesmo IP/dispositivo, transferências num só sentido, votos sempre iguais) viram fila de revisão do admin, sem banimento automático.
- Limite de ações por minuto e token de sessão curto.
- Todo evento importante (trabalho, transferência, voto, dano) vai para o log de eventos do mundo.

---

## 14. Glossário

| Termo | Definição |
|---|---|
| **Mundo** | Servidor de jogo com início e fim; uma temporada de 45 dias. |
| **Jogador** | Personagem de uma conta dentro de um mundo. |
| **País** | Um dos 9 estados do Nordeste, com governo, tesouro e cidadãos. |
| **Província** | Região controlada por um país; tem índices, prédios, fábricas e cotas. |
| **Cota diária** | Limite de produção de um recurso numa província, zerado na virada do dia. |
| **Virada do dia** | Processo diário que zera cotas, paga salários, recalcula índices e premia o artigo do dia. |
| **Vagas** | Quantidade de unidades que o quartel de um jogador comporta. |
| **Dano acumulado** | Soma do dano de cada lado ao longo das 24 h de uma guerra. |

---

## 15. Estado das decisões

### 15.1 Decisões confirmadas

- Jogo de painéis com mapa SVG simples; sem animação nem unidades no mapa.
- Mundos separados com temporada de 45 dias; uma conta, um mundo ativo.
- Mapa do Nordeste: 9 países, 24 províncias.
- Sem eras; progressão militar por custo, requisitos e vagas do quartel.
- Navios só em províncias litorâneas.
- Quatro habilidades com teto de 100 por temporada; uma sobe por vez.
- Um chefe de Estado por partido por mundo.
- Nada mecânico atravessa temporadas.
- Premium só cosmético e de conforto.
- Stack: Java 21 + Spring Boot, React + TypeScript + Vite, PostgreSQL e WebSocket; servidor autoritativo.

### 15.2 Pendências

- Valor da cota diária por província (calibrar na Fase 1).
- Quais províncias têm depósito de petróleo.
- Se a guerra exige estar perto da frente ou pode ser de qualquer lugar (hoje: qualquer lugar).
- Preço do premium.
- Lista completa de leis, cargos do gabinete e prédios de partido.
- Regras detalhadas de independência (assinaturas, custo, queda de dano por distância).
- Quantidade e recompensas das missões diárias.

Quando um valor for necessário antes da decisão definitiva, usar parâmetro configurável em `Backend/data/rules/game-rules.json`, marcado como **provisório para teste**.

---

## 16. Orientações para membros da equipe e ferramentas de IA

1. Leia este documento, `02_DIRECAO_DE_DESENVOLVIMENTO.md` e `03_ARQUITETURA_E_STACK.md` antes de propor mudanças de mecânica ou arquitetura.
2. Não reintroduza eras, comida, abastecimento, movimento de unidades no mapa ou partidas de 3 a 6 nações: são do desenho antigo.
3. Todo dado de jogo pertence a um mundo (`world_id`); conta, perfil e conquistas são globais.
4. Diferencie **decisão confirmada**, **parâmetro provisório (v0)** e **pendência**.
5. Não implemente nada que venda vantagem mecânica.
6. Mantenha economia, guerra, votos e eleições sob autoridade do servidor; o cliente só envia intenções.
7. Use dados configuráveis para custos, tempos, limites e fórmulas.
8. Atualize documentação e testes sempre que uma regra confirmada mudar.
