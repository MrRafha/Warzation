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
| 06/12/2026 | Política levantada na wiki do Diplomacia (seção 8). Governador é nomeado, não eleito. No mundo de teste, a primeira eleição abre na criação do mundo. |
| 06/12/2026 | Prédios levantados na wiki do Diplomacia: custo, preço por faixa, índice por ranking e efeitos. Quem paga é o **tesouro da província**, não o do país. |
| 09/12/2026 | **Primeiro trabalho do jogador novo** (desvio da Fase A, com produção no ar): cada província ganha uma **fábrica do Estado** (seção 5.2) e a transferência de dinheiro libera no **nível 5**, não no 20. Saldo inicial e preço das fábricas não mudam. A fábrica com sócios ("vaquinha") ficou de molho. |
| 09/12/2026 | **Nome e foto do jogador:** trocar o nome custa **250 diamantes** (de graça na tela de boas-vindas, antes da classe) e precisa ser único; a foto (JPG, PNG ou WEBP até 5 MB, reduzida no navegador para 256×256) troca **no máximo a cada 2 dias**. Vale para a conta, em todos os mundos. Valores em `profile` no `game-rules.json`. |
| 09/12/2026 | **Fábrica com experiência, nome e ícone:** a fábrica ganha **metade do XP** de cada turno trabalhado nela (o do dono conta). Subir do nível N para N+1 pede **100 × N de XP** além dos diamantes. A fábrica vai a **leilão a partir do nível 50** (era 100). Ao construir, o **nome é obrigatório** (3 a 40 letras); o **ícone é opcional** (arquivo até 2 MB, reduzido a 128×128 no navegador); as fábricas antigas ganham o nome automático. Valores em `factoryGrowth`. |
| 09/12/2026 | **Admin:** dá e tira diamantes e põe um jogador como **chefe de Estado** do país dele ou **governador** de uma província desse país. Quem estava no cargo sai na hora e as eleições seguem no calendário. Só vale para cidadão ativo, e fica no histórico (`ADMIN_DIAMONDS`, `ADMIN_OFFICE`). |
| 09/12/2026 | **Renda própria da província:** toda noite cada província põe no tesouro **10 unidades de cada recurso por 1% de bônus da região** (couro +13% → 130 de couro; o diamante fica de fora). Ganha também **10% de cada venda no mercado** feita por quem está nela: é dinheiro novo e o vendedor continua recebendo 100%. Os impostos seguem para o tesouro do país. Valores em `provinceIncome`. |
| 09/12/2026 | **Termos e regras** em `/termos` (página aberta, sem login): idade mínima de **16 anos**, **uma conta por pessoa**, proibido comércio com dinheiro real, exploração de falhas e automação, além das regras de conduta, das punições e da privacidade (LGPD). Contato: contact@warzation.app. Criar conta exige aceitar; o servidor guarda `terms_accepted_at` e `terms_version` (V61). Mudou o texto: atualize `TERMS_VERSION` no `AuthService` e no `TermsPage`. |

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

- Como no Diplomacia (página Başlangıç Bölgesi): o jogador não escolhe mundo nem país. Ele começa na província de menos jogadores do mundo aberto, com a cidadania do dono dela, e escolhe a classe logo ao entrar. Só o admin abre mundo (Docs/06, E1 a E3).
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
| XP por turno de trabalho | (50 + nível da fábrica × 5) × 0,3, arredondado (Seviye Sistemi; com a fábrica nível 3 dá 20), mais os bônus de XP |
| Curva de XP por nível | 250 do 1 para o 2; ×1,085 por nível até o 80, ×1,30 do 81 ao 90 e ×1,40 do 91 em diante. Arredondado para baixo: até o 80, piso(250 × 1,085^(n−1)); depois, piso do custo anterior × multiplicador. Bate com a tabela da wiki (nível 10: 3.184; 50: 157.203; 100: 160.001.266) |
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
- Cada turno rende dinheiro e 20 diamantes (fábrica de diamante) ou recurso (as outras), conforme a fábrica, e XP conforme o nível da fábrica (seção 4.2).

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
- O código (`Production.diamondTurn`) reproduz o caso real no real. O Édito ainda não existe e entra como zero; o bônus da região vem do cenário; a classe entra por último, sobre a parte de quem trabalha (seção 5.6).
- **Bônus da região no mapa próprio:** o Nordeste do Warzation não tem os valores do Diplomacia; cada província recebe o seu (3% a 20% por tipo de fábrica) pela vocação econômica real da região: PIB e rebanho do IBGE, campos de petróleo e minas reais. Método, valores e fontes em `Backend/data/scenarios/nordeste-teste/BONUS_DA_REGIAO.md`. Nas fábricas de recurso, o bônus multiplica a produção antes da cota (ordem exata a levantar).

**Fórmulas provisórias do turno** (no código até os valores reais serem levantados; ficam em `economy` no `game-rules.json`):

| Regra | Provisório | De onde veio |
|---|---|---|
| Produção de recurso | 10 × nível da fábrica × (1 + Cientista × 0,5%) | Sem dado; a levantar (a Burocracia dá +10% e o Desenvolvimento +2% por ponto) |
| Cota diária por recurso e província | 1.700, igual em todas | Exemplo de Buenos Aires |
| Armazém, por recurso | (8.000 + nível × 2.000) × (1 + Cientista × 0,5% + Armazém Grande × 1%) | Página Pazar |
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

- **Fábrica do Estado** (decisão do usuário em 09/12/2026, não existe no Diplomacia): o jogador novo começa com R$ 5.000, a fábrica mais barata custa R$ 10.000 e num mundo vazio não havia onde trabalhar.
  - Uma por província, criada com o mundo (e, ao subir o servidor, nos mundos que ainda não têm). Tipo: o de **maior bônus da região** da província; no empate, diamante e depois a ordem couro, TRM, petróleo, ouro.
  - Sem dono, nível 1, **sem limite de vagas**. Ninguém muda o salário, mexe no caixa, sobe o nível ou leiloa.
  - Quem trabalha fica com **75%** do turno; os **25%** vão para o tesouro do país dono da província. Assim a fábrica do Estado rende menos que a de um jogador e não vira emprego para sempre.
  - **De diamante:** o dinheiro da fórmula normal (sem imposto do país, que já leva os 25%) e **sem os 20 diamantes**.
  - **De recurso:** produz como as outras e gasta a cota da província, mas o Estado compra tudo na hora por **R$ 120 a unidade** (provisório). O jogador recebe em dinheiro, nada vai para o armazém, e não há diamantes.
  - A classe Burocracia vale sobre a parte de quem trabalha. Valores em `stateFactories` no `game-rules.json`.
- O uso de cada recurso (unidades, prédios) é a levantar.
- Subir o nível da fábrica custa diamantes (nível 2 → 3: 20 diamantes; curva a levantar).
- Cada nível tem um número de vagas de trabalhador (ex.: 5 vagas no nível 2; curva a levantar).
- **Armazém pessoal** com capacidade (ex.: 133.650 com Cientista 93). Fórmula da página Pazar: por recurso, (8.000 + nível × 2.000) × (1 + Cientista × 0,5% + Grande Depósito × 1%); o código usa essa fórmula desde a parte 5b.
- **Cota diária por recurso em cada província**, dividida entre todos que trabalham nela (ex.: Buenos Aires 1.700). Acabou, ninguém produz aquele recurso ali até a meia-noite. Valor por província a levantar.

### 5.3 Impostos

- O imposto incide sobre a produção de recursos, por recurso, de 0% a 100%, e vai para o tesouro do país (lei de Imposto, seção 8.5; o Ministro da Economia também ajusta direto). A província tem a sua taxa, ajustada pela Economia. Ambos afetam a felicidade (ver 8.3). Taxa padrão: a levantar.
- A habilidade passiva Especialista em Impostos reduz o imposto pago.

### 5.4 Mercado

Regras da página Pazar, lida em 07/12/2026.

- **O que se negocia:** couro, ouro, petróleo e TRM, por dinheiro do jogo. Diamante não; diamante vai a leilão (seção 5.5).
- **Anunciar:** um anúncio aberto por recurso (no máximo 4); 10 minutos de espera depois do último anúncio do mesmo recurso; 1 a 40.000 unidades; preço unitário de 1 a 1.000.000. O recurso sai do armazém na hora; o dinheiro entra a cada venda.
- **Comprar:** do anúncio escolhido, a quantidade que quiser (compra parcial), até o que resta e o que cabe no armazém. Não se compra o próprio anúncio.
- **Cancelar:** o resto volta ao armazém, e só se couber.
- **Sem taxa nem imposto.**
- **Lista:** do mais barato ao mais caro, com filtro por recurso.
- **Gráfico** (1 dia ou 1 semana, um registro a cada 2 horas):
  - Preço: média ponderada pela quantidade dos 10 anúncios mais baratos naquele instante.
  - Média das vendas do intervalo, volume e número de vendas.
- **Acesso:** quem tem país ou está em região independente.
- **A wiki não diz:** prazo do anúncio (no Warzation ele fica aberto até vender ou ser cancelado) e o que vem antes no mesmo preço (no Warzation, o mais antigo).
- **Decisões do Warzation na parte 4a (provisórias):**
  - O armazém é por recurso desde a parte 5b da A5: (8.000 + nível × 2.000) × (1 + Cientista × 0,5% + Grande Depósito × 1%). Comprar, cancelar um anúncio e trabalhar checam só o espaço do recurso em questão.
  - O vendedor recebe mesmo fora do mundo.
  - O histórico mostra uma tabela das últimas 24 horas, sem desenho de gráfico.
- **Embargo** (regra passada pelo usuário em 07/12/2026): só o Presidente ou o Ministro das Relações Exteriores impõem, na aba de diplomacia da página do país. Os cidadãos do país embargado não compram os anúncios do Mercado feitos por cidadãos do país que impôs: na prática, corta a exportação de recursos para eles. Só quem impôs tira. Não se embarga aliado: antes é preciso cancelar a aliança.
- **Decisões do Warzation na parte 4b (provisórias):**
  - O embargo é ação direta, sem lei.
  - Vale pela cidadania atual do vendedor e do comprador.
  - O preço exibido no mercado continua contando os anúncios embargados.
  - Some quando um dos dois países acaba.
  - A regra de aliança entra quando houver aliança.
- Outras pressões entre países: fronteira fechada e vistos (seção 8, parte 6e); cancelar aliança (qualquer lado, quando quiser); mensagem diplomática (ultimatos e avisos, sem efeito mecânico); guerra, o extremo, com autorização votada no parlamento.

### 5.5 Economia avançada

- **Leilão de diamantes** (página Pazar; tamanho do lote passado pelo usuário em 07/12/2026): o sistema abre um lote de **500 diamantes** a cada hora cheia, que dura 1 hora; dá lance quem tem nível 30+, a partir de R$ 1.000.000. O lance vencedor sai do jogo; o lance superado volta na hora.
- **Leilão de fábricas** (regras passadas pelo usuário em 07/12/2026):
  - **Fila:** o dono anuncia a fábrica, que precisa ter nível 100 ou mais. Todo dia às 15:00 UTC, as 2 primeiras da fila vão a leilão por 24 horas.
  - **Lances:** em diamantes, só de quem tem nível 60 ou mais. O lance fica bloqueado, e quem é superado recebe os diamantes de volta na hora.
  - **Prorrogação:** um lance nos últimos 5 minutos estende o leilão em 5 minutos.
  - **Venda:** o vendedor recebe o lance vencedor menos 5% de taxa. O cofre da fábrica e os trabalhadores vão junto com ela.
  - **Revenda:** a fábrica vendida só volta a leilão depois de 30 dias.
  - **Anunciar é irreversível:** depois de entrar na fila, o dono não tira a fábrica nem cancela o leilão. A tela avisa isso antes de confirmar.
  - **Superar:** cada lance precisa ser pelo menos 10% maior que o lance atual.
  - **Sem lance:** a fábrica volta ao dono.
  - **Lance mínimo:** nível da fábrica × 10 diamantes (provisório; ex.: nível 100 começa em 1.000).
- **Decisões do Warzation na parte 4e (provisórias):**
  - **Horários:** os leilões seguem o relógio (hora cheia e 15:00 UTC), sem a velocidade do mundo. Eles fecham no tique do servidor, a cada minuto, e também antes de cada leitura ou lance.
  - **Lote de diamantes:**
    - Superar é dar mais que o lance atual; a regra dos 10% vale só para fábricas.
    - Quem já tem o maior lance pode subir o próprio lance: o anterior volta e o novo fica preso.
  - **Fila de fábricas:**
    - Entra na abertura do dia só a fábrica anunciada antes das 15:00.
    - Se o servidor ficar parado vários dias, abre 2 fábricas uma vez só.
  - **Taxa do vendedor:** 5% arredondados para baixo.
  - **Fábrica na fila ou em leilão:** o dono ainda mexe no salário e no cofre. A trava fica para depois.
- **Transferência de dinheiro** (página Bağış & Para Transferi): de jogador a jogador, pelo perfil; nível 20+ no original (no Warzation, nível 5 desde 09/12/2026); de R$ 100 a R$ 1.000.000.000 por vez; na hora e sem volta; só dinheiro. O histórico mostra as últimas 48 horas. No Warzation (parte 4b), o envio fica na aba Perfil, com a lista de jogadores das mensagens, e só vai para quem está ativo no mundo. Doações ao tesouro do país ou da província (dinheiro e recursos) já existem (seção 7).
- Leilão de premium, bancos de jogadores e bolsa de diamantes (1.000 diamantes ≈ R$ 10,45 milhões; nível 30, conta com 30 dias): a wiki não tem página. A levantar.

---

### 5.6 Classes e éditos

- **Classe** do jogador (página Sınıf Sistemi da wiki, lida em 08/12/2026; o perfil chama de classe; o detalhamento do turno usa o nome do personagem, ex.: Escriba para Burocracia):

  | Classe (wiki) | Bônus da primeira escolha | Efeito permanente |
  |---|---|---|
  | Militar (Askeriye) | +50 em Técnicas de Guerra | +20% de dano, multiplicador no fim da conta, em toda guerra e dos dois lados |
  | Burocracia (Kalemiye) | +50 em Quartel | +20% no dinheiro da fábrica de diamante (os diamantes não mudam) e +10% na de recurso, por último; vale no trabalho manual e no automático |
  | Acadêmico (İlmiye) | +50 em Cientista e nível 5 para quem está abaixo | −10% no tempo das habilidades, depois dos outros redutores |
  | Rebelde (İsyancı) | nenhum | +30% de dano só do lado rebelde em revolta e independência; assina a declaração de independência por 125 diamantes em vez de 250 |

  - **Escolha:** no começo só Militar, Burocracia e Acadêmico; a Rebelde se libera depois da primeira classe. A wiki não fala de nível mínimo nem de custo.
  - **Troca:** em Configurações, cartão de classe. Depois de cada escolha, a primeira inclusive, a troca trava por 7 dias. A wiki não fala de custo. Os bônus iniciais não se repetem na troca e os +50 da primeira escolha ficam; o efeito permanente da classe nova vale na hora.
  - **Salário fixo com Burocracia:** o excedente da classe fica com a fábrica, não com quem trabalha.
  - **Decisões do Warzation na parte 5c1 (provisórias):** a escolha e a troca são grátis e ficam na aba Habilidades; o +10% da Burocracia na fábrica de recurso não gasta a cota da província; com porcentagem, a classe vale sobre a parte de quem trabalha (o dono que trabalha na própria fábrica recebe sobre o líquido inteiro).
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
- **Carreira acadêmica:** o jogador pede a carreira na página de uma província, e o Ministro da Educação ou o chefe de Estado do país dela aprova. Só um pedido ou carreira por vez, e dá para cancelar. Enquanto ativa, o tempo das habilidades cai pelo índice de Educação **da província da carreira**, esteja o jogador onde estiver (seção 7.1). Um pedido novo troca o anterior; a carreira em curso continua até a aprovação do novo.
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
- **Quem constrói:** governador da província, chefe de Estado ou Ministro de Urbanismo, só em províncias do próprio país. Até 100 prédios por ação; sem limite por província.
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

- Cada província tem um governador, que constrói com o tesouro da província. É nomeado pelo chefe de Estado ou pelo Ministro do Interior (seção 8.10) e recebe 40% do salário em diamantes da província (seção 8.9).

---

## 8. Política

Levantado na wiki do Diplomacia (páginas de partidos, eleições, parlamento, gabinete e formas de governo). Os números são os do original.

### 8.1 Países e formas de governo

| Forma | Quem governa | Chefe de Estado | Eleições |
|---|---|---|---|
| República | chefe de Estado eleito | o mesmo | presidencial + parlamentar |
| República parlamentarista | primeiro-ministro (líder do maior partido) | presidente simbólico eleito | presidencial + parlamentar |
| Monarquia constitucional | primeiro-ministro | monarca vitalício | só parlamentar |
| Ditadura | ditador | o mesmo | nenhuma |

- Estado novo nasce república. Trocar de forma é a lei **Forma de governo** (seção 8.5).
- Depois de entrar ou sair de uma forma: 7 dias sem trocar de novo e 72 horas sem transferir província, dinheiro ou recurso a outro país.
- **Primeiro governo no mundo de teste (decisão do Warzation, provisória):** o original não começa do zero. Ao criar o mundo, cada país é república sem chefe de Estado, e a primeira eleição segue o fluxo da saída da ditadura: candidaturas abertas na hora e votação 24 horas depois. Até lá, ninguém governa.
- Parlamentarismo, monarquia e ditadura entram depois da república, ainda na A2 (parte 6). Regras levantadas na wiki (páginas Yönetim Biçimleri, Parlamento e Kabine):

#### Primeiro-ministro (parlamentarismo e monarquia)

- Depois de cada eleição, o líder do partido com mais cadeiras vira primeiro-ministro. Empate: o partido mais votado; depois, o fundado antes.
- Se o líder não puder (é monarca ou presidente, não é cidadão, ou tem cargo em outro país), o cargo vai ao vice do partido; sem vice, ao membro ativo de maior nível; sem ninguém, ao partido seguinte.
- Ao trocar para parlamentarismo ou monarquia não há eleição nova: vale o último resultado do parlamento.
- O primeiro-ministro exerce os poderes do chefe de Estado da república, mas não veta e não passa o cargo. Só a moção de censura o troca.
- O gabinete não se dissolve nas eleições, mesmo se o primeiro-ministro mudar.

#### República parlamentarista

- O presidente é simbólico e eleito pelo povo em cada eleição. O candidato de cada partido é automático: o vice (sem vice, o membro de maior nível). O líder do partido e o primeiro-ministro não podem concorrer. Sem votos válidos, o atual continua.
- O presidente não monta gabinete, não é deputado e não vota no parlamento. Nomeia e demite o Ministro do Interior. Devolve leis (abaixo).

#### Monarquia constitucional

- O monarca é vitalício e vem da lei de troca de forma, que traz o candidato. Candidato a monarca (e a herdeiro e a primeiro-ministro por moção): cidadão ativo, nível 20+, conta com 14+ dias e sem cargo de chefia em outro país.
- Só há eleição parlamentar.
- **Prestígio dinástico (0 a 100):** a dinastia nova começa em 0. Toda noite: +2 se o monarca votou nas últimas 24 h, −3 se não votou; +1 com felicidade do país em 60%+, −2 abaixo de 40%; −5 por guerra perdida nas últimas 24 h (cessar-fogo não conta). Cada 10 pontos dão +1 de felicidade, até +10.
- **Herdeiros:** a lei Aprovação de herdeiro é proposta pelo monarca (maioria absoluta). Dois postos, o 2º só com o 1º. O primeiro-ministro não pode ser herdeiro e o candidato não vota na própria aprovação. O herdeiro aprovado deixa ministério e cadeira.
- **Regente:** monarca sem votar em nada por 48 h: o 1º herdeiro vira regente (devolve leis e nomeia primeiro-ministro interino com o cargo vago).
- **Sucessão:** 7 dias de inatividade, troca de cidadania ou conta excluída: o trono vai ao 1º herdeiro e o 2º sobe. Sem herdeiro, a monarquia acaba e o país volta a república. Não há abdicação voluntária.
- **Títulos:** até 3 duques, 5 condes e 10 barões, só honoríficos. Caem se o titular sai do país, se o monarca retira ou se a monarquia acaba.
- **Revolta:** com prestígio 50+, derruba só o governo; abaixo de 50, derruba a monarquia (volta a república, títulos removidos).
- Outros poderes: nomeia primeiro-ministro interino, visita uma província por 72 h (sem efeito), devolve leis.

- **Decisões do Warzation na parte 6b (provisórias, a conferir no original):** o monarca vota e propõe leis (a wiki conta o voto dele no prestígio); a coroação conta como voto para o prestígio e o regente; "7 dias sem participar" usa a última visita ao jogo; na volta à república (por lei ou sem herdeiro), o primeiro-ministro vira o chefe de Estado até a próxima eleição; a parte do monarca no salário cresce em linha reta de 10% (prestígio 0) a 20% (prestígio 100); os herdeiros também não podem ser primeiro-ministro; o primeiro-ministro interino fica até a próxima eleição ou moção de censura.

#### Ditadura

- **Declaração de ditadura:** proposta pelo chefe de Estado da república, com o Estado existindo há 14+ dias; maioria absoluta + 80%; 24 h; sem veto. Cai se o chefe de Estado mudar durante a votação. Quem propôs vira ditador.
- Ao passar: o parlamento é dissolvido (todas as cadeiras vagas), as outras leis em votação são rejeitadas (menos aprovações de transferência) e as eleições param.
- Durante: só o ditador propõe, menos os ministros na própria área (Defesa e Relações Exteriores: autorização de guerra; Economia: imposto e transferências). As leis do ditador passam na hora, menos transferência, independência e autorização de guerra. Só o ditador vota, menos Economia e Relações Exteriores nas suas leis. Sem decisão, a lei cai no prazo. O ditador não passa o cargo. Salários do Estado pela metade.
- **Declaração de república:** só o ditador propõe e passa na hora. A eleição começa na hora (candidaturas já, votação 24 h depois); o gabinete fica e o ditador segue no cargo até o resultado. A ditadura também cai por revolta ou guerra de independência.

- **Decisões do Warzation na parte 6c (provisórias, a conferir no original):** o Estado conta a idade desde a abertura do mundo; a eleição cancelada some com candidaturas e votos; na volta à república, o tamanho do parlamento é o que a última lei definiu e as cadeiras são distribuídas na primeira eleição; o ditador não propõe Forma de governo (da ditadura só se sai pela declaração).

- **Decisões do Warzation na parte 6d (provisórias, a conferir no original):** "o chefe do governo precisa votar" vale com voto sim ou não, e a maioria simples decide; a janela de 1 hora começa quando a aprovação abre de fato (o país que entrega fecha a lei quando alguém o consulta, ou quando o país que recebe é consultado); a lei aprovada no país que entrega conta como aprovada mesmo que a aprovação caia depois; na ditadura, a transferência espera o prazo e passa só com o sim do ditador, e o Ministro da Economia não propõe transferência de província; quem mora na província mantém a cidadania.

#### Troca de forma e devolução de lei

- Lei **Forma de governo** (24 h, sem veto nem devolução, uma por vez): república ↔ parlamentarismo com maioria absoluta; para monarquia, absoluta + 70% e o candidato a monarca na proposta; monarquia → república, absoluta. Da ditadura só se sai pela declaração de república; parlamentarismo e monarquia voltam à república antes de declarar ditadura.
- Não troca com eleição em votação nem com o país em guerra (inclusive guerra em preparação); voltar à república pode em guerra.
- **Devolução (parlamentarismo e monarquia, no lugar do veto):** o presidente, o monarca ou o regente devolve uma lei em votação uma vez. Os votos zeram, abre nova votação de 24 h e a lei precisa de 60% dos votos dados além da regra própria. Não se devolvem: transferência e aprovação de transferência, independência, nome e bandeira do Estado, forma de governo, moção de censura e aprovação de herdeiro. Depois de uma devolução, por 24 h as leis do mesmo tipo não passam na hora.
- **Decisões do Warzation na parte 6a (provisórias, a conferir no original):** ao voltar do parlamentarismo para a república, o presidente eleito volta a governar e o primeiro-ministro sai; o bônus de +5 de felicidade do parlamentarismo espera o sistema de felicidade; a moção de censura não tem a trava de "formação do governo depois da eleição", que a wiki não define; sem votos válidos na última eleição, a troca para parlamentarismo fica sem primeiro-ministro até a próxima; o presidente simbólico também não pode ser primeiro-ministro.
- **Moção de censura:** só no parlamentarismo e na monarquia, com o nome do novo primeiro-ministro (mesmas condições do candidato a monarca); maioria absoluta; sem veto nem devolução; não durante eleição em votação nem durante a formação do governo depois da eleição; várias podem estar abertas. Aprovada, troca só o primeiro-ministro.

### 8.2 Partidos

- **Fundar:** nível 20, cidadão de um país, fora de outro partido. **Grátis.** Nome de 3 a 50 caracteres, único. O partido nasce na província onde o fundador está (a **sede**) e pertence ao país dono da sede, não ao da cidadania do fundador.
- Opcionais: manifesto (até 500 caracteres), sigla (até 5, A–Z e 0–9), ideologia (11, sem efeito mecânico) e acesso aberto ou fechado.
- **Membros:** um partido por vez; não exige cidadania, mas só cidadão do país do partido ganha cadeira. Partido aberto: entra direto. Fechado: um pedido pendente por vez, aprovado pelo líder, vice ou secretário de organização.
- **Cargos (5 pessoas):** líder (tudo; candidato padrão a chefe de Estado), vice-líder (pedidos; expulsa membro sem cargo; pode ser o candidato se o líder escolher), porta-voz (manifesto; jornal do partido), 2 secretários de organização (pedidos). Só o líder nomeia e destitui; quem tem cargo pode renunciar.
- O líder não sai: passa a liderança (irreversível) ou dissolve o partido. Quem sai ou é expulso perde a cadeira no parlamento.
- **Inatividade de 14 dias:** o membro sai sozinho; o líder perde a liderança para o vice ativo, senão para o membro mais ativo; sem ninguém, o partido fecha.
- **Dissolução:** só o líder, irreversível. O caixa se divide igualmente entre quem tem pelo menos 3 dias de partido (regra exata dos expulsos recentes: a levantar).
- **Caixa:** doação de qualquer membro, mínimo R$ 1.000, irreversível. O líder saca, e todo movimento aparece no livro-caixa para os membros.
- **Salários:** o líder define o salário diário por cargo (vice, porta-voz, secretário, membro), até R$ 2.500.000 por pessoa, nunca para si mesmo; vale da meia-noite seguinte. Pago na virada do dia só a **membros de elite** (3+ dias de partido, nível 70+ e que entraram no jogo naquele dia). Caixa insuficiente: todos recebem a mesma proporção.
- **Diamantes do partido:** cada membro de elite gera 10 diamantes por noite: metade para o líder, metade dividida entre os cargos que são de elite (sem eles, tudo ao líder). Não saem do caixa.
- **Prédios** (nível máximo 5; só o líder; uma obra por vez; bônus só para membros com 3+ dias):

| Prédio | Efeito por nível |
|---|---|
| Sede de formação | +2% de XP |
| Quartel-general | +1,5% de dano em todas as guerras |
| Agência de viagens | −3% no tempo de viagem |
| Assessoria de imprensa | jornal do partido; o porta-voz publica 1 texto por dia por nível |

- Custo por nível (do caixa): R$ 5 mi / 15 mi / 35 mi / 75 mi / 150 mi. Tempo: 1 / 3 / 8 / 16 / 24 horas. Manutenção: toda noite, antes dos salários, 0,5% do total investido; em falta, bônus param, salários não saem, não se constrói e o jornal não publica, até uma doação cobrir a dívida.
- **No Warzation (parte 4b da A2):**
  - **"Entrou no jogo naquele dia":** abrir o jogo (o próprio estado do jogador) ou agir no mundo marca a última visita. É elite quem foi visto nas 24 horas antes da virada.
  - **Inatividade:** 14 dias sem ser visto, ou ter saído do mundo. O sucessor do líder é o vice ativo; sem vice, o membro visto por último (empate: o mais antigo no partido). O partido que fecha por inatividade divide o caixa como na dissolução.
  - **Salário:** pago na primeira virada depois de definido. Com caixa insuficiente, cada um recebe salário × caixa ÷ devido, arredondado para baixo; o que sobra fica no caixa.
  - **Diamantes:** metade (arredondada para baixo) para os cargos de elite em partes iguais; o líder fica com o resto.
  - **Prazos em dias de jogo:** os 3 dias de elite e os 14 de inatividade aceleram com `GAME_SPEED`.
- **No Warzation (parte 4c da A2):**
  - **Obra:** cada nível custa o valor da tabela, tirado do caixa na hora; o prédio sobe ao fim do tempo, aplicado na leitura e na virada do dia.
  - **Bônus em vigor:** Sede de formação (+2% de XP por nível, somado ao do Suprimento no turno de trabalho) e Agência de viagens (−3% por nível, aplicado depois do Voo Rápido). O Quartel-general entra com a guerra (A3) e a Assessoria de imprensa com os jornais (A4); os níveis já ficam guardados.
  - **Manutenção:** toda noite, antes dos salários; o que o caixa não cobre vira dívida. A doação paga a dívida antes de entrar no caixa.
  - **Mudar a sede para outro país:** as cadeiras do partido no país antigo somem até a eleição seguinte (decisão do Warzation; o original não diz se ficam vagas). "Durante votação" vale para a votação do país antigo e do novo.
- **Mudar a sede:** só o líder, fora de viagem, a cada 7 dias no mínimo. R$ 5 mi no mesmo país, R$ 25 mi para outro país. Prédios, caixa e membros vão junto; mudar de país perde as cadeiras e a candidatura no antigo. Não muda durante votação nem com dívida de manutenção. Se a sede trocar de dono, o partido vai junto.

### 8.3 Felicidade

- **País** (HALK HUZURU, página Savaş Mekaniği): 100 − (soma dos impostos do país × 0,2) − 20 por guerra em que ataca − 10 por guerra em que defende, de 0 a 100. Guerras em preparação contam; operações militares não; durante uma revolta o país conta como atacante e defensor (−30). Abaixo de 50%, abre revolta (seção 9.5). Aparece no cartão do país.
- Monarquia: +1 por 10 de prestígio da dinastia, até +10. E a felicidade mexe no prestígio: à noite, 60 ou mais dá +1; abaixo de 40 tira 2 (página Yönetim Biçimleri).
- **Província:** 100 − (impostos da província × 0,5). Abaixo de 70, ou com os índices somando menos de 15, abre independência (seção 9.6). A guerra de independência conta só como guerra de defesa para o país (−10).
- Parlamentarismo com o partido do primeiro-ministro acima da metade das cadeiras: +5 de felicidade do país.

### 8.4 Eleições

- **Calendário por país:** a votação dura **24 horas**; a próxima começa 7 dias depois do fim (ciclo de ~8 dias). As candidaturas aparecem 24 horas antes. Presidencial e parlamentar no mesmo dia. Ditadura não tem eleição.
- **Votar:** nível 15, no país da cidadania; 24 horas de espera após mudar de cidadania. Um voto por eleição, sem troca. **O voto não é secreto:** a lista de quem votou em quem é pública. Mudar de cidadania apaga o voto no país antigo.
- **Presidencial:** um candidato por partido, automático (o líder, ou o vice se o líder escolher; o vice precisa ser cidadão e sem cargo em outro país). A lista congela no início da votação. Vence o mais votado; empate por sorteio; sem votos válidos, o atual continua. Partido que perde o candidato ou sai do país durante a votação perde os votos.
- Novo chefe de Estado na república: **todos os ministérios ficam vagos**, mesmo se for a mesma pessoa.
- **Parlamentar:** voto no partido. Cadeiras pelo **método Hamilton** (maior resto); partido sem votos não ganha cadeira; não há cláusula de barreira. Empate de restos: a levantar (Warzation: o partido mais votado, depois o mais antigo).
- As cadeiras vão para membros **cidadãos de nível 20+**, por ordem de XP. Sem candidato qualificado, a cadeira fica vaga até alguém se qualificar.
- O parlamento antigo segue votando leis até o resultado sair.
- **No Warzation (parte 2 da A2):**
  - O calendário se resolve na leitura: votação vencida fecha no horário marcado, mesmo com o servidor desligado.
  - A lista congela na primeira consulta depois do início da votação, com os partidos fundados até esse início.
  - O candidato presidencial ainda é sempre o líder; a opção do vice entra com o gabinete.
  - O sorteio de empate é reproduzível: a mesma eleição sorteia sempre o mesmo vencedor.
- **Tamanho:** 50 cadeiras (20 numa república nascida de independência). A lei **Tamanho do parlamento** escolhe 50, 100, 150 ou 200, a partir da eleição seguinte.

### 8.5 Parlamento e leis

- **Quem propõe e vota:** deputados e membros do gabinete (ministro só no próprio país; ministro deputado vota uma vez). Voto sim ou não, sem troca.
- Deputado propõe no máximo 1 projeto por 24 horas; ministro sem limite diário. Cada um tem 1 projeto em votação por vez (exceto autorização de guerra); 1 projeto por tema ao mesmo tempo. Título até 100 caracteres, descrição até 1.000.
- Votação de **24 horas** (aprovação de transferência: 1 hora). Lei aprovada que não dá para aplicar fica "aprovada, não aplicada".
- **Regras de aprovação:**
  - **Maioria simples** (padrão): sim > não no fim do prazo; sem votos, rejeitada.
  - **Maioria absoluta:** sim > não **e** sim > metade de quem pode votar.
  - **Absoluta + 70%:** e sim ≥ 70% dos votos dados. **Absoluta + 80%:** e sim ≥ 80%.
  - **Maioria + voto do chefe de Estado:** aprovação de transferência no país que recebe.
- **Resolução imediata:** o voto de uma pessoa decide na hora. Autorização de guerra: chefe de Estado ou Relações Exteriores. Mudança de capital: chefe de Estado. Imposto, transferência de orçamento e de recurso: Economia. No parlamentarismo e na monarquia, o primeiro-ministro faz o papel do chefe de Estado.
- **Veto:** o chefe de Estado da república veta um projeto em votação (não a lei já aprovada). No parlamentarismo e na monarquia, em vez de veto, devolve uma vez: a votação reabre por 24 horas e exige 60% dos votos dados além da regra própria. Quem propôs pode retirar o projeto.

| Lei | Efeito | Aprovação | Imediata | Veto |
|---|---|---|---|---|
| Lei genérica | sem efeito automático | simples | — | sim |
| Autorização de guerra | guerra de uma província a uma vizinha (Etapa A3) | simples | chefe / Rel. Exteriores | sim |
| Imposto | taxa de imposto de um recurso ou de todos, **0% a 100%** | simples | Economia | sim |
| Orçamento | gasto simbólico, não tira dinheiro | simples | — | sim |
| Transferência de orçamento | dinheiro do tesouro a uma província ou país, até R$ 1 bi | simples | Economia | sim |
| Transferência de recurso | recurso do tesouro | simples | Economia | sim |
| Mudança de capital | capital para outra província do país | simples | chefe | sim |
| Ideologia do Estado | troca a ideologia | simples | — | sim |
| Tamanho do parlamento | 50, 100, 150 ou 200 | simples | — | sim |
| Nome do Estado | 3 a 50 caracteres, único | simples, 24h | — | não |
| Bandeira do Estado | troca a bandeira | simples, 24h | — | não |
| Política de fronteiras | abre ou fecha (seção 8.8) | simples | — | sim |
| Censura / liberdade de imprensa | sela ou libera os jornais do país (Etapa A4) | simples | — | sim |
| Transferência de província | entrega uma província (não a capital) | absoluta, 24h | — | não |
| Independência de província | província vira Estado (não a capital nem a última) | absoluta + 70%, 24h | — | não |
| Declaração de ditadura | dissolve o parlamento; Estado com 14+ dias | absoluta + 80%, 24h | — | — |
| Declaração de república | sai da ditadura; só o ditador propõe | passa na hora | — | — |
| Forma de governo | república ou parlamentarismo (absoluta); monarquia (absoluta + 70%) | 24h | — | não |
| Moção de censura | troca o primeiro-ministro (parlamentarismo e monarquia) | absoluta | — | não |
| Aprovação de herdeiro | herdeiro do monarca, proposto pelo sistema | absoluta | — | — |

- **Taxa padrão do imposto:** a levantar (**provisório:** 0%). O imposto é sobre a produção de recursos; não há imposto de renda separado (seção 5.3).
- **No Warzation (parte 3 da A2):**
  - **Tipos implementados:** lei genérica, imposto, orçamento, tamanho do parlamento e nome do Estado. Os demais entram com os seus sistemas.
  - **Imposto cobrado:** no turno das fábricas de diamante, sobre o bruto, e vai para o tesouro do país dono da província. O Especialista em Impostos de quem trabalha desconta 0,5 ponto percentual por ponto.
  - **Fábricas de recurso:** o imposto ainda não é cobrado, porque o país não tem tesouro de recursos.
  - **Resolução imediata:** o voto do Ministro da Economia decide o imposto na hora (parte 4). As demais entram com os seus tipos de lei.
  - **Quem vota:** deputados com cadeira e o chefe de Estado. Os votos de quem perdeu o direito antes do fim da votação são anulados.
  - **Um projeto por tema:** vale para todos os tipos, exceto lei genérica e orçamento (decisão do Warzation, a conferir).

### 8.6 Gabinete

O chefe de Estado e 7 ministros. Um jogador tem um cargo de gabinete por vez, em qualquer país. Ministros precisam ser cidadãos; o chefe nomeia, demite e troca a qualquer hora; o ministro pode renunciar. Ministro destituído perde os votos nos projetos abertos.

| Cargo | Poderes |
|---|---|
| Chefe de Estado | nomeia ministros e governadores; veta; declara guerra; diplomacia; cidadania; anúncio; taxas; constrói em todas as províncias; aprova carreira acadêmica |
| Defesa | +20% de dano nas guerras do próprio país; declara guerra |
| Interior | anúncio do país (500 caracteres); 1 mensagem de Estado por dia (200); cidadania; nomeia e demite governadores |
| Relações Exteriores | declara guerra; alianças, embargos, cessar-fogo, mensagens diplomáticas; vistos |
| Economia | define as taxas de imposto direto e as das províncias; resolve imposto e transferências |
| Inteligência | dossiê de jogadores (vistos de 7 dias e cidadania); avisos de guerra |
| Urbanismo | constrói em todas as províncias |
| Educação | aprova a carreira acadêmica |

- Na república, o chefe pode passar o cargo a outro cidadão, mas não deixá-lo vago.
- **No Warzation (parte 4 da A2):**
  - **Já valem:** nomear e demitir ministros, renúncia, passar a chefia, nomear governadores e aprovar a carreira acadêmica.
  - **Em leis:** ministros propõem e votam (sem limite diário), e a Economia resolve o imposto na hora.
  - **Em construção:** constroem o governador, o chefe de Estado e o Urbanismo.
  - **Quem vira chefe de Estado:** deixa o ministério que ocupava.
  - **Outros poderes:** entram com os seus sistemas (guerra, diplomacia, cidadania, anúncios e dossiê).

### 8.7 Transferência de província por lei

- 24 horas de votação no país que entrega + 1 hora de aprovação no que recebe, com voto do chefe de Estado. Exige 2+ províncias e não vale para província sob ataque. Nada é destruído.
- Detalhes (página Bölgenin El Değiştirmesi): no país que entrega, maioria absoluta, sem veto nem devolução. A aprovação no que recebe é maioria simples em 1 hora, e o chefe de Estado (ou primeiro-ministro) dele precisa votar. A capital não se transfere; um processo por província por vez; 72 h de trava depois de trocar de forma.
- Ao concluir, passam ao novo país a província, os prédios, o tesouro, as fábricas e os partidos com sede ali. O governador é destituído.
- **Independência por lei:** 24 h, absoluta + 70%, sem veto nem devolução; não vale para a última província nem para província sob ataque. Aprovada, a província fica independente com 5 dias de paz, os prédios ficam, o governador sai e a eleição de fundação começa 72 h depois (24 h; votam os cidadãos da província; candidatos são os líderes dos partidos com sede ali). O vencedor cria "<Nome da província> (Provisório)", com a província de capital e o tesouro dela. Sem votos válidos, adia 3 dias.
- Guerra de independência e conquista de província independente entram com a guerra (Etapa A3).
- **Decisões do Warzation na parte 6d2 (provisórias, a conferir no original):** aprovada a lei, a província já vira um país sem governo, chamado "<Província> (Independente)", com ela de capital (ninguém entra nele até a fundação; nele não há leis, eleição nem salário). Votam na eleição de fundação os jogadores que estão na província, de qualquer cidadania; o voto não muda; empate vai para o partido mais antigo. Vencida a eleição, o país vira "<Província> (Provisório)", república com 20 cadeiras, o vencedor é chefe de Estado, e ele e quem votou trocam de cidadania, deixando cargos no país antigo. A primeira eleição regular conta da fundação. Os 5 dias de paz e "província sob ataque" entram com a guerra.

### 8.8 Fronteiras

- Abertas: estrangeiros viajam sem visto. Fechadas: precisam de visto aprovado. Fechadas custam toda noite uma taxa por província, tirada do tesouro, que **sobe conforme mais países fecham** (valor: a levantar); sem saldo, as fronteiras abrem sozinhas.
- O chefe de Estado e o Ministro das Relações Exteriores respondem aos pedidos de visto (página Kabine). **A levantar:** a taxa por província e a fórmula com o número de países fechados. A wiki remete à página do Estado, que não foi achada.
- **Visto (página Travel, levantado pelo usuário):** não tem prazo. Cai por revogação (Ministro das Relações Exteriores ou presidente, quando quiser) ou quando o jogador ganha o 4º visto aprovado: são no máximo 3 ao mesmo tempo, e o mais antigo cai. Só é exigido com as fronteiras fechadas; depois de entrar no país, o jogador circula livre entre as províncias dele.
- **Decisões do Warzation na parte 6e (provisórias, a conferir no original):** a taxa noturna é R$ 500 por província vezes o número de países fechados no mundo, paga por cada província do próprio tesouro; se alguma não tem saldo, ninguém paga e as fronteiras abrem. Decide o visto quem exerce os poderes do chefe de Estado (o primeiro-ministro no parlamentarismo e na monarquia) ou o Ministro das Relações Exteriores. A rota inteira conta: atravessar um país fechado também exige visto. Recusado, revogado ou derrubado, o jogador pode pedir de novo.

### 8.9 Salário do Estado em diamantes

- Toda noite. Cada província vale uma base fixa mais o bônus dos quatro índices (valores: a levantar; **provisório:** 50 diamantes + 5 por ponto de índice, o 10+ contando 10); o país vale a soma das províncias.
- Governador: 40% da própria província. Chefe de Estado (república): 35% do país. Gabinete: 25% do país, dividido entre os cargos ocupados. Parlamentarismo: primeiro-ministro 25% e presidente 10%. Monarquia: o monarca leva de 10% a 20% conforme o prestígio, e o resto dos 35% vai ao primeiro-ministro (a escala entre 10 e 20: a levantar). Ditadura: tudo pela metade (e por 7 dias depois de voltar à república). Cargo vago não recebe.
- **No Warzation (parte 4b da A2):** só a república paga por enquanto; as outras formas entram na parte 6. Cada parte é arredondada para baixo, e quem saiu do mundo não recebe.

### 8.10 Governador

- Nomeado e demitido pelo chefe de Estado ou pelo Ministro do Interior. Não há eleição de governador.

---

## 9. Militar e guerra

### 9.1 Unidades

Páginas Birimler & Silahlar e Kışla da wiki (custo por unidade; NTE = TRM, Deri = couro, Altın = ouro):

| Unidade | Poder | Dinheiro | Recursos | Quartel |
|---|---|---|---|---|
| Infantaria | 1 | 5.250 | 122 couro + 61 ouro | 1 |
| Tanque | 2 | 10.500 | 182 TRM + 122 petróleo | 5 |
| Navio de guerra | 3 | 21.000 | 122 TRM + 122 ouro | 15 |
| Caça | 4 | 42.000 | 122 petróleo + 243 couro | 30 |
| Míssil balístico | 5 | 94.500 | 540 petróleo + 380 TRM + 60 ouro | 50 |

- O treino é na hora, no exército principal ou na reserva, pelo mesmo custo. Suprimento e Instrução reduz o custo em 0,05% por nível (dinheiro e recursos). Dispensar não devolve nada.
- Quem entra no mundo começa com 200 infantarias e 100 caças.
- **Capacidade:** o exército principal cabe 400 + nível do Quartel unidades (contadas por unidade, não por poder); a reserva, metade, arredondada para baixo. Acima da capacidade, nada some, mas não se treina mais. Mover entre o principal e a reserva é grátis, até a capacidade do destino.
- **Poder bruto:** soma de poder × quantidade só do exército principal (mínimo considerado 10; sem soldado nenhum, não se contribui). A reserva não luta, não sofre baixas e repõe na hora as baixas do mesmo tipo.
- **Decisões do Warzation na parte 3a (provisórias):** o custo com desconto é arredondado para cima; cada treino é de 1 a 100.000 unidades; a migration dá o exército inicial a quem já estava no mundo.

### 9.2 Dano

```text
dano = poder bruto × (1 + aditivos) × (1 + índice do exército da região) × (1 + classe) × (1 + nação) × (1 + QG de guerra do partido)
```

- **Aditivos** (somam entre si): +3% por nível acima do 1; Quartel +0,30% por nível; Técnicas de Guerra +0,5% por nível; arma do inventário (+25 a +200 pontos de Técnicas); Ministro da Defesa +20% nas guerras do próprio país; Academia de Artilharia +3% a +20% pela posição no ranking.
- **Multiplicativos:** índice do exército da região onde se luta × 2% (máx. 20%; 1º lugar mundial 10+ = 30%); classe (Militar +20% em toda guerra; Rebelde +30% só em revolta e independência, do lado rebelde); nação (+25% na região da própria nação; +30% em revolta e independência); QG de guerra do partido +1,5% por nível (máx. 7,5%); Premium +50% só em operação militar. Na guerra de independência, a distância tira de 10% a 70%, por último.
- Exemplo da wiki: nível 20, Quartel 50, Técnicas 100, poder bruto 300, classe Militar, índice 5: 300 × 2,22 × 1,10 × 1,20 ≈ 879 de dano.

### 9.3 Conquista

- Exige lei de Autorização de Guerra. A província atacante precisa fazer fronteira com o alvo.
- **A lei (página Savaş Mekaniği):** na república, no parlamentarismo e na monarquia, propõem deputados e gabinete; o sim do chefe de Estado (o primeiro-ministro no parlamentarismo e na monarquia) ou do Ministro das Relações Exteriores passa na hora, o não derruba na hora; senão, em 24 h passa com mais sim que não. Na ditadura, propõem o ditador e os ministros da Defesa e das Relações Exteriores; passa com o sim do ditador ou do Ministro das Relações Exteriores e cai sem voto deles. Não vale contra região independente nem em paz (a independência dá 5 dias de paz); uma guerra e uma proposta por alvo; se uma das regiões muda de dono durante a votação, a lei não tem efeito.
- 30 minutos de preparação e **24 horas de luta**. Vence quem somar mais poder. Empate na conquista: sem vencedor, vale como cessar-fogo.
- **Golpe:** escolhe-se o lado e envia-se o poder; cada hora dá um ataque grátis, e fora dele cada golpe custa 100 HP, sem espera. XP de guerra = dano ÷ 10, no mínimo 5. Depois de cada golpe, 9% de chance de perder 1% do exército principal (mínimo 1), sorteado pelo peso de cada tipo; a reserva repõe na hora o mesmo tipo.
- Se as províncias mudam de dono durante a guerra, ela segue com os novos donos; se o atacante passa a ser dono do alvo, fecha sem efeito.
- Caída a capital, a região restante com maior tesouro vira capital. Caída a última região, o país acaba: cidadãos passam ao vencedor, 50% do tesouro vai a ele e as outras guerras do país terminam.
- **Decisões do Warzation na parte 3b (provisórias):** o saque vai ao tesouro da província atacante, porque o tesouro do país não recebe dinheiro no Warzation; o valor dos prédios é a soma do preço de compra de cada um; a guerra que acaba é fechada quando alguém abre a lista de guerras, golpeia ou na virada do dia; nação, arma do inventário, Academia de Artilharia e Premium entram com esses sistemas (a classe entrou na parte 5c1).
- Quem conquista leva a província e o tesouro dela. Metade dos prédios (arredondada para baixo) é destruída ao acaso e o resto passa ao conquistador, que também saqueia 30% do valor dos prédios: o dinheiro vai ao tesouro do país dele e os recursos ao depósito do país. Prédios sobrevivem a uma guerra de independência.
- **Zona de guerra:** para lutar, o jogador precisa estar na província do lado escolhido, com atalho para viajar até lá.

### 9.4 Formas de lutar

- **Guerra automática** (página Savaş Mekaniği, lida em 07/12/2026): liga-se na tela da guerra, dura 24 horas, é grátis e não exige Premium; um automático por vez (ligar outro desliga o anterior). Dois modos:
  - **Normal:** usa o ataque grátis da hora e, com 100 HP ou mais, mais um golpe com HP por hora (no máximo 2 por hora); não usa pílulas; sem HP, espera.
  - **Foco total:** sem HP, completa com pílulas e golpeia, cerca de um golpe a cada 10 minutos (até 7 por hora com o grátis); sem pílulas, espera.
  - Na conquista, só se liga na província do lado escolhido e desliga ao sair dela; em viagem não há golpe. Fecha no fim das 24 h ou da guerra. Cada golpe dá XP (dano ÷ 10, mínimo 5) e sorteia baixas como o golpe à mão.
- **Operação militar:** sempre aberta em cada província, dura 7 dias e abre outra ao acabar; sem efeito no mapa, serve para ganhar XP. Entra quem é cidadão de um país e está na província, fora de viagem; por 24 horas, um golpe por hora com o ataque grátis, sem HP nem pílulas (sem golpe à mão nem foco total). Usar o grátis à mão em outra guerra adia o golpe da operação para o próximo grátis. Ligar automático em outra guerra ou sair da província tira da operação. Premium dá +50% de dano só aqui.
- **Decisões do Warzation na parte 3c (provisórias):** o automático normal confere a cada 30 minutos (o grátis numa vez, o de HP na outra), o foco total a cada 10; os golpes vencidos são dados quando o jogador age ou abre as guerras e, antes do fim da guerra, para todos que estavam no automático; o foco total completa o HP com as pílulas que faltam para 100 HP, sem a espera entre pílulas; a wiki não diz o nível mínimo nem se o +50% do Premium vale no automático.
- **Guerras de evento:** temáticas, com XP multiplicado e prêmio (ex.: 3x XP). A wiki não tem a página; regras passadas pelo dono do projeto em 08/12/2026, de um evento que ele jogou:
  - Dois lados competem para ver quem causa mais dano.
  - O jogador escolhe o lado e não troca até o fim.
  - Luta-se de qualquer lugar, sem efeito no mapa.
  - O XP dos golpes vem multiplicado.
  - O lado vencedor ganha dinheiro, repartido pela porcentagem do dano de cada jogador.
- **No Warzation (parte 5e):**
  - O admin abre o evento em `POST /api/v1/admin/worlds/{id}/event-wars` (cabeçalho `X-Admin-Token`, variável `ADMIN_TOKEN`; vazio desliga a rota) com nome, nomes dos dois lados, horas, multiplicador de XP e prêmio.
  - A guerra é uma linha de `wars` com kind `EVENTO`; os dados do evento ficam em `war_events`.
  - O golpe é o de sempre (grátis da hora ou HP) e o primeiro golpe fixa o lado. A tela pede confirmação antes.
  - No fim, vence o lado de mais dano e o prêmio é pago na hora.
- **Decisões do Warzation na parte 5e (provisórias):**
  - Padrões na seção `eventWars` das regras: 24 horas (máximo 168) e 3x XP (máximo 10x).
  - Golpes só à mão: o automático e a operação não entram no evento.
  - Sem índice militar de zona no dano, porque o evento não está no mapa. O resto da fórmula vale.
  - A divisão do prêmio arredonda para baixo, e o que sobra vai a quem causou mais dano.
  - No empate, o prêmio é repartido entre todos que lutaram, pela porcentagem do dano.
  - O prêmio sai do nada, como pagamento do evento, e não de um tesouro.
  - A guerra de evento não conta como vitória, derrota nem participação no perfil, mas conta para a missão diária de lutar.

### 9.5 Rebelião

Regras das páginas Savaş Mekaniği e Yönetim Biçimleri, lidas em 07/12/2026.

- **Abrir:** qualquer cidadão, com a felicidade do país abaixo de 50%. Uma revolta por país de cada vez; 3 dias de espera depois do fim de uma; não há revolta no país de uma região só que está em paz. Sem trégua. A wiki não cita nível mínimo nem custo.
- **Lados:** rebeldes contra o governo. Só cidadãos do país lutam, de qualquer lugar. A força de quem abre é o primeiro golpe dos rebeldes.
- **Tempo:** 5 minutos de preparação e 24 horas de luta.
- **Rebeldes vencem:** gabinete e parlamento esvaziados; todas as leis em votação caem; ditadura volta a república. O rebelde com mais dano, se não for chefe de Estado de outro país, vira chefe de Estado. No parlamentarismo e na monarquia a forma fica: ele vira primeiro-ministro, a eleição começa na hora e por 48 horas o país não declara guerra de conquista (defender pode). Na monarquia com prestígio abaixo de 50, a monarquia cai e vira república; com 50 ou mais, só o governo cai.
- **Governo vence ou empate:** nada muda.
- **Bônus:** classe Rebelde +30% (só do lado rebelde; parte 5c1) e nação +30% para os dois lados, pela capital (entra com esse sistema).
- **Decisões do Warzation na parte 3d1 (provisórias):** a eleição imediata e os 48 h sem guerra valem em todas as formas, não só no parlamentarismo e na monarquia, porque o parlamento fica vazio; a revolta usa a capital como zona para o índice do exército; o golpe de quem abre não gasta o ataque grátis nem HP; os impostos da felicidade são os cinco impostos por recurso do país.

### 9.6 Independência

Regras da página Savaş Mekaniği, lida em 07/12/2026.

- **Declaração** (BAĞIMSIZLIK BİLDİRGESİ): numa região de um Estado cujos quatro índices (Educação, Exército, Desenvolvimento, Saúde) somam menos de 15, **ou** cuja felicidade regional está abaixo de 70 (100 − soma dos impostos regionais × 0,5). Não vale em região em paz, alvo de guerra de conquista, ou com guerra de independência terminada nos últimos 3 dias.
- **Assinar:** estar na região, fora de viagem; nível 20+; conta com 14 dias ou mais; 250 diamantes (a classe Rebelde paga 125), sem devolução, salvo se a declaração cair porque o governo resolveu a razão dela; um lema de até 100 caracteres. Cidadania não é exigida.
- **Prazo:** a declaração fica aberta 48 horas. Com 3 assinaturas, a guerra começa. Cai se o prazo vencer, se o governo resolver a razão ou se a região trocar de dono.
- **Guerra:** 5 minutos de preparação e 24 horas de luta. Qualquer jogador do mundo luta, de qualquer lado e de qualquer lugar. O dano cai com a distância até a região, por último: mesma região 0; até 1.000 km −10%; 1.000–3.000 km −25%; 3.000–6.000 km −40%; 6.000–10.000 km −55%; mais longe ou posição desconhecida −70%.
- **Rebeldes vencem:** a região vira Estado independente com 5 dias de paz, sem perder prédios; a eleição de fundação começa 72 horas depois. Quem lutou pelos rebeldes vira cidadão da região (3 dias sem trocar de cidadania) e, se era de outro país, perde cargo no gabinete, cadeira no parlamento e candidaturas. Se o Estado que perdeu é ditadura, volta a república; se era a última região dele, acaba. Os 3 primeiros assinantes ganham 1.000 diamantes e o distintivo "İsyancı" quando a região funda o Estado, se ela ainda for dele.
- **Estado vence ou empate:** a região fica; 3 dias sem nova declaração nela. Sem trégua.
- **Decisões do Warzation na parte 3d2 (provisórias):** só vale a porta dos índices, porque o Warzation ainda não tem imposto regional (a felicidade regional seria sempre 100); a distância é em linha reta entre as cidades principais; a primeira assinatura abre a declaração; a assinatura vale no momento em que é feita; os diamantes voltam só quando os índices passam de 15; o distintivo e a trava de 3 dias na cidadania entram com esses sistemas (a classe Rebelde entrou na parte 5c1) (hoje não há troca de cidadania voluntária).

### 9.7 Paz e cessar-fogo

Regras da página Ateşkes, lida em 07/12/2026.

- **Cessar-fogo:** ação direta, não lei; não há lei no parlamento que encerre guerra, e ela não acaba por um lado só.
- **Onde:** só na guerra de conquista entre dois Estados, em luta (não na preparação). Não há cessar-fogo em revolta, independência ou operação militar.
- **Quem:** o chefe de Estado ou o Ministro das Relações Exteriores de um lado propõe; o do outro lado aceita ou recusa; quem propôs pode retirar. Uma proposta pendente por guerra; depois de recusa ou retirada, pode-se propor de novo. A proposta espera até a resposta, a retirada ou o fim da guerra. Se a província muda de dono e quem propôs deixa de ser parte, a proposta cai.
- **Aceito:** a guerra acaba na hora, sem vencedor ("cessar-fogo assinado"); a província fica com o dono, sem saque; os automáticos da guerra desligam. Nas estatísticas conta como empate. Guerra que termina com forças iguais também acaba em cessar-fogo.
- **Paz de região:** não se declara guerra contra ou a partir de região em paz, nem se abre independência nela. A região que conquista a independência tem 5 dias de paz.
- **A wiki não diz:** custo, intervalo entre propostas, se o cessar-fogo impede nova guerra entre os mesmos países, regras de aliança, mensagem diplomática e da tela de diplomacia. O embargo está na seção 5.4 (passado pelo usuário).
- **Decisões do Warzation na parte 3e (provisórias):** "chefe de Estado" é quem exerce os poderes dele (o primeiro-ministro no parlamentarismo e na monarquia); o cessar-fogo não bloqueia nova autorização de guerra; o chat da guerra (uma mensagem a cada 30 segundos, até 200 caracteres) fica para depois.

---

## 10. Imprensa

Regras da página Basın ve Gazeteler, lida em 07/12/2026.

- **Artigo pessoal:**
  - Título de 3 a 80 caracteres e texto de 10 a 5.000.
  - Um a cada 60 minutos, ou até 30 com a passiva Propaganda.
  - Idioma: um de 17 (lista do seletor do jogo, passada pelo usuário em 07/12/2026: turco, inglês, azeri, espanhol, árabe, indonésio, russo, português (BR), francês, italiano, alemão, coreano, híndi, japonês, malaio, romeno e polonês). A wiki fala em 16. Só 9 concorrem ao prêmio: turco, português, espanhol, árabe, indonésio, italiano, azeri, inglês e malaio.
  - O autor edita o próprio artigo.
- **Enquete:** pergunta de 5 a 200 caracteres, com 2 a 5 opções de até 100 caracteres cada. Pode ser aberta (mostra quem votou) ou fechada (só a contagem). Cada jogador vota uma vez, sem mudar, e a enquete não se edita nem se apaga.
- **Voto:**
  - Gostei ou não gostei, um por artigo, sem mudar, aberto por 48 horas depois da publicação.
  - Peso pelo nível de quem vota:

    | Nível | Peso |
    |---|---|
    | 1–4 | 1 |
    | 5–9 | 2 |
    | 10–14 | 3 |
    | 15–19 | 4 |
    | 20–29 | 5 |
    | 30–39 | 6 |
    | 40–49 | 8 |
    | 50+ | 10 |

  - A pontuação do artigo pessoal soma ou tira o mesmo valor da reputação do autor. Artigo de partido não mexe na reputação.
- **Comentários:** até 500 caracteres e 2 fotos; dá para responder e curtir, e a curtida não se desfaz. Há denúncia para moderação.
- **Prêmio diário** (à meia-noite):
  - Em cada idioma ativo, o artigo com a maior pontuação do dia ganha 250 diamantes; o primeiro de todos os idiomas ganha 500 no lugar.
  - Pede 100 caracteres ou mais e pontuação acima de zero.
  - No empate, ganha o publicado primeiro.
  - Artigos de partido e de contas oficiais não concorrem.
- **Jornal:**
  - Quem cria: nível 10+, por R$ 100.000, um jornal por jogador.
  - Nome de 3 a 40 caracteres e lema de até 100; idioma único ou geral.
  - A sede é a província onde o criador está, e não se cria em viagem.
- **Equipe do jornal:**

  | Cargo | Vagas | Pode |
  |---|---|---|
  | Dono | 1 | tudo |
  | Editor-chefe | 1 | escolher a manchete, retirar artigo e cuidar da equipe (menos o dono) |
  | Editor | 2 | escolher a manchete e escrever em nome do jornal |
  | Colunista | 2 | publicar coluna |
  | Repórter | 2 | publicar notícia |

  - O convite para a equipe vale 3 dias.
  - Cada membro, o dono incluído, publica 1 texto por dia; apagar um texto não devolve a vez.
- **Assinantes:** nível 10+; o aviso de edição nova chega no máximo a cada 3 horas por jornal.
- **Anúncio no jornal:**
  - O dono define o preço (mínimo R$ 10.000) e pode pausar.
  - O anúncio tem texto de até 200 caracteres, imagem e um link (perfil, partido, jornal ou fábrica), e dura 24 horas ou 3 dias.
  - No máximo 3 ativos por jornal; não se cancela. O pagamento vai para o caixa do jornal.
- **Salários do jornal:** o dono fixa um salário diário por cargo, pago do caixa à meia-noite nesta ordem: editor-chefe, editores, colunistas, repórteres e, por último, o dono. Se não houver dinheiro, quem sobrar não recebe e não fica dívida. O dono saca o resto.
- **Mudar a sede:** R$ 5.000.000 (R$ 1.000.000 se o jornal está selado), a cada 5 dias.
- **Censura de imprensa:**
  - Lei do país da sede. Sela o jornal, que não publica edição nova.
  - O selo sai se a sede for para outro país ou região independente, se a censura acabar ou se o jornal virar jornal oficial. Mudar de sede no mesmo país não adianta.
  - Ler, assinar e anunciar continuam.
- **Jornal oficial:** o chefe de Estado convida um jornal com sede no país, e o dono aceita. É um por Estado, a censura não o atinge, e ele perde o título se a sede sair do país.
- **Fechar o jornal:** sem volta, e não se fecha com anúncio ativo. Perde equipe, assinantes e título; os artigos ficam com os autores, e o caixa vai para o dono.
- **Imprensa do partido:** o porta-voz publica em nome do partido, com o prédio Assessoria de Imprensa. A cota vai de 1 a 5 por dia conforme o nível do prédio. O porta-voz precisa de 3 dias de filiação, e o prédio tem de estar com a manutenção em dia. Não usa a espera pessoal nem mexe na reputação.
- **Tarefa diária "Leitor de imprensa":** curtir 5 jornais diferentes (nível 10+).
- **A wiki não diz:** se o voto negativo vale o peso cheio (no Warzation vale), se o autor apaga o próprio artigo, e o custo do anúncio além do mínimo.
- **Decisões do Warzation na parte 4c (provisórias):**
  - **Prêmio:** sai na virada do dia do mundo, não à meia-noite da Turquia. Vale a pontuação daquele momento, para os artigos publicados no dia que acabou.
  - **Votos e comentários:** não se vota no próprio artigo nem se curte o próprio comentário.
  - **"Em alta":** os mais pontuados entre os que ainda recebem votos.
- **Decisões do Warzation na parte 4d1 (provisórias):**
  - **Equipe:** um jogador fica na equipe de um jornal por vez, e o dono também conta como membro.
  - **Cargos:** só o dono escolhe e tira o editor-chefe. O dono não sai do jornal; ele o fecha.
  - **Cota de textos:** "1 texto por dia" volta na virada do dia do mundo.
  - **Textos do jornal:** concorrem ao prêmio diário, mas não mexem na reputação.
  - **Retirar texto:** apaga o texto, com os votos e os comentários.
  - **O jornal fechado:** some da lista, mas os textos ficam com os autores.
  - **Ainda não:** o aviso de edição nova para os assinantes (não há notificações; o sistema está anotado para a Fase B, Docs/02 §3.1) e as estatísticas e marcos de tiragem.
- **Decisões do Warzation na parte 4d2 (provisórias):**
  - **Preço do anúncio:** o dono fixa o preço por 24 horas; o anúncio de 3 dias custa 3 vezes esse preço. Qualquer jogador anuncia, inclusive no próprio jornal.
  - **Destino do anúncio:** a tela oferece o perfil, o partido, o jornal e as fábricas de quem anuncia; o servidor só confere que o destino existe. A imagem do anúncio fica para depois.
  - **Salários:** saem na virada do dia do mundo. Quando o caixa não cobre o salário de alguém, o pagamento para ali, e ninguém depois dele recebe. O teto é provisório.
  - **Mudar a sede:** leva a sede para a província onde o dono está, e o dinheiro sai do bolso do dono. A primeira mudança pode ser a qualquer hora; depois, a cada 5 dias. O preço com o jornal selado entra com a censura.
  - **Caixa:** só o dono vê e saca.
- **Decisões do Warzation na parte 4d3 (provisórias):**
  - **Selo:** não é guardado. É calculado na hora: o jornal está selado quando o país dono da província da sede tem censura e o jornal não é o oficial dele. Por isso o selo sai sozinho quando a sede muda de país ou a província troca de dono.
  - **Lei de censura:** maioria simples, com veto e devolução, como a de fronteiras.
  - **Jornal oficial:**
    - O chefe de Estado é quem exerce o cargo; no parlamentarismo, o primeiro-ministro.
    - Há um convite por vez, e um convite novo troca o anterior.
    - O título cai se a sede sair do país ou o jornal fechar.
    - O chefe de Estado ainda não tira o título.
  - **Imprensa do partido:**
    - A cota é 1 texto por nível da Assessoria de Imprensa, até 5, e conta na virada do dia do mundo.
    - As notas do partido aparecem na lista de artigos com o nome do partido.
  - **Ficam para depois:**
    - foto no artigo e no comentário;
    - enquete;
    - denúncia;
    - tarefa diária;
    - artigos de partido, que entram com os jornais na 4d.

---

## 11. Viagem

- O jogador está sempre numa província e trabalha onde está.
- A viagem segue a menor rota pelas fronteiras. Custo e tempo: a levantar (provisório no código: R$ 200 e 10 minutos por fronteira).
- A passiva Voo Rápido reduz o tempo de viagem.

---

## 12. Comunicação

- Chat do país no painel inicial, com regras, moderadores e denúncia por mensagem.
- Anúncio fixo do chefe de Estado.
- **Decisões do Warzation na parte 7a (provisórias, a conferir no original):** mensagem de até 300 caracteres, 10 segundos entre mensagens e as 50 últimas na tela; os moderadores são o governo (chefe de Estado, primeiro-ministro e Ministro do Interior), que também escreve o anúncio; denúncia não esconde a mensagem sozinha, só mostra o número ao governo, que decide apagar; mensagem apagada some da lista mas fica guardada.
- **Decisões do Warzation na parte 7b (provisórias, a conferir no original):** mensagem privada de até 1000 caracteres, com a mesma espera do chat, e a caixa mostra as 100 últimas; qualquer jogador ativo do mundo pode receber, de qualquer país; abrir a caixa marca tudo como lido; a mensagem de Estado é do país (1 a cada 24 h, mesmo se o ministro mudar) e chega como mensagem a cada cidadão ativo, inclusive ao ministro.
- Últimas notícias mundiais: guerras declaradas, alianças, cessar-fogo.
- Mensagens privadas e chat de guerra dentro de cada guerra.

---

## 13. Retenção e monetização

- **Missões diárias:** trabalhar 1, 3 e 5 vezes, entrar numa guerra, curtir 5 autores. Pagam dinheiro, XP e diamantes. Caixa de suprimentos grátis; histórico de XP das últimas 24 horas.
- **Itens militares temporários** (1 a 30 dias, a maioria 1 a 3), que somam tempo se forem do mesmo tipo.
- **Baú de comando:** 1.500 diamantes; itens 80% épicos e 20% lendários.
- **Premium:** trabalho automático por 24 horas, upgrade automático e 25% de desconto em habilidades.
- No protótipo não há pagamento real; diamantes e premium são concedidos para teste.

### 13.1 Missões diárias e tarefas de início (wiki, parte 5a)

- **Missões diárias** (página Günlük Rutinler): zeram às 00:00 UTC; o prêmio se resgata no mesmo dia e se perde na virada.
  - Trabalhar 1 vez: R$ 5.000, 50 XP, 20 diamantes. Trabalhar 3 vezes: R$ 20.000, 150 XP, 20 diamantes. Trabalhar 5 vezes: R$ 50.000, 400 XP, 20 diamantes. O trabalho automático do premium também conta.
  - Entrar numa guerra (golpe manual ou automático numa guerra de verdade; a operação militar não conta): R$ 15.000, 120 XP, 20 diamantes.
  - Leitor de imprensa (nível 10+): curtir artigos de 5 autores diferentes no dia; o próprio artigo e artigos com menos de 100 caracteres não contam. Prêmio: 40 diamantes.
- **Tarefas de início** (página Başlangıç Görevleri): 6 em ordem, pagas assim que feitas, sem XP: trabalhar (R$ 100.000 e 150 diamantes), entrar na operação militar (R$ 100.000 e 150), entrar ou fundar um partido (R$ 50.000 e 150), abrir o mapa, o parlamento e as eleições (R$ 50.000 e 150), publicar o primeiro artigo (R$ 50.000 e 150) e começar a subir uma habilidade (R$ 100.000 e 500). A da operação e a do partido contam o que o jogador já tem; as outras pedem a ação depois de a tarefa abrir.
- **Histórico de XP** das últimas 24 horas no perfil, com a fonte de cada ganho (trabalho, guerra, missão).
- **Fora do servidor de teste:** premium, loja de diamantes, baús e itens (decisão do dono do projeto, 08/12/2026).
- **A levantar:** a caixa de suprimentos grátis, e os editais não estão na wiki. As guerras de evento vieram do dono do projeto (seção 9.4).
- **Da wiki, aplicado na parte 5b:** curva de nível (250 XP do 1 para o 2; ×1,085 por nível até o 80, ×1,30 do 81 ao 90 e ×1,40 do 91 em diante), XP do trabalho (50 + nível da fábrica × 5) × 0,3, XP de guerra dano/10 (mínimo 5), bônus por nível (+3% de dano, +0,75% de renda na fábrica, armazém 8.000 + 2.000 × nível).

### 13.2 Insígnias (wiki, parte 5c2)

- Página Rozetler & Başarımlar, lida em 08/12/2026. As insígnias saem sozinhas quando a condição é cumprida, sem pedido do jogador. Não dão dinheiro, diamantes nem bônus: são só prestígio, e uma vez ganha não se perde. Aparece a janela "Nova insígnia!".
- **Quando se confere:** no cadastro, na escolha de país, ao abrir e ao subir fábrica, no trabalho manual, na nomeação para o gabinete e na vitória em eleição. As de nível, saldo e guerra também são conferidas nessas ações (a de fábrica, por exemplo, no primeiro trabalho depois do limite).

  | Categoria | Insígnia | Condição |
  |---|---|---|
  | Social | Primeiro Passo | entrar no mundo |
  | Social | Cidadão | escolher um país |
  | Social | Tenente, Major, Coronel, Imperador | nível 5, 10, 20, 50 |
  | Economia | Empreendedor | abrir a primeira fábrica |
  | Economia | Gigante Industrial | ter 5 fábricas |
  | Economia | Operário, Trabalhador, Máquina de Produção | trabalhar 1, 10, 100 vezes (o automático conta) |
  | Economia | Rico, Bilionário | saldo de R$ 1.000.000 e R$ 1.000.000.000 |
  | Economia | Mestre de Fábrica, Lenda Industrial | uma fábrica no nível 10 e 50 |
  | Política | Membro do Gabinete | ser nomeado ministro |
  | Política | Chefe de Estado | chefiar um país |
  | Guerra | Primeira Vitória, Guerreiro, Comandante | vencer 1, 10, 50 guerras |
  | Guerra | Rebelde (İsyancı) | assinante que abriu a independência vencida; sai com o prêmio de fundador |

- **Vitória:** conta se o jogador lutou e o lado dele causou mais dano. Cessar-fogo, guerra de treino e guerra de evento não contam. O total de vitórias do perfil segue a mesma regra.
- **Perfil:** cartão de insígnias com o total e a divisão por categoria; também aparece no perfil de outros jogadores. Os jornais têm conquistas próprias (página Basın ve Gazeteler).
- **Decisões do Warzation na parte 5c2 (provisórias):** a operação militar conta como a guerra de treino (não dá vitória); no Warzation o país se escolhe ao entrar, então Primeiro Passo e Cidadão saem juntas; Chefe de Estado é o chefe de Estado do país (não o primeiro-ministro); o perfil de outros jogadores ainda não existe, então só o próprio mostra as insígnias; a insígnia não vira evento do mundo (a data fica na tabela `player_badges`); as conquistas dos jornais ficam a levantar.

### 13.3 Perfil de jogador (wiki)

- Página Oyuncu Profili, lida em 08/12/2026. O perfil de outro jogador mostra:
  - **Cabeçalho:** avatar com a moldura da classe, nome, estrela do Premium, coroa do rei, posição no ranking mundial (pelo XP total), cidadania e região onde está.
  - **Nível e XP:** barra de nível e XP, com o histórico de XP num botão.
  - **Biografia** escrita pelo jogador.
  - **Política:** cargo de gabinete, cadeira de deputado ou governador; o partido, com o líder marcado.
  - **Habilidades:** as 4 principais e as passivas, mais a escola militar e a carreira acadêmica.
  - **Inventário militar:** itens equipados.
  - **Histórico:** eventos da Crônica Mundial em que o jogador aparece.
  - **Informações detalhadas:** XP total, fábricas, reputação, jornais publicados, histórico de partidos e de doações, dano recebido nos últimos 7 dias, classe, nação e data de registro.
  - **Guerra:** vitórias, derrotas, taxa, participação e histórico de guerras (a vitória segue a regra da seção 13.2).
  - **Insígnias:** o cartão de insígnias.
- **Só o próprio jogador vê** o saldo e os diamantes.
- **Ações no perfil de outro:** mensagem privada; enviar dinheiro (valor, continuar e confirmar; regras da seção 5.5); Telegram; bloquear (quem é bloqueado não manda mensagem); ver os históricos.
- **Como se chega ao perfil:** rankings, lista de contribuição de guerra, autores de artigos, lista do parlamento e a busca por nome (Oyuncu Ara) no próprio perfil.
- **Configuração:** mostrar a sigla do partido antes do nome.
- **No Warzation:**
  - O perfil público fica em `GET /worlds/{id}/players/{accountId}` e a busca em `GET /worlds/{id}/players?name=`.
  - Nomes que abrem o perfil: parlamento, autores de artigos e de comentários, jornais e chat do país.
  - O perfil mostra cabeçalho (classe, ranking, cidadania, onde está), nível e XP, política e partido, habilidades e passivas, carreira acadêmica, informações (XP total, fábricas, reputação, registro), guerra (vitórias, derrotas, taxa, participação) e insígnias.
  - Ações: mensagem, envio de dinheiro com confirmação, Telegram e bloquear.
  - **Configurações** (aba Perfil, `POST /worlds/{id}/me/profile-settings`): biografia, nome no Telegram e a sigla do partido antes do nome.
  - **Telegram:** com nome cadastrado, o botão abre `t.me/nome`. Sem nome, manda uma mensagem privada automática pedindo o nome (`POST .../players/{accountId}/telegram`), com as regras e a espera das mensagens privadas.
  - **Bloquear** (`POST .../players/{accountId}/block`): o bloqueado não manda mensagem privada a quem bloqueou (código `BLOCKED`). Desbloquear desfaz.
  - **Coroa do rei:** o monarca de um país em monarquia constitucional tem a coroa ao lado do nome, com o país e os dias desde a coroação (`world_countries.crowned_at`).
  - **Históricos** (`GET .../players/{accountId}/history/{tipo}`): XP das últimas 24 horas, partidos (fundou, entrou, saiu, expulso), doações às províncias (com o total), guerras (lado, dano, golpes, resultado), artigos e fábricas.
  - Informações detalhadas ganharam artigos publicados, total doado e dano recente.
  - A tela de guerras mostra a lista de contribuição de cada guerra e da operação, com link para o perfil.
- **Decisões do Warzation (provisórias):**
  - O ranking conta só os jogadores ativos do mundo.
  - "Participação" é o número de guerras de verdade em que o jogador golpeou.
  - A página não diz o que é "dano recebido nos últimos 7 dias". O Warzation mostra o **dano recente**: a soma do dano causado nas guerras em que o jogador golpeou nos últimos 7 dias.
  - A página não dá limites. A biografia tem até 500 caracteres. Cada histórico mostra até 50 linhas, e o de guerras até 20. Tudo fica na seção `profile` das regras.
  - O nome do Telegram segue a regra do próprio Telegram: 5 a 32 letras, números ou `_`, começando por letra; o `@` é tirado.
  - O texto da mensagem automática do Telegram é do Warzation.
  - O bloqueio vale só para mensagens privadas.
  - "Jornais publicados" virou artigos publicados.
  - A Crônica Mundial do jogador fica coberta pelos históricos de partidos, doações e guerras.
  - Doações aos países não entram no histórico, porque o Warzation só tem doação às províncias.
  - A coroa vale para coroações feitas a partir desta versão; numa coroação mais antiga, os dias não aparecem.
- **Fora do servidor de teste:**
  - Inventário militar, porque os itens estão fora.
  - Estilos de nome dos reis: decisão de 08/12/2026, só a coroa entra.
  - Rankings ficam para a Fase B.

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
