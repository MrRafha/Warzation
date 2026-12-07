# WARZATION — CONTEXTO DO PROJETO E REGRAS DO JOGO

**Versão:** 4.0  
**Última atualização:** 6 de dezembro de 2026  
**Status:** Regras da **Fase A (clone fiel do Diplomacia)**. Números vêm do Diplomacia; os marcados **a levantar** ainda precisam ser medidos no jogo. Os que o código já usa sem valor levantado aparecem como **provisório** e vivem em `Backend/data/rules/game-rules.json`.  
**Finalidade:** fonte única das regras do jogo. O plano e a análise ficam em `Warzation — Análise do Diplomacia e plano de implementação.md`; etapas em `02_DIRECAO_DE_DESENVOLVIMENTO.md`; arquitetura em `03_ARQUITETURA_E_STACK.md`; telas em `05_INTERFACE_E_TELAS.md`.

---

## 0. Histórico de decisões

| Data | Decisão |
|---|---|
| 15/11/2026 | Versão 2.1: jogo de partidas com quatro eras, movimento de tropas em tempo real e logística de comida. |
| 06/12/2026 | Pivô (v3.0): mundo persistente por temporadas, no estilo do Diplomacia (Targan Labs). Saem eras, interface rica e movimento de tropas. |
| 06/12/2026 | **Plano em três fases (v4.0):** a **Fase A** é um clone fiel das regras e números do Diplomacia, num mundo único e sem fim; a **Fase B** testa melhorias uma de cada vez, com métricas contra o clone; a **Fase C** apresenta os resultados à Targan Labs. As temporadas viram uma melhoria da Fase B. |
| 06/12/2026 | Sem cidades: a província é a menor unidade do mapa, cada uma com seu governador. Recursos iguais aos do Diplomacia (diamante, couro, TRM, petróleo e ouro); o dono da fábrica escolhe salário fixo ou porcentagem da produção. |
| 06/12/2026 | Prédios levantados na wiki do Diplomacia: custo, preço por faixa, índice por ranking e efeitos. Quem paga é o **tesouro da província**, não o do país. |

**Regra da Fase A:** regras e números são os do Diplomacia. Número desconhecido fica **a levantar** e é medido no jogo antes de implementar; não se inventa valor. Toda diferença em relação ao original é uma melhoria da Fase B, registrada na análise.

**O que se copia e o que não se copia:** copiam-se sistemas, regras e números (mecânica de jogo). Nome, textos, artes e identidade visual do Diplomacia não são copiados; o mapa, a interface e os textos do Warzation são próprios.

---

## 1. Visão geral

Warzation é um jogo de estratégia política multiplayer para navegador. Cada jogador é **um cidadão** de um país num mapa real dividido em províncias. Ele trabalha, investe, sobe habilidades, entra num partido, vota, se candidata, escreve na imprensa e luta nas guerras do seu país. Os países são governados pelos próprios jogadores.

**Princípio central: não basta conquistar o mundo; é preciso conseguir governá-lo.**

### 1.1 Pilares

1. **Economia:** trabalhar, abrir fábricas, produzir recursos e negociar no mercado.
2. **Política:** partidos, eleições, parlamento, leis e governo.
3. **Guerra:** quartel, unidades, conquista, rebelião e independência.
4. **Opinião:** imprensa com votos ponderados e chat.

### 1.2 Referência

O Diplomacia (diplomacia.com.tr) é a referência. Os números foram levantados na wiki oficial e nas telas do jogo em dezembro de 2026; as fontes estão na análise.

---

## 2. Mundo

### 2.1 Fase A: mundo único

- Um mundo, como no original: **sem temporada, sem data de fim e com cadastro sempre aberto**.
- O código guarda o mundo numa tabela com `world_id` em todo dado de jogo; abrir outros mundos fica para a Fase B.
- No `game-rules.json`, `world.seasonEnabled` é `false`. Os valores da temporada (`seasonDays` 45, `registrationDays` 15) ficam guardados para a Fase B.
- Limite de jogadores por mundo: provisório (300), a levantar se o original tem limite.
- O dia do mundo conta as viradas do dia já aplicadas.

### 2.2 Entrada

- O jogador escolhe o país de cidadania e começa na capital desse país.
- Dinheiro inicial: provisório (R$ 5.000), a levantar.

### 2.3 Fase B: mundos com temporada

Descrita na análise (seção "Detalhe da maior melhoria"). Liga-se com `world.seasonEnabled: true`: temporada de duração fixa, cadastro com prazo, vitória por províncias e só perfil, títulos e cosméticos passam para o próximo mundo.

---

## 3. Mapa

### 3.1 Cenário de teste: Nordeste

- 24 províncias em 9 estados (2 ou 3 por estado), nomeadas pelas principais cidades. Arquivo: `Backend/data/scenarios/nordeste-teste`.
- **Não há cidades no jogo.** O nome e a posição da cidade principal (`mainCity`) servem só para nomear a província e posicionar o marcador.
- Fronteiras reais. Províncias são nós de um grafo; fronteiras terrestres são arestas.
- **15 províncias são litorâneas** (`coastal`), o que importa para navios.
- Depósitos de recursos (`deposits`) por província.
- O tamanho do mapa é a única adaptação da Fase A: o mundo de teste é pequeno.

### 3.2 Países iniciais

- Cada um dos **9 estados é um país** no começo, com suas províncias e capital na província da capital estadual.
- O mapa muda por guerra, transferência por lei e independência.

---

## 4. Jogador

### 4.1 Atributos

- Nível e XP, HP (energia), dinheiro, diamantes, pílulas.
- **Cidadania** (país) e **localização** (província onde está).
- Partido (opcional), cargo de governo (opcional), patente militar pelo nível (ex.: Coronel no nível 41).
- Quatro habilidades, habilidades passivas, quartel com unidades e armazém pessoal.

### 4.2 Nível e XP

| Regra | Valor |
|---|---|
| XP por turno de trabalho | 20 |
| Curva de XP por nível | A levantar (provisório no código: 50 × nível atual) |
| Votar | Nível 15 |
| Fundar partido | Nível 20 |
| Bônus de nível na renda | +30% no nível 41 (curva exata a levantar) |

### 4.3 Energia (HP) e pílulas

- HP máximo 100. Regenera **de 3 a 7 HP a cada 6 minutos**, conforme o índice de Saúde da província onde o jogador está (tabela na seção 7.1).
- O HP é calculado na leitura a partir do último valor salvo e do tempo passado.
- Pílulas recarregam HP na hora (**1 pílula = 1 HP**), com espera de **10 minutos** entre usos.
- **1 diamante = 5 pílulas.**

---

## 5. Economia

### 5.1 Trabalho

- Um turno de trabalho custa **100 HP**.
- O jogador trabalha numa fábrica **da província onde está**, dele ou de outro jogador, se houver vaga de trabalhador.
- Cada turno rende dinheiro e 20 diamantes (fábrica de diamante) ou recurso (as outras), conforme a fábrica, e 20 XP.

**Turno numa fábrica de diamante** (levantado parcela por parcela e conferido em 5 fábricas de Buenos Aires, níveis 26, 48, 76, 111 e 141, e na wiki oficial). Toda parcela é arredondada para baixo.

| Parcela | Regra | Caso real (jogador nível 50, fábrica 141) |
|---|---|---|
| Base | `1.293 × (1 + (nível da fábrica − 1) × 3,9%)`, nível travado em 200 (~R$ 50,4 por nível) | R$ 8.352 |
| + Bônus de nível | 0,75% da base por nível do jogador acima do 1 | R$ 3.069 (36,75%) |
| + Cientista | 0,25% da base por nível | R$ 2.088 (Cientista 100) |
| = Subtotal | nível e Cientista **se somam** sobre a base | R$ 13.509 |
| + Bônus da região | fixo da província por tipo de fábrica, de 3% a 20%; aplicado a cada parcela do subtotal | R$ 2.565 (19%) |
| = Bruto | | R$ 16.074 |
| − Imposto | do país, depois da região; o Especialista em Impostos reduz o imposto em 0,5% por ponto | sem imposto visível |
| + Desenvolvimento + Édito | sobre o bruto depois do imposto, somados | R$ 964 + R$ 964 (índice 2 → 6%; Édito +6%) |
| Divisão do salário | fixo ou porcentagem (seção acima) | 100% para quem trabalha |
| + Classe | por último, sobre a parte do jogador | R$ 3.600 (Burocracia +20%) |
| = **Total** | | **R$ 21.602** |
| Diamantes | **20 fixos por turno**, sempre para quem trabalha; não mudam com nível, habilidade, bônus, imposto ou salário | 20 |

- **Cota de diamantes:** cada província tem uma cota diária de diamantes (ex.: 1.460/1.700 numa região lotada). **Provisório:** 1.700 por dia; com a cota esgotada, o turno paga o dinheiro sem diamantes (o que o original faz: a levantar).
- O código (`Production.diamondTurn`) reproduz o caso real no real. Imposto, Édito e classe ainda não existem e entram como zero; o bônus da região vem do cenário.
- **Bônus da região no mapa próprio:** o Nordeste do Warzation não tem os valores do Diplomacia; cada província recebe o seu (3% a 20% por tipo de fábrica) pela vocação econômica real da região: PIB e rebanho do IBGE, campos de petróleo e minas reais. Método, valores e fontes em `Backend/data/scenarios/nordeste-teste/BONUS_DA_REGIAO.md`. Nas fábricas de recurso, o bônus multiplica a produção antes da cota (ordem exata a levantar).

**Fórmulas provisórias do turno** (no código até os valores reais serem levantados; ficam em `economy` no `game-rules.json`):

| Regra | Provisório | De onde veio |
|---|---|---|
| Produção de recurso | 10 × nível da fábrica × (1 + Cientista × 0,5%) | Sem dado; a levantar (a Burocracia dá +10% e o Desenvolvimento +2% por ponto) |
| Cota diária por recurso e província | 1.700, igual em todas | Exemplo de Buenos Aires |
| Armazém | 90.000 × (1 + Cientista × 0,5%) | Aproximado do exemplo de 133.650 com Cientista 93 |
| Subir a fábrica do nível n | 10 × n diamantes | Exemplo nível 2 → 3: 20 diamantes |
| Vagas de trabalhador | 3 + nível da fábrica | Exemplo: 5 vagas no nível 2 |

- A cota vale para os recursos; a renda da fábrica de diamante não tem cota no código (a levantar se há).
- Se a parte do dono não couber no armazém dele, o excesso se perde; a de quem trabalha precisa caber, senão o turno é recusado.

### 5.2 Recursos e fábricas

| Fábrica | Custo de construção | Requisito |
|---|---|---|
| Diamante | R$ 10.000 | Nenhum |
| Couro | R$ 15.000 | Cientista 100 |
| TRM | R$ 25.000 | Cientista 100 |
| Petróleo | R$ 30.000 | Cientista 100 |
| Ouro | R$ 45.000 | Cientista 100 |

- O uso de cada recurso (unidades, prédios) é a levantar.
- Subir o nível da fábrica custa diamantes (nível 2 → 3: 20 diamantes; curva a levantar).
- Cada nível tem um número de vagas de trabalhador (ex.: 5 vagas no nível 2; curva a levantar).
- **Armazém pessoal** com capacidade (ex.: 133.650 com Cientista 93; fórmula a levantar).
- **Cota diária por recurso em cada província**, dividida entre todos que trabalham nela (ex.: Buenos Aires 1.700). Acabou, ninguém produz aquele recurso ali até a meia-noite. Valor por província a levantar.

### 5.3 Impostos

- Impostos de renda e de província vão para o tesouro do país e afetam a felicidade (ver 8.3).
- A habilidade passiva Especialista em Impostos reduz o imposto pago.

### 5.4 Mercado

- Livro de ofertas por recurso. **Uma oferta ativa por recurso**, até 40.000 unidades. Compra parcial.
- **Sem taxa.**
- Preço exibido = média ponderada das 10 ofertas mais baratas; gráfico com um ponto a cada 2 horas.
- Embargo esconde as ofertas do país embargado.

### 5.5 Economia avançada

- Salão de leilões: fábricas, diamantes e premium.
- Bancos abertos por jogadores.
- Bolsa de diamantes: 1.000 diamantes ≈ R$ 10,45 milhões; compra a partir do nível 30, conta com 30 dias.

---

### 5.6 Classes e éditos

- **Classe** do jogador (o perfil chama de classe; o detalhamento do turno usa o nome do personagem, ex.: Escriba para Burocracia):

  | Classe | Efeito |
  |---|---|
  | Burocracia | +20% no dinheiro da fábrica de diamante e +10% na de recurso, aplicado por último |
  | Militar | +20% de dano |
  | Acadêmicos | −10% no tempo das habilidades |
  | Rebelde | +30% de dano em revolta |

  Como se escolhe e se troca de classe: a levantar.
- **Édito:** item equipável com bônus temporário (ex.: "Édito do Estandarte, Produção +6%"). Enquanto equipado e não expirado, soma com o Desenvolvimento no turno. Como se obtém: a levantar (itens entram na Etapa A5).

---

## 6. Habilidades

### 6.1 Habilidades principais

Quatro habilidades, de 1 a 999:

| Habilidade | Efeito por nível |
|---|---|
| **Quartel** | +0,3% de poder militar e +1 de capacidade do quartel; libera unidades |
| **Técnicas de Guerra** | +0,5% de dano |
| **Cientista** | +0,25% de renda em fábricas de diamante, +0,5% de produção de recursos, +0,5% de capacidade do armazém; no 100, libera as fábricas de couro, TRM, petróleo e ouro |
| **Suprimento e Instrução** | +0,25% de XP e −0,05% no custo de unidades |

- Todas começam no nível 1. Só uma sobe por vez, paga com dinheiro ou diamante, com timer. O nível sobe no horário salvo, mesmo com o servidor desligado no meio. Pagar com diamante: a levantar (no código, só dinheiro).
- O custo cresce linear com o nível; o tempo cresce bem mais rápido (dobrar o nível multiplica o tempo por ~5,7). Tabela exata a levantar.
- **Provisório no código:** custo de R$ 500 × nível; tempo de 12 s × nível^2,511 em segundos de jogo. O expoente reproduz a curva levantada (×5,7 ao dobrar); a escala é estimada (nível 10: ~65 min; nível 50: ~2,5 dias; nível 100: ~15 dias).
- **Carreira acadêmica:** o jogador pede a carreira na página de uma província, e o Ministro da Educação ou o chefe de Estado do país dela aprova. Só um pedido ou carreira por vez, e dá para cancelar. Enquanto ativa, o tempo das habilidades cai pelo índice de Educação **da província da carreira**, esteja o jogador onde estiver (seção 7.1). **Provisório até a política (Etapa A2):** o pedido é aprovado na hora.
- Efeitos já aplicados no código: Cientista (requisito e bônus das fábricas, armazém) e Suprimento (XP do trabalho). Quartel e Técnicas de Guerra entram com a guerra; o desconto do Suprimento, com as unidades.

### 6.2 Habilidades passivas

1 ponto por nível do jogador. Resetar é grátis: o jogador redistribui os pontos quando quiser.

| Passiva | Efeito por ponto | Máximo |
|---|---|---|
| Propaganda | −1 min na recarga de artigo (base 60 min) | 30 |
| Especialista em Impostos | −0,5% de imposto | 30 |
| Voo Rápido | Reduz o tempo de viagem (quanto: a levantar; provisório −2% por ponto, até −50%) | 25 |
| Armazém Grande | +1% de capacidade do armazém | 25 |

---

## 7. Províncias, prédios e índices

### 7.1 Prédios

| Prédio | Índice | Efeito do índice |
|---|---|---|
| Escola | Educação | Reduz o tempo das habilidades |
| Base Militar | Militar | Aumenta o dano |
| Estrada | Desenvolvimento | Aumenta a renda das fábricas |
| Hospital | Saúde | Acelera a regeneração de HP |

**Custo base** (TRM aparece como "NTE" na wiki):

| Prédio | Dinheiro | Recursos |
|---|---|---|
| Escola | R$ 100.000 | 440 ouro, 400 couro, 300 TRM |
| Base Militar | R$ 120.000 | 400 TRM, 400 petróleo, 300 couro |
| Estrada | R$ 100.000 | 500 couro, 400 petróleo, 400 TRM |
| Hospital | R$ 110.000 | 440 ouro, 500 TRM, 300 petróleo |

- **Preço:** o N-ésimo prédio do tipo na província custa `base × (1 + 0,1 × ⌊(N−1) ÷ 25⌋)`: ×1,0 do 1º ao 25º, ×1,1 do 26º ao 50º, e assim por diante. Ex.: a 101ª escola custa R$ 140 mil, 616 ouro, 560 couro e 420 TRM.
- **Quem paga:** o **tesouro da província**, abastecido pelos impostos da província e por doações de jogadores. Quem constrói não gasta do próprio bolso. Prédio não tem manutenção.
- **Quem constrói:** governador da província, chefe de Estado ou Ministro de Urbanismo, só em províncias do próprio país. Até 100 prédios por ação; sem limite por província. **Provisório até a política (Etapa A2):** qualquer cidadão do país dono constrói.
- **Tempo de construção:** a levantar (não aparece sem acesso de governador ou ministro). **Provisório:** instantâneo.

**Índice (0 a 10+):** ranking mundial das províncias pela quantidade de prédios do tipo, contando só as que têm pelo menos um. O 1º lugar fica com **10+**; os 10% seguintes com 10, os próximos 10% com 9, e assim até 1. Província sem prédio do tipo fica com 0. No empate, todas ficam com o rank pior (ex.: com 200 províncias com hospital, o 1º leva 10+, do 2º ao 21º 10, do 22º ao 41º 9).

- No código, o índice é calculado na leitura: um prédio novo muda os índices na hora. Quando o original recalcula: a levantar.
- **Mundo pequeno:** com 24 províncias, cada faixa de 10% tem ~2,4 províncias, e os índices pulam mais que no original. O clone mantém a fórmula; `buildings.indexMinBandSize` (0 = desligado) permite um mínimo de províncias por faixa (ex.: 3) se for preciso suavizar no teste.

**Efeitos:**

| Índice | Efeito por ponto | Com 10+ |
|---|---|---|
| Educação | −2% no tempo de habilidade (carreira acadêmica); teto de −90% | −30% |
| Militar | +2% de dano, multiplicando por cima dos outros bônus | +30% |
| Desenvolvimento | +3% no lucro das fábricas de diamante e +2% nas de recurso, sobre a renda líquida (depois dos impostos) | +40% e +30% |
| Saúde | HP a cada 6 minutos: 0–3 → 3; 4–6 → 4; 7–9 → 5; 10 → 6 | 7 |

- No código já valem Educação, Desenvolvimento (na fábrica da província) e Saúde (na província onde o jogador está). Militar entra com a guerra. Os impostos ainda não existem, então o Desenvolvimento vale sobre a renda inteira.

### 7.2 Governador

- Cada província tem um governador, que constrói com o tesouro da província e define o imposto dela dentro do limite da lei. Como ele é escolhido: a levantar.

---

## 8. Política

### 8.1 Países e formas de governo

- Formas: república, república parlamentarista, monarquia constitucional e ditadura (sem eleições).
- Trocar a forma de governo é uma lei; virar ditadura exige 80% do parlamento.
- Como um país novo é governado até a primeira eleição no mundo de teste: a definir na Etapa A2 (o original não começa do zero).

### 8.2 Partidos

- Fundação a partir do **nível 20**. Cinco cargos, tesouro próprio e salários pagos pelo tesouro do partido.
- Quatro prédios de partido: XP, dano (QG), viagem e jornal.

### 8.3 Felicidade

- **País:** 100 − (impostos × 0,2) − 20 por guerra em que ataca − 10 por guerra em que defende. Abaixo de 50%, abre rebelião.
- **Província:** 100 − (impostos da província × 0,5). Abaixo de 70, ou com os índices somando menos de 15, abre independência.

### 8.4 Eleições

- Votação de 24 horas a cada ~8 dias. Candidatura só por partido. Voto a partir do **nível 15**.
- Parlamento de **50 a 200 cadeiras**, distribuídas pelo **método Hamilton** entre membros **nível 20+** das listas.

### 8.5 Parlamento e leis

- Mais de 20 tipos de lei: impostos, orçamento, fronteiras, censura, transferência de território, forma de governo, guerra, paz, cessar-fogo, aliança, entre outras. Lista completa a levantar.
- Maioria simples na maioria das leis; 70% para independência; 80% para ditadura.

### 8.6 Gabinete

Oito cargos com poderes próprios. Levantados: Defesa (declara guerra), Economia (define impostos), Interior (aprova cidadania). Os demais: a levantar.

### 8.7 Transferência de província por lei

- 24 horas de votação no país que entrega + 1 hora de aprovação no que recebe. Nada é destruído.

### 8.8 Fronteiras

- Fronteiras fechadas custam ao país uma taxa por província que **sobe conforme mais países fecham**.

---

## 9. Militar e guerra

### 9.1 Unidades

| Unidade | Poder |
|---|---|
| Infantaria | 1 |
| Tanque | 2 |
| Navio (só no litoral) | 3 |
| Caça | 4 |
| Míssil | 5 |

- Liberadas pelo nível do Quartel; custam dinheiro e recursos. Custos e níveis de liberação: a levantar no quartel.
- Referência: míssil ~R$ 41 mil por ponto de poder, caça ~R$ 18 mil. O míssil só compensa porque a capacidade do quartel é limitada.
- Capacidade do quartel: +1 por nível de Quartel; base a levantar.

### 9.2 Dano

```text
dano = poder bruto × (1 + bônus aditivos) × (1 + índice militar) × (1 + classe) × (1 + QG do partido)
```

### 9.3 Conquista

- Exige lei de Autorização de Guerra. A província atacante precisa fazer fronteira com o alvo.
- 30 minutos de preparação e **24 horas de luta**. Vence quem somar mais poder.
- Quem conquista leva a província e o tesouro dela. Metade dos prédios (arredondada para baixo) é destruída ao acaso e o resto passa ao conquistador, que também saqueia 30% do valor dos prédios: o dinheiro vai ao tesouro do país dele e os recursos ao depósito do país. Prédios sobrevivem a uma guerra de independência.
- **Zona de guerra:** para lutar, o jogador precisa estar na província do lado escolhido, com atalho para viajar até lá.

### 9.4 Formas de lutar

- **Guerra automática:** contribuição automática periódica numa guerra ativa, que dá XP (ex.: +597 XP a cada ~10 min).
- **Operações militares:** o jogador entra e causa dano automático a cada hora por 24 horas.
- **Guerras de evento:** temáticas, com XP multiplicado e prêmio (ex.: 3x XP).

### 9.5 Rebelião

- Abre quando a felicidade do país cai abaixo de 50%; aparece na tela de guerras. O rebelde mais forte vira chefe de Estado.

### 9.6 Independência

- 3 assinaturas de jogadores **nível 20+** presentes na província, **250 diamantes** cada.
- O dano cai com a distância (até −70%).
- Só pode declarar independência a província cujos quatro índices somam menos de 15.

### 9.7 Paz e cessar-fogo

- Por lei. Detalhes a levantar.

---

## 10. Imprensa

- Artigo pessoal a cada 60 minutos (até 30 com a passiva Propaganda), de 10 a 5.000 caracteres, em 16 idiomas.
- Voto vale de 1 a 10 pontos conforme o nível de quem vota; a nota vira reputação do autor.
- Todo dia o artigo com mais pontos em cada idioma ganha diamantes.
- Jornais com dono, editores e repórteres, assinantes, anúncios pagos e selo de censura.

---

## 11. Viagem

- O jogador está sempre numa província e trabalha onde está.
- A viagem segue a menor rota pelas fronteiras. Custo e tempo: a levantar (provisório no código: R$ 200 e 10 minutos por fronteira).
- A passiva Voo Rápido reduz o tempo de viagem.

---

## 12. Comunicação

- Chat do país no painel inicial, com regras, moderadores e denúncia por mensagem.
- Anúncio fixo do chefe de Estado.
- Últimas notícias mundiais: guerras declaradas, alianças, cessar-fogo.
- Mensagens privadas e chat de guerra dentro de cada guerra.

---

## 13. Retenção e monetização

- **Missões diárias:** trabalhar 1, 3 e 5 vezes, entrar numa guerra, curtir 5 autores. Pagam dinheiro, XP e diamantes. Caixa de suprimentos grátis; histórico de XP das últimas 24 horas.
- **Itens militares temporários** (1 a 30 dias, a maioria 1 a 3), que somam tempo se forem do mesmo tipo.
- **Baú de comando:** 1.500 diamantes; itens 80% épicos e 20% lendários.
- **Premium:** trabalho automático por 24 horas, upgrade automático e 25% de desconto em habilidades.
- No protótipo não há pagamento real; diamantes e premium são concedidos para teste.

---

## 14. Regras de integridade

- Proibido bot, script ou automação de ações, com suspensão ou banimento.
- Limite de ações por minuto por conta.

---

## 15. Glossário

| Termo | Significado |
|---|---|
| Mundo | Instância do jogo. Na Fase A, há um só e ele não acaba. |
| País | Unidade política governada por jogadores; dono de províncias e tesouro. |
| Província | Menor unidade do mapa; tem dono, governador, prédios, índices e cotas. |
| Cidadania | País ao qual o jogador pertence politicamente. |
| Localização | Província onde o jogador está fisicamente. |
| Virada do dia | Processamento diário do mundo: cotas, índices, prêmios. |
| A levantar | Número do Diplomacia ainda não medido; não se implementa com valor inventado. |
| Provisório | Valor usado no código até o número real ser levantado. |
| Portão | Teste que fecha uma etapa de desenvolvimento. |

---

## 16. Orientações para a equipe e ferramentas de IA

- Este documento manda nas regras. Se o código divergir, abra uma issue antes de mudar qualquer um dos dois.
- Números vivem em `game-rules.json`; não os espalhe pelo código.
- Na Fase A, não invente número nem regra: o que não foi levantado fica marcado e é medido no jogo.
- Melhorias só entram na Fase B, uma de cada vez, ligadas por configuração.
- Não reintroduza eras, movimento de tropas ou logística de comida.
