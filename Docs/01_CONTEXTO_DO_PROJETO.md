# WARZATION — CONTEXTO DO PROJETO E REGRAS DO JOGO

**Versão:** 3.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Regras consolidadas após o pivô para um jogo focado em sistemas. Números marcados como **v0** são provisórios e vivem em `Backend/data/rules/game-rules.json`.  
**Finalidade:** fonte única das regras do jogo. Escopo e etapas ficam em `02_DIRECAO_DE_DESENVOLVIMENTO.md`; arquitetura em `03_ARQUITETURA_E_STACK.md`; telas em `05_INTERFACE_E_TELAS.md`.

---

## 0. Histórico de decisões

| Data | Decisão |
|---|---|
| 15/11/2026 | Versão 2.1: jogo de partidas com quatro eras, movimento de tropas em tempo real e logística de comida. |
| 06/12/2026 | **Pivô (v3.0):** o jogo passa a ser um mundo persistente por temporadas, no estilo do Diplomacia (Targan Labs). Saem as eras, a interface rica e o movimento de tropas; entram jogadores individuais, política com partidos e eleições, imprensa e mercado. A guerra evolui por custo, requisitos e capacidade do quartel. |

O motivo do pivô: o que prende o jogador num jogo de estratégia de navegador é a camada social e econômica (governar, votar, escrever, negociar), não a parte gráfica. Painéis custam muito menos para construir e manter e deixam o tempo do time nas regras.

---

## 1. Visão geral

Warzation é um jogo de estratégia política multiplayer para navegador. Cada jogador é **um cidadão** de um país num mapa real dividido em províncias. Ele trabalha, investe, sobe habilidades, entra num partido, vota, se candidata, escreve na imprensa e luta nas guerras do seu país. Os países são governados pelos próprios jogadores.

O diferencial em relação ao Diplomacia: o jogo roda em **mundos (servidores) com temporada de duração fixa**. Ninguém cai num mapa já dominado por veteranos com anos de vantagem; todo mundo começa igual quando um mundo abre.

**Princípio central: não basta conquistar o mundo; é preciso conseguir governá-lo.**

### 1.1 Pilares

1. **Economia:** trabalhar, abrir fábricas, produzir recursos e negociar no mercado.
2. **Política:** partidos, eleições, parlamento, leis e governo.
3. **Guerra:** quartel, unidades, conquista, rebelião e independência.
4. **Opinião:** imprensa com votos ponderados e chat.

### 1.2 Referência

O Diplomacia (diplomacia.com.tr) é a referência de sistemas. Os números dele, levantados na wiki oficial e nas telas do jogo em dezembro de 2026, servem de ponto de partida, não de cópia. Interface, textos e conteúdo são próprios.

---

## 2. Mundo e temporada

### 2.1 Mundos

- Um **mundo** é uma instância do jogo com mapa, países, jogadores e economia próprios.
- Uma conta tem **um mundo ativo por vez**.
- Cada mundo aceita até **300 jogadores** (v0) no mapa de teste. Quando passa de 80% de ocupação, o sistema agenda a abertura do próximo.
- Conta, perfil, títulos e medalhas são globais. Todo o resto pertence ao mundo.

### 2.2 Calendário da temporada (v0: 45 dias)

| Período | O que acontece |
|---|---|
| Dia 0 | Mundo abre. Cadastro aberto até o dia 15. |
| Dias 0–3 — Fundação | Paz total. Países sob governo provisório do sistema (imposto fixo de 10%). Jogadores escolhem cidadania e fundam partidos. |
| Dia 3 | Primeira eleição em todos os países (24 horas). |
| Dias 4–7 | Governos eleitos operam. Guerra bloqueada. |
| Dia 7 em diante | Guerras, rebeliões e independências liberadas. Eleições a cada 8 dias. |
| Dia 43 | Nenhuma guerra nova pode ser declarada. |
| Dia 45 | Mundo congela, gera o hall da fama e fica só leitura por 30 dias. |

### 2.3 Entrada

- Na entrada, o jogador escolhe o país de cidadania. Países com menos jogadores dão bônus de dinheiro inicial.
- Quem entra depois do dia 7 recebe bônus de XP decrescente.

### 2.4 Fim e vitória

- **Fim normal:** no dia 45 vence o país com mais províncias. Desempate: tesouro, depois poder militar total.
- **Fim antecipado:** um país com 60% das províncias por 72 horas seguidas encerra o mundo.
- **Hall da fama:** rankings de país, partido e jogador (dano, imprensa, riqueza, XP).

### 2.5 O que passa para o próximo mundo

- Perfil, histórico de temporadas, títulos, medalhas e cosméticos.
- **Nada mecânico:** dinheiro, habilidades, nível, unidades, itens e diamantes ficam no mundo.

---

## 3. Mapa

### 3.1 Cenário de teste: Nordeste

- 24 províncias em 9 estados (2 ou 3 por estado), nomeadas pelas principais cidades. Arquivo: `Backend/data/scenarios/nordeste-teste`.
- Fronteiras reais. Províncias são nós de um grafo; fronteiras terrestres são arestas.
- **15 províncias são litorâneas** (`coastal`), o que importa para navios.
- Depósitos de recursos (`deposits`, com abundância BAIXA, MEDIA ou ALTA) definem onde cada recurso rende mais.

### 3.2 Países iniciais

- Cada um dos **9 estados é um país** no começo do mundo, com suas províncias e capital na província da capital estadual.
- O mapa muda durante a temporada por guerra, transferência por lei e independência.

---

## 4. Jogador

### 4.1 Atributos

- Nível e XP, HP (energia), dinheiro, diamantes, pílulas.
- **Cidadania** (país) e **localização** (província onde está).
- Partido (opcional), cargo de governo (opcional).
- Quatro habilidades, quartel com unidades.

### 4.2 Nível e XP (v0)

| Regra | Valor |
|---|---|
| XP para o próximo nível | 50 × nível atual |
| XP por turno de trabalho | 20 |
| Outras fontes | artigo publicado, votos recebidos, dano em guerra, missões diárias |
| Votar | nível 3 (~1 dia de jogo) |
| Fundar partido e ser candidato | nível 5 (~2 dias de jogo) |

### 4.3 Energia (HP) e pílulas

- HP máximo 100. Regenera 5 HP a cada 6 minutos, de 3 a 7 conforme o índice de Saúde da província onde o jogador está.
- O HP não é guardado a cada minuto: é calculado na leitura a partir do último valor salvo e do tempo passado.
- Pílulas recarregam HP na hora (1 pílula = 1 HP), com espera de 10 minutos entre usos. Pílulas vêm de missões diárias e prêmios; não são vendidas por dinheiro real.

---

## 5. Economia

### 5.1 Trabalho

- Um turno de trabalho custa **100 HP**: até 12 turnos por dia sem pílula.
- O jogador trabalha numa fábrica **da província onde está**, dele ou de outro jogador.
- Cada turno produz 10 unidades × (1 + Cientista × 0,5%) × multiplicador do depósito, e paga o salário.
- O dono define o salário por turno (mínimo R$ 500) e paga do caixa da fábrica.
- Dinheiro inicial: R$ 5.000.

### 5.2 Recursos e fábricas (v0)

| Recurso | Uso | Fábrica exige | Abrir fábrica | Depósito |
|---|---|---|---|---|
| Dinheiro | Tudo | — | — | — |
| Aço | Unidades médias, prédios | Nada | R$ 20.000 | Metal aumenta a produção (×0,5 / ×1 / ×1,5) |
| Petróleo | Navios, caças, mísseis | Cientista 25 | R$ 60.000 | **Só em províncias com depósito de petróleo** |
| Eletrônicos | Caças, mísseis | Cientista 50 | R$ 150.000 | — |

- Cada fábrica tem nível; subir de nível aumenta a produção (custos de nível: a calibrar na Etapa 1).
- **Cota diária por recurso em cada província**, dividida entre todos que trabalham nela. Esgotou, ninguém produz aquele recurso ali até a virada do dia. O valor é calibrado no teste da Fase 1.

### 5.3 Impostos

- **Imposto de renda** do país: porcentagem do salário, vai para o tesouro do país.
- **Imposto de província**: porcentagem da produção, vai para o tesouro do país.
- Impostos afetam a felicidade (ver 8.3).

### 5.4 Mercado

- Livro de ofertas por recurso. Uma oferta ativa por recurso por jogador, até 40.000 unidades. Compra parcial.
- **Sem taxa.**
- Preço exibido = média ponderada das 10 ofertas mais baratas; histórico com um ponto a cada 2 horas.
- Embargo entre países esconde as ofertas do país embargado.
- Transferência direta de dinheiro entre jogadores tem limite diário (v0: R$ 50.000).

---

## 6. Habilidades

Quatro habilidades, de 1 até o teto da temporada:

| Habilidade | Efeito por nível |
|---|---|
| **Quartel** | +0,3% de poder militar e +2 vagas no quartel; libera unidades |
| **Técnicas de Guerra** | +0,5% de dano |
| **Cientista** | +0,5% de produção; libera fábricas de petróleo e eletrônicos |
| **Suprimento** | +0,25% de XP e −0,05% no custo de unidades |

| Regra (v0) | Valor |
|---|---|
| Custo para subir ao nível n | R$ 500 × n |
| Tempo para subir ao nível n | 0,2 × n² minutos (nível 10: 20 min; 50: ~8 h; 100: ~33 h) |
| Upgrades simultâneos | 1 por jogador |
| Teto por temporada | 100, com retorno decrescente acima de 80 |

Calibragem: um jogador ativo, em 45 dias, leva uma habilidade a ~100 ou as quatro a ~60.

---

## 7. Províncias, prédios e índices

### 7.1 Prédios

| Prédio | Índice | Efeito do índice |
|---|---|---|
| Escola | Educação | Reduz o tempo das habilidades |
| Base Militar | Militar | Aumenta o dano |
| Estrada | Desenvolvimento | Aumenta a renda das fábricas |
| Hospital | Saúde | Acelera a regeneração de HP |

- Custo v0: R$ 50.000 + 200 aço por prédio, pago pelo **tesouro do país**. O preço sobe 10% a cada 25 prédios do mesmo tipo no país.
- O **índice de 0 a 10** é um ranking dentro do mundo pela contagem de prédios do tipo. É recalculado na virada do dia.

### 7.2 Governador

- O chefe de Estado nomeia um governador por província. O governador pede obras ao tesouro e define o imposto da província dentro do limite da lei.

---

## 8. Política

### 8.1 Países e formas de governo

- Formas: república, república parlamentarista, monarquia constitucional e ditadura (sem eleições).
- Todo país começa como **república sob governo provisório** do sistema até a primeira eleição (dia 3).
- Trocar a forma de governo é uma lei; virar ditadura exige 80% do parlamento.

### 8.2 Partidos

- Fundação a partir do nível 5. Um partido é registrado num país; só cidadãos desse país podem ser membros.
- Cinco cargos internos (presidente, vice, tesoureiro, secretário, porta-voz), tesouro próprio e salários pagos pelo tesouro do partido.
- **Um partido pode ter no máximo um chefe de Estado no mesmo mundo.**

### 8.3 Felicidade

- **País:** 100 − (imposto de renda × 0,2) − 20 por guerra em que ataca − 10 por guerra em que defende. Abaixo de 50%, abre rebelião.
- **Província:** 100 − (imposto da província × 0,5). Abaixo de 70, ou com os índices somando menos de 15, abre independência.

### 8.4 Eleições

- Votação de 24 horas a cada 8 dias. Candidatura só por partido. Voto a partir do nível 3, secreto até o fim e imutável.
- Parlamento de 20 a 100 cadeiras (proporcional aos cidadãos), distribuídas pelo **método Hamilton** entre membros nível 5+ das listas.
- Na república, o chefe de Estado é eleito por voto direto; na república parlamentarista e na monarquia constitucional, o primeiro-ministro sai do parlamento.

### 8.5 Parlamento e leis

- Cada lei tem votação com prazo (v0: 12 horas) e regra de maioria definida pelo tipo.
- Leis básicas (Fase 2): imposto de renda, imposto de província, orçamento, fronteiras abertas ou fechadas, transferência de província, embargo.
- Leis da Fase 3: autorização de guerra, paz, cessar-fogo, aliança.
- Maioria simples na maioria das leis; 70% para independência; 80% para ditadura.

### 8.6 Gabinete

Oito cargos nomeados pelo chefe de Estado, cada um com poderes próprios: Defesa (declara guerra autorizada), Economia (impostos dentro da lei), Interior (aprova cidadania), Exterior (alianças), Educação, Saúde, Infraestrutura e Comunicação.

### 8.7 Transferência de província por lei

- 24 horas de votação no país que entrega + 1 hora de aprovação no que recebe. Nada é destruído.

### 8.8 Fronteiras

- Fronteira fechada: só cidadãos entram nas províncias do país.
- Fechar custa ao país uma taxa diária por província, que **sobe conforme mais países fecham**.

---

## 9. Militar e guerra

### 9.1 Unidades (v0)

| Unidade | Poder | Quartel mínimo | Custo | Custo aprox. por ponto |
|---|---|---|---|---|
| Infantaria | 1 | 1 | R$ 1.000 | R$ 1.000 |
| Tanque | 2 | 10 | R$ 3.000 + 10 aço | ~R$ 1.750 |
| Navio | 3 | 20 | R$ 6.000 + 20 aço + 10 petróleo | ~R$ 2.800 |
| Caça | 4 | 40 | R$ 12.000 + 30 petróleo + 10 eletrônicos | ~R$ 5.100 |
| Míssil teleguiado | 5 | 70 | R$ 20.000 + 20 petróleo + 30 eletrônicos | ~R$ 7.000 |

Custo por ponto calculado com aço a R$ 50, petróleo a R$ 150 e eletrônicos a R$ 400.

### 9.2 Vagas no quartel

- Capacidade = 20 + 2 × nível de Quartel (nível 100 = 220 vagas). Cada unidade ocupa uma vaga.
- Com vagas sobrando, a infantaria é a mais eficiente por ponto. Com vagas cheias, só dá para crescer trocando unidades fracas por fortes. **É isso que leva o fim de jogo para caças e mísseis.** Sem esse limite, todo mundo faria só a unidade mais barata.
- Unidades podem ser desmontadas para liberar vaga, sem reembolso.
- Navios só contam no dano de guerras em que a província disputada é litorânea.

### 9.3 Dano

```text
dano = poder bruto × (1 + bônus aditivos) × (1 + índice militar) × (1 + bônus de classe)
poder bruto = soma do poder das unidades × (1 + Quartel × 0,3%)
bônus aditivos = Técnicas de Guerra × 0,5% + itens
```

O jogador ataca gastando HP (v0: 10 HP por ataque) e causa o dano inteiro do seu quartel. As unidades não morrem.

### 9.4 Conquista

- Exige lei de autorização de guerra contra o país alvo.
- A província atacante precisa fazer fronteira com o alvo.
- 30 minutos de preparação e **24 horas de luta**. Vence quem somar mais dano.
- Quem conquista leva a província, o tesouro dela e 30% do valor dos prédios; metade dos prédios é destruída.
- Província conquistada fica em paz por 24 horas.

### 9.5 Rebelião

- Abre quando a felicidade do país fica abaixo de 50%.
- Rebeldes lutam contra o governo por 24 horas; se vencerem, o rebelde que mais causou dano vira chefe de Estado até a próxima eleição.
- Só podem ser rebeldes jogadores sem cargo de governo nos últimos 7 dias.

### 9.6 Independência

- Abre quando a felicidade da província fica abaixo de 70 ou os índices somam menos de 15.
- Exige 3 assinaturas de jogadores nível 5+ presentes na província, 100 diamantes cada (v0).
- Se vencer, a província vira um país novo. O dano dos rebeldes cai com a distância à capital (até −70%).

### 9.7 Paz e cessar-fogo

- Paz é uma lei aprovada nos dois países. Cessar-fogo encerra as guerras abertas sem trocar província.

---

## 10. Imprensa

- Artigo pessoal a cada 60 minutos, de 10 a 5.000 caracteres, título até 80, com categoria (notícia, análise, opinião, guia).
- Voto vale de 1 a 10 pontos conforme o nível de quem vota; a soma vira reputação do autor e XP.
- Todo dia, à meia-noite do servidor, o artigo com mais pontos em cada idioma ganha diamantes.
- Jornais com dono, editores e repórteres, assinantes e comentários.

---

## 11. Viagem

- Viajar para uma província vizinha custa R$ 200 e leva 10 minutos por salto.
- O jogador trabalha e abre fábrica onde está; vota, escreve e luta de qualquer lugar.
- Assinar independência exige estar na província.
- **Trocar de cidadania:** aprovada pelo ministro do Interior (ou automática com o cargo vago por 24 horas), com espera de 7 dias entre trocas. Quem troca perde o cargo de governo e sai do partido se o partido for de outro país.

---

## 12. Comunicação

- Canais: mundo, país, partido e mensagem privada. Comentários ficam nos artigos.
- Notificações no jogo: upgrade pronto, HP cheio, guerra contra o seu país, eleição aberta e resultado, lei em votação, oferta vendida, mensagem e menção.
- Moderação: denúncia, silenciar por 24 horas, filtro de palavras, modo lento no chat do mundo, histórico de 30 dias.

---

## 13. Retenção e monetização

- **Missões diárias:** trabalhar 1, 3 e 5 vezes, atacar numa guerra, votar em 5 artigos. Pagam dinheiro, XP, pílulas e diamantes.
- **Diamantes:** ganhos em missões e prêmios da imprensa. Usados em pílulas extras e assinaturas de independência. Não são vendidos por dinheiro real.
- **Premium:** cosméticos (bandeira, moldura, cores, selos) e conforto (fila de um próximo upgrade, estatísticas, push). Não vende dinheiro, diamante, pílula, item de combate, aceleração nem trabalho automático.

---

## 14. Regras de integridade

- Uma conta por pessoa por mundo. Login com Google ou e-mail verificado.
- Proibido bot, script ou automação de ações.
- Sinais de multiconta (mesmo IP ou dispositivo, transferências num só sentido, votos sempre iguais) vão para revisão manual.
- Limite de ações por minuto por conta.

---

## 15. Glossário

| Termo | Significado |
|---|---|
| Mundo | Instância do jogo com temporada própria. |
| Temporada | Período de vida de um mundo (v0: 45 dias). |
| País | Unidade política governada por jogadores; dono de províncias e tesouro. |
| Província | Nó do mapa; tem dono, prédios, índices e cotas. |
| Cidadania | País ao qual o jogador pertence politicamente. |
| Localização | Província onde o jogador está fisicamente. |
| Virada do dia | Processamento à meia-noite do servidor: cotas, índices, prêmios. |
| Vaga | Espaço no quartel ocupado por uma unidade. |
| Portão | Teste que fecha uma etapa de desenvolvimento. |

---

## 16. Orientações para a equipe e ferramentas de IA

- Este documento manda nas regras. Se o código divergir, abra uma issue antes de mudar qualquer um dos dois.
- Números v0 vivem em `game-rules.json`; não os espalhe pelo código.
- Não reintroduza eras, movimento de tropas ou logística de comida sem uma decisão registrada na seção 0.
