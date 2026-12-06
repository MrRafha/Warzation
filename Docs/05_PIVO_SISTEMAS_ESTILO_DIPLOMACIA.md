# WARZATION — PIVÔ: FOCO EM SISTEMAS (ESTILO DIPLOMACIA)

**Versão:** 1.0  
**Data:** 6 de dezembro de 2026  
**Status:** Decisão aprovada. Substitui as partes de `01` e `02` que tratam de
eras históricas e de interface rica. O restante daqueles documentos continua
valendo até ser revisado.  
**Plano completo:** [Warzation — Análise do Diplomacia e plano de implementação](https://claude.ai/artifact/6p76r1TQHdLBKZf9bjcmib)

---

## 1. O que mudou

| Antes | Agora |
|---|---|
| Interface rica, com mapa como tela principal e unidades se movendo | Interface de **painéis, listas e formulários**, como o Diplomacia, mais **um mapa SVG simples** |
| Quatro eras (Antiga, Medieval, Industrial, Moderna), começando no pré-histórico | **Sem eras.** O jogo começa no presente, e a evolução vem de **custo, requisitos e capacidade** |
| Profundidade vinda de conteúdo (muitas unidades e construções por era) | Profundidade vinda de **sistemas que se alimentam**: economia, habilidades, política, guerra, imprensa e mercado |
| Mundo único | **Mundos (servidores) com temporada**, para que um novato não caia num mapa já dominado |

O motivo: o que prende o jogador no Diplomacia é a camada social e
econômica, não a parte gráfica. Painéis custam muito menos para construir e
manter, e deixam o time gastar o tempo nas regras.

## 2. Interface

- Telas como páginas de painel: Perfil, Trabalho, Habilidades, Província,
  País, Partido, Parlamento, Guerra, Imprensa e Mercado.
- O mapa é **um SVG estático** do cenário (Nordeste no teste), com províncias
  clicáveis e coloridas pelo país dono. Clique abre o painel da província.
  Sem animação, sem unidades desenhadas no mapa.
- O mapa reaproveita a geometria que já existe em `tools/mapdata` e
  `Frontend/src/features/map`.
- Mobile first: tudo precisa caber numa coluna.

## 3. Progressão sem eras

A guerra evolui aos poucos porque as unidades fortes são **caras e exigem
requisitos**, não porque uma era foi desbloqueada.

### 3.1 Unidades

| Unidade | Poder | Libera com | Custo | Papel |
|---|---|---|---|---|
| Infantaria | 1 | Quartel 1 | Barato, só dinheiro | Começo de jogo; melhor preço por ponto de poder |
| Tanque | 2 | Quartel intermediário | Dinheiro + recurso comum | Meio de jogo |
| Navio | 3 | Quartel intermediário | Dinheiro + recurso intermediário | **Só em províncias litorâneas** |
| Caça | 4 | Quartel alto | Dinheiro + recurso caro | Fim de jogo |
| Míssil teleguiado | 5 | Quartel muito alto | Dinheiro + recursos caros | Endgame; pior preço por ponto, melhor poder por vaga |

Os números exatos (nível de quartel, custos) ficam em
`Backend/data/rules/game-rules.json` e são balanceados em teste.

### 3.2 Por que a unidade cara vale a pena: capacidade do quartel

No Diplomacia, o míssil custa cerca de **R$ 41 mil por ponto de poder**, contra
**R$ 18 mil** do caça. Mesmo assim os veteranos fazem mísseis, porque o
**quartel tem vagas limitadas**. Quando as vagas acabam, o que importa é o
**poder por vaga**, não o preço.

Regra para o Warzation:

- Cada jogador tem uma **capacidade de unidades** que cresce com a habilidade
  Quartel.
- Enquanto há vagas sobrando, a unidade barata é a escolha eficiente.
- Quando as vagas enchem, só dá para crescer trocando unidades fracas por
  fortes. É isso que empurra o jogador para caças e mísseis no fim.
- **Sem esse limite, todo mundo faria só a unidade mais barata por ponto.**
  O limite é obrigatório, não opcional.

### 3.3 Recursos como portão

- Recursos básicos (dinheiro e um recurso comum) são produzidos por qualquer
  fábrica.
- Recursos caros só saem de fábricas que exigem a habilidade **Cientista**
  alta.
- Logo, para fazer caças e mísseis, alguém precisa ter investido em economia,
  seja o próprio jogador ou quem vende no mercado. Isso cria comércio e
  especialização.

### 3.4 Teto por temporada

Como o mundo termina, as habilidades têm um teto por temporada e retorno
decrescente acima de certo nível. Isso evita a diferença de 350 contra 1 que
existe no Diplomacia.

## 4. O que sai do escopo

- Eras, árvore de pesquisa por era e marcos de era.
- Construções exclusivas de era (Curral, Acampamento etc.), que passam a ser
  revistas dentro do modelo de prédios de província (Escola, Base Militar,
  Estrada, Hospital).
- Unidades de corpo a corpo, ranged, cavalaria e cerco.
- Movimento de tropas em tempo real no mapa. A guerra passa a ser por
  **dano acumulado em 24 horas** numa província de fronteira.

## 5. O que continua

- Servidor autoritativo e tempo persistente (prazos com `termina_em`, HP
  calculado na leitura).
- Mapa de teste do Nordeste com 24 províncias.
- Spring Boot + PostgreSQL no backend, React + Vite no frontend.
- Regras em arquivos de dados, não no código.

## 6. Próximos passos

1. Revisar `01_CONTEXTO_DO_PROJETO.md` e `02_DIRECAO_DE_DESENVOLVIMENTO.md`
   para remover as eras e alinhar o roadmap às 5 fases do plano (núcleo
   econômico, política, guerra, imprensa e mercado, temporadas).
2. Abrir issues da Fase 1: trabalho com HP, cota por província, 4
   habilidades com timer, prédios e índices, painel de província no mapa SVG.
3. Definir em `game-rules.json` a tabela de unidades com capacidade de
   quartel.
