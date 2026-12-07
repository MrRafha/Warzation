# Warzation — Análise do Diplomacia e plano de implementação

Dec 6, 2026 · @Rafhael Hanry

## Resumo

O Warzation vai ser construído em três fases, nesta ordem:

1. **Fase A — Clone fiel.** Replicar o Diplomacia como ele é: mesmos sistemas, mesmas regras e, sempre que soubermos, os mesmos números. Nada de ideia própria nessa fase. O objetivo é ter uma base que se comporte igual ao jogo original.
2. **Fase B — Melhorias.** Mudar só os pontos fracos do Diplomacia, um de cada vez, cada um com o motivo, a evidência e uma métrica que mostre se melhorou em relação ao clone.
3. **Fase C — Apresentação.** Levar para a Targan Labs um documento em inglês com os problemas, as mudanças e os resultados medidos. O Warzation funciona como **protótipo de teste das melhorias**, não como concorrente.

Como a Fase A é igual ao original, qualquer diferença medida na Fase B vem da melhoria, e o time deles consegue comparar direto.

Os sistemas do projeto antigo (eras, partidas, movimento de tropas, logística de comida) foram abandonados. Do código atual só se aproveita a infraestrutura: banco, WebSocket, comandos idempotentes e agendador.

## Decisões de design

- **Interface de painéis**, como o Diplomacia: telas de cartões, listas e formulários, barra inferior com as abas principais e um mapa simples clicável. Sem animação nem unidades andando no mapa.
- **Na Fase A, regras e números são os do Diplomacia.** Quando um número ainda não foi levantado, ele aparece como "a levantar" e é medido no jogo antes de implementar. Não inventar valor.
- **Toda mudança em relação ao original é uma melhoria da Fase B**, registrada na seção Pontos fracos e melhorias.
- **Mapa de teste:** Nordeste com 24 províncias (já pronto no repositório). O tamanho do mapa é a única adaptação da Fase A, porque o mundo de teste é pequeno.

## Sistemas do Diplomacia

O jogo tem 9 sistemas que se alimentam: a economia gera dinheiro e recursos, que viram habilidades, exército e prédios; a política decide guerras e impostos; a imprensa move a opinião.

| Sistema | O que o jogador faz | Etapa da Fase A |
| --- | --- | --- |
| Economia (fábricas) | Trabalha em fábrica gastando HP; ganha dinheiro, recurso ou diamante | A1 |
| Habilidades | Sobe 4 habilidades com dinheiro ou diamante, uma por vez, com timer | A1 |
| Províncias e índices | Governador e governo constroem escola, base, estrada, hospital | A1 |
| Militar | Treina 5 tipos de unidade no quartel; poder = soma das unidades × bônus | A3 |
| Guerra | Conquista, rebelião e independência com 24h de dano acumulado | A3 |
| Política | Partidos, eleições a cada \~8 dias, parlamento com 20+ tipos de lei, gabinete | A2 |
| Imprensa | Artigos pessoais, jornais com equipe, votos ponderados por nível, prêmio diário | A4 |
| Mercado | Livro de ofertas por recurso, sem taxa, embargo entre países | A4 |
| Itens, baús e missões | Itens temporários, missões diárias, roda da sorte, premium | A5 |

## Regras levantadas

Os números abaixo vêm da wiki oficial e das telas do jogo em 06/12/2026. São a base da Fase A, que copia o jogo como ele é.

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

## Números do Diplomacia (base da Fase A)

Valores levantados na wiki e nas telas do jogo em 06/12/2026. Onde está "a levantar", o número precisa ser medido no jogo antes de implementar.

### Energia e trabalho

| Regra | Valor no Diplomacia |
| --- | --- |
| HP máximo | 100 |
| Custo de um turno de trabalho | 100 HP |
| Regeneração | 3 a 7 HP a cada 6 min, conforme o índice de Saúde da província |
| Pílulas | 1 pílula = 1 HP; 1 diamante = 5 pílulas; espera de 10 min entre usos |
| Salário | Taxa salarial definida pelo dono (ex.: 100%) |
| Bônus de nível na renda | +30% no nível 41 (curva exata a levantar) |
| Ganho por turno (exemplo) | +R$ 20.467 e +20 XP numa fábrica de diamantes nível 141 |
| Cota da província | Recurso diário por província (ex.: Buenos Aires 1.700) |
| Voto / partido | Votar no nível 15; fundar partido no nível 20 |
| Curva de XP por nível | A levantar |

### Fábricas

| Fábrica | Custo de construção | Requisito |
| --- | --- | --- |
| Diamante | R$ 10.000 | Nenhum |
| Couro | R$ 15.000 | Cientista 100 |
| TRM | R$ 25.000 | Cientista 100 |
| Petróleo | R$ 30.000 | Cientista 100 |
| Ouro | R$ 45.000 | Cientista 100 |

- Subir o nível da fábrica custa diamantes (nível 2 → 3: 20 diamantes; a curva a levantar).
- Fábrica com vagas de trabalhadores por nível (ex.: 5 vagas no nível 2).
- Armazém pessoal com capacidade (ex.: 133.650 com Cientista 93).

### Habilidades

| Habilidade | Efeito por nível |
| --- | --- |
| Quartel | +0,3% de poder militar e +1 de capacidade do quartel |
| Técnicas de Guerra | +0,5% de dano |
| Cientista | +0,25% de renda em fábricas de diamante, +0,5% de produção de recursos, +0,5% de capacidade do armazém |
| Suprimento e Instrução | +0,25% de XP, −0,05% no custo de unidades |

- Uma habilidade sobe por vez. Custo cresce linear; tempo cresce bem mais rápido (dobrar o nível multiplica o tempo por \~5,7). Tabela exata a levantar.
- Carreira acadêmica: escolher uma província com índice de Educação alto reduz o tempo das habilidades (ex.: índice 10 → −20%).

### Habilidades passivas

1 ponto por nível do jogador.

| Passiva | Efeito por ponto | Máximo |
| --- | --- | --- |
| Propaganda | −1 min na recarga de artigo (base 60 min) | 30 |
| Especialista em Impostos | −0,5% de imposto | 30 |
| Voo Rápido | Reduz o tempo de viagem | 25 |
| Armazém Grande | +1% de capacidade do armazém | 25 |

Resetar as passivas é grátis.

### Unidades

- Cinco unidades, poder 1 a 5: Infantaria, Tanque, Navio, Caça e Míssil, liberadas pelo nível do Quartel.
- Referência de custo: míssil \~R$ 41 mil por ponto de poder, caça \~R$ 18 mil.
- Custos exatos e nível de liberação de cada uma: a levantar no quartel.

## Outros sistemas do Diplomacia a replicar

Como aparecem nas telas do jogo em 06/12/2026.

### Comunicação

- Chat do país no painel inicial, com regras e moderadores, e denúncia por mensagem.
- Anúncio fixo do chefe de Estado.
- Últimas notícias mundiais: guerras declaradas, alianças, cessar-fogo.
- Mensagens privadas, chat de guerra dentro de cada guerra.

### Viagem e zona de guerra

- O jogador está sempre numa província e trabalha onde está.
- **Para lutar numa guerra, precisa estar na província do lado escolhido** ("zona necessária"), com atalho para viajar até lá.
- Voo Rápido reduz o tempo de viagem.

### Guerra além da conquista

- **Guerra automática:** contribuição automática periódica numa guerra ativa, que dá XP (ex.: +597 XP a cada \~10 min).
- **Operações militares:** o jogador entra e causa dano automático por 24 horas.
- **Guerras de evento:** guerras temáticas com XP multiplicado e prêmio (ex.: Guerra de Natal, 3x XP, R$ 1 bilhão).
- **Rebelião aberta na tela de guerras** quando a felicidade do país fica crítica.
- Patentes militares por nível (ex.: Coronel no nível 41).

### Economia avançada

- Salão de leilões: fábricas, diamantes e premium.
- Bancos abertos por jogadores.
- Bolsa de diamantes: 1.000 diamantes ≈ R$ 10,45 milhões; compra a partir do nível 30 e conta com 30 dias.

### Retenção e monetização

- Premium: trabalho automático por 24 horas, upgrade automático e 25% de desconto em habilidades.
- Baú de comando: 1.500 diamantes; itens 80% épicos e 20% lendários, com duração de 1 a 30 dias (39,6% duram 1 dia).
- Missões diárias, caixa de suprimentos grátis, histórico de XP das últimas 24 horas.
- Regras proíbem bots e scripts, com suspensão ou banimento.

## Código atual

O repositório tem um protótipo de partidas de um design antigo. Os sistemas dele são descartados. Fica só a infraestrutura: mapa do Nordeste e scripts de dados, conexão WebSocket com reconexão, comandos idempotentes, relógio e agendador com recuperação após desligamento, log de eventos e a tela do mapa. A Etapa 0 da Fase A faz essa limpeza.

## Roadmap

Três fases. Cada etapa termina num **portão**: um teste que prova que ela funciona antes de seguir.

### Fase A — Clone fiel do Diplomacia

**Etapa A0 — Limpeza e fundação**

- Remover os sistemas antigos (sala, partidas, eras, comida, unidades no mapa).
- Criar `World`, `Player`, `Country` e `Province` com `world_id`; um único mundo, como no original.
- Mapa clicável do Nordeste com país dono e painel da província.
- Levantar no jogo os números marcados como "a levantar".
- **Portão:** duas contas entram no mundo, veem o mapa e o estado sobrevive a reinício.

**Etapa A1 — Economia**

- HP, pílulas, trabalho, fábricas (diamante, couro, TRM, petróleo, ouro), salário, cota da província, armazém.
- Quatro habilidades e as passivas, carreira acadêmica.
- Prédios e índices; viagem.
- **Portão:** os ganhos de um turno batem com os do Diplomacia para o mesmo nível, fábrica e habilidades.

**Etapa A2 — Política**

- Partidos, eleições (Hamilton), parlamento com os tipos de lei, gabinete, formas de governo, fronteiras, transferência de província.
- Chat do país, anúncio do chefe de Estado, mensagens.
- **Portão:** uma eleição completa forma governo e aprova uma lei de imposto.

**Etapa A3 — Guerra**

- Quartel e unidades; conquista com 24 horas de dano; zona de guerra; guerra automática; operações militares; rebelião; independência; paz e cessar-fogo.
- **Portão:** uma província troca de dono por guerra e outra por lei, sem erro de tesouro ou prédios.

**Etapa A4 — Imprensa e mercado**

- Artigos com voto ponderado, prêmio diário, jornais; livro de ofertas, embargo; leilões, bancos e bolsa de diamantes.
- **Portão:** o artigo do dia é pago sozinho e uma oferta é comprada em partes sem vender mais do que existe.

**Etapa A5 — Retenção e linha de base**

- Missões, premium, baús e itens temporários, guerras de evento.
- Rodar o clone com jogadores de teste por pelo menos 2 semanas e **guardar as métricas de linha de base** (tabela de pontos fracos).
- **Portão:** métricas do clone coletadas e comparadas com o comportamento observado no Diplomacia.

### Fase B — Melhorias

- Uma melhoria por vez, ligada por configuração, para poder comparar com e sem.
- Cada uma roda o mesmo período da linha de base e registra as mesmas métricas.
- Ordem sugerida: guerras combinadas, um chefe de Estado por partido, itens duráveis, teto de habilidade, mundos com temporada (a maior mudança fica por último).
- **Portão:** cada melhoria tem resultado medido, positivo ou negativo, registrado.

### Fase C — Apresentação à Targan Labs

- Documento curto em inglês: problema, evidência, mudança, resultado medido, para cada melhoria.
- Protótipo acessível para o time deles testar.
- Envio junto com o e-mail sobre servidores novos.
- **Portão:** proposta enviada.

## Pontos fracos e melhorias (Fase B)

Os problemas observados no Diplomacia e o que vamos testar. Cada métrica é medida primeiro no clone (linha de base) e depois com a melhoria ligada.

| Problema | Evidência | Melhoria | Como medir |
| --- | --- | --- | --- |
| Mundo único e permanente | Novato cai num mapa dividido; o bloco sul-americano tem 14 países sob uma liderança | Mundos com temporada e servidores novos abrindo | Retenção de novatos em 7 e 30 dias; % de novatos com cargo |
| Habilidades sem teto prático | Veteranos acima de 200 em todas as habilidades; novatos começam no 1 | Teto por temporada e retorno decrescente | Diferença de dano entre top 10% e mediana |
| Guerras combinadas entre aliados | Mictlán × Imperio Mexicano (mesmo partido nos dois lados): 0 de dano no ataque contra 20,1 milhões na defesa | XP de guerra só contra países fora do bloco ou limitado por par de países | XP de guerra por jogador; nº de guerras sem atacantes |
| O povo paga pela guerra de fachada | Felicidade de Mictlán caiu para 40% com a guerra de ataque | Guerra sem participação real não derruba felicidade, ou exige mínimo de atacantes | Felicidade média dos países em guerra |
| Um partido governa vários países | Fuerza Azteca governava os 5 maiores países do bloco | No máximo um chefe de Estado por partido | Nº de partidos distintos no poder |
| Revoltas encenadas | Transições combinadas pela elite | Rebelde não pode ter tido cargo nos últimos 7 dias | Nº de rebeliões vencidas por quem não era do governo |
| Itens de baú que duram 1 a 3 dias | 39,6% dos itens do baú de 1.500 diamantes duram 1 dia | Itens cosméticos ou que duram a temporada | Satisfação com compras; diamantes gastos por jogador ativo |
| Contas secundárias | Um jogador vale por dois na economia e no voto | Uma conta por pessoa e fila de revisão de multiconta | Contas sinalizadas por mil jogadores |

O que funciona bem e não muda: imprensa com voto ponderado e prêmio diário, transferência de província por lei, cota de recurso por província, taxa de fronteira que sobe com o número de países fechados e mercado sem taxa.

### Detalhe da maior melhoria: mundos com temporada

- Temporada de duração fixa (proposta: 45 dias), com fundação em paz nos primeiros dias, primeira eleição no dia 3 e guerra liberada no dia 7.
- Cada mundo com limite de jogadores; o próximo abre quando o atual enche.
- Vitória no fim por número de províncias, ou antecipada com 60% do mapa por 72 horas.
- Passam para o próximo mundo só perfil, títulos e cosméticos; dinheiro, nível e habilidades zeram.
