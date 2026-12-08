# Dados do jogo

Dados configuráveis que o Backend carrega. Nada aqui contém lógica de regras:
os arquivos descrevem o mundo, e o código decide o que fazer com ele.

## Cenários

Cada cenário fica em `scenarios/<id>/` com dois arquivos:

| Arquivo | Conteúdo |
|---|---|
| `scenario.json` | Estados (com capital), províncias, terrenos, depósitos e conexões. |
| `provinces.geojson` | Uma geometria (`Polygon` ou `MultiPolygon`, WGS84, lon/lat) por província, com `properties.id` igual ao `id` da província. |
| `municipalities.json` | Códigos IBGE dos municípios que formam cada província (rastreabilidade; o jogo não precisa ler). |

Valide qualquer mudança com:

```bash
pip install -r tools/mapdata/requirements.txt
python tools/mapdata/validate_scenario.py Backend/data/scenarios/nordeste-teste
```

O CI roda essa validação em todo PR. O Backend também valida os cenários no
startup e não sobe se algum for inválido; a validação geométrica fina
(fronteiras batendo com a geometria) fica só no script Python.

### Formato de `scenario.json` (versão 2)

```jsonc
{
  "formatVersion": 2,
  "id": "nordeste-teste",              // identificador estável do cenário
  "name": "...",
  "provisional": true,                 // valores de balanceamento são provisórios para teste
  "geometryFile": "provinces.geojson",
  "states": [
    { "id": "PI", "name": "Piauí", "capital": "pi-teresina" }
    // cada estado vira um país em cada mundo e tem 2 ou 3 províncias;
    // a capital é uma província do próprio estado, onde o jogador do país começa
  ],
  "terrains": [
    { "id": "CAATINGA", "name": "Caatinga", "description": "..." }
  ],
  "provinces": [
    {
      "id": "pi-teresina",             // estável: <uf>-<cidade>, minúsculas, sem acento
      "name": "Teresina",              // a província leva o nome da sua cidade principal
      "state": "PI",                   // id de "states"
      "mainCity": { "name": "Teresina", "lon": -42.8019, "lat": -5.0892 },
      "terrain": "CERRADO",            // id de "terrains"
      "coastal": false,                // acesso ao mar, calculado da geometria; NÃO significa que existe Porto
      "deposits": [
        { "resource": "PEDRA", "abundance": "ALTA" }   // PEDRA | METAL | PETROLEO; BAIXA | MEDIA | ALTA
      ],
      "factoryBonus": { "DIAMANTE": 10, "COURO": 6, "TRM": 3, "PETROLEO": 3, "OURO": 3 } // % de 3 a 20 por tipo de fábrica; opcional (sem ele, 0)
    }
  ],
  "connections": [["pi-teresina", "pi-floriano"]] // fronteira terrestre; cada par aparece uma vez e vale nos dois sentidos
}
```

O que **não** entra no cenário, de propósito:

- **construções e estradas:** toda província começa vazia, e o validador rejeita
  esses campos;
- **países, jogadores, prédios e cotas:** são estado de cada mundo, criados
  quando o mundo abre (`world_*` no banco).

A versão 1 tinha `nations` (nações de teste com províncias iniciais); ela saiu
na Etapa 0, quando os 9 estados passaram a ser os países.

## Cenário `nordeste-teste`

Mapa do protótipo técnico: os 9 estados do Nordeste, **cada um dividido em 2
ou 3 províncias** com o nome de suas principais cidades, 24 no total. Com
estados divididos, a disputa por um estado vira uma sequência de decisões
táticas, e não uma conquista de uma vez só.

![Prévia do cenário nordeste-teste](scenarios/nordeste-teste/preview.png)

A prévia é gerada por `python tools/mapdata/render_preview.py
Backend/data/scenarios/nordeste-teste` (requer `matplotlib`); regenere-a ao
mudar o cenário.

| Estado (país) | Capital | Outras províncias |
|---|---|---|
| Maranhão | São Luís | Imperatriz, Caxias |
| Piauí | Teresina | Parnaíba, Floriano |
| Ceará | Fortaleza | Sobral, Juazeiro do Norte |
| Rio Grande do Norte | Natal | Mossoró |
| Paraíba | João Pessoa | Campina Grande, Patos |
| Pernambuco | Recife | Caruaru, Petrolina |
| Alagoas | Maceió | Arapiraca |
| Sergipe | Aracaju | Itabaiana |
| Bahia | Salvador | Vitória da Conquista, Barreiras |

A capital de cada estado é a capital real; é nela que nasce quem escolhe aquele
país.

### Como as províncias foram desenhadas

As cidades-polo de cada estado estão em `tools/mapdata/nordeste-regions.json`.
Cada **município** do IBGE vai para a cidade-polo mais próxima do mesmo estado
(distância dividida por um peso, que aumenta a região de algumas capitais
litorâneas que ficariam pequenas demais para clicar). Pedaços desconectados
voltam para o vizinho com quem fazem mais fronteira. Assim:

- toda província é contígua;
- todo limite, inclusive o interno de um estado, segue **divisas municipais reais**;
- nenhuma fronteira é inventada.

No Piauí, Floriano entrou como terceiro polo no lugar de Picos. Com Picos, a
região de Teresina contornava Picos pelo sul e ficava com formato de "U".

### Conexões e costa

As 53 conexões e o atributo `coastal` são **calculados da geometria** pelo
gerador. O validador confere que as conexões continuam batendo com as
fronteiras reais, e a menor fronteira compartilhada tem cerca de 30 km, então
nenhuma conexão é só um ponto de contato. O litoral é o contorno externo do
cenário menos as divisas com estados de fora do Nordeste.

### Terrenos e depósitos

O terreno é o **predominante, simplificado** para o jogo. Os depósitos partem
de ocorrências reais conhecidas, e o gerador conferiu em que província cada
uma caiu. Exemplos:

- petróleo em Mossoró, Aracaju (Carmópolis), Salvador (Recôncavo) e Maceió (Pilar);
- gesso do Araripe em Petrolina;
- scheelita do Seridó em Natal;
- ferro e níquel de Paulistana em Floriano;
- ferro e urânio de Caetité em Vitória da Conquista;
- gás da Bacia do Parnaíba em Caxias.

A abundância é **provisória para teste** e pode ser ajustada no balanceamento
sem mexer nas fronteiras. Os recursos do jogo passaram a ser os do Diplomacia
(diamante, couro, TRM, petróleo e ouro; `Docs/01`, 5.2); como os depósitos
afetam as fábricas é a levantar na Etapa A1.

### Geometria: fontes e processamento

- **Municípios:** malha municipal do IBGE em GeoJSON, de
  [tbrugz/geodata-br](https://github.com/tbrugz/geodata-br), licença CC0 (domínio
  público), commit `c39dfb040bfd466fe2a476bafed00749c5c42f16`, arquivos
  `geojson/geojs-21-mun.json` a `geojs-29-mun.json`.
- **Estados vizinhos** (só para separar litoral de divisa): limites estaduais
  da LAGEAMB/UFPR em
  [giuliano-oliveira/geodata-br-states](https://github.com/giuliano-oliveira/geodata-br-states),
  licença MIT, commit `32d7169859c5dad3bd7ae4f2710733b96b02d40f`.
- **Processamento** (`tools/mapdata/build_geometry.py`): agrupamento dos
  municípios, descarte de ilhas menores que 300 km² (Fernando de Noronha e
  Itaparica ficam de fora; a ilha de São Luís continua), simplificação com
  topologia compartilhada (`topojson`, tolerância de 0,02°) e coordenadas com
  4 casas decimais. O erro de área ficou abaixo de 1,2% em todas as províncias.

Para regenerar:

```bash
git clone --depth 1 --filter=blob:none --sparse https://github.com/tbrugz/geodata-br /tmp/mun
git -C /tmp/mun sparse-checkout set --no-cone '/geojson/geojs-2*-mun.json'
git clone --depth 1 https://github.com/giuliano-oliveira/geodata-br-states /tmp/states
python tools/mapdata/build_geometry.py /tmp/mun/geojson /tmp/states/geojson/br_states.json \
  tools/mapdata/nordeste-regions.json Backend/data/scenarios/nordeste-teste
```

O gerador grava `provinces.geojson`, `municipalities.json` e um `derived.json`
com costa e conexões calculadas, que devem ser copiadas para o
`scenario.json`. O `derived.json` é descartável e não fica no repositório.

## Regras do jogo

`rules/game-rules.json` guarda os números das regras v0 de
`Docs/01_CONTEXTO_DO_PROJETO.md`. Os valores são **provisórios para teste** e
mudam sem alterar código. O Backend lê e valida o arquivo no startup: qualquer
problema (campo desconhecido, número ausente ou fora do limite) impede a subida
e é listado no log. Cada etapa acrescenta a sua seção (trabalho e habilidades
na Etapa A1, política na A2, guerra na A3). Na Fase A os números vêm do
Diplomacia; os ainda não levantados ficam com valor provisório, marcado em
`Docs/01`.

| Campo | Significado |
|---|---|
| `formatVersion` | Versão do formato; hoje `2` (a versão 1 tinha eras, comida e construções). |
| `provisional` | `true` enquanto os números forem de teste. |
| `world.seasonEnabled` | Liga a temporada. `false` na Fase A: mundo sem fim e cadastro sempre aberto. |
| `world.seasonDays` | Duração da temporada, em dias, quando ligada (Fase B: 45). |
| `world.registrationDays` | Dias de cadastro aberto desde a abertura, quando a temporada está ligada (Fase B: 15). |
| `world.maxPlayers` | Vagas por mundo (provisório: 300; a levantar). |
| `world.startingMoney` | Dinheiro de quem entra num mundo (provisório: R$ 5.000; a levantar). |
| `world.maxHp` | HP máximo do jogador (Diplomacia: 100). |
| `clock.maxCatchUpDays` | Quantas viradas do dia perdidas o servidor recupera depois de ficar desligado (v0: 3). |
| `player.xpFirstLevel` / `player.xpBands` | Curva de nível da página Seviye Sistemi: 250 XP do 1 para o 2, ×1,085 por nível até o 80, ×1,30 até o 90 e ×1,40 depois. Arredondamento para baixo como na tabela da wiki (bate do nível 2 ao 100). |
| `player.hpTickMinutes` | Intervalo da regeneração de HP (Diplomacia: 6 minutos de jogo). O HP por intervalo vem do índice de Saúde (`buildings.healthRegen*`). |
| `player.pillCooldownMinutes` | Espera entre usos de pílulas, em minutos de jogo (Diplomacia: 10). |
| `skills.maxLevel` | Nível máximo das habilidades (Diplomacia: 999). |
| `skills.costPerLevel` | Custo para subir ao nível n = este valor × n (provisório: R$ 500). |
| `skills.timeBaseSeconds` / `timeExponentPermille` | Tempo = base × n^(expoente/1000) segundos de jogo. Expoente 2511 reproduz o ×5,7 ao dobrar o nível (Diplomacia); base 12 é provisória. |
| `skills.*Bp` (Quartel, Técnicas, Suprimento) | Efeitos por nível (Diplomacia). |
| `skills.passiveMax` | Máximo de cada passiva (Diplomacia: 30, 30, 25, 25). |
| `skills.*PerPoint` | Efeito por ponto passivo: Propaganda −1 min, Impostos −0,5%, Armazém Grande +1% (Diplomacia); Voo Rápido −2% (provisório). |
| `buildings.types` | Custo base de cada prédio em dinheiro e recursos (Diplomacia). |
| `buildings.priceStepPercent` / `priceStepEvery` | O preço sobe 10% a cada 25 prédios do tipo na província (Diplomacia). |
| `buildings.maxPerAction` | Prédios por ação (Diplomacia: 100). |
| `buildings.indexBandPercent` | Tamanho das faixas do ranking dos índices (Diplomacia: 10%). |
| `buildings.indexMinBandSize` | Mínimo de províncias por faixa; 0 = como no original. Serve para suavizar mundos pequenos. |
| `buildings.education*` | Educação: −2% de tempo de habilidade por ponto, −30% com 10+, teto de −90% (Diplomacia). |
| `buildings.military*` | Militar: +2% de dano por ponto, +30% com 10+ (Diplomacia). |
| `buildings.development*` | Desenvolvimento: +3% por ponto nas fábricas de diamante (+40% com 10+) e +2% nas de recurso (+30% com 10+) (Diplomacia). |
| `buildings.healthRegenByIndex` / `healthRegenTop` | HP a cada intervalo para os índices 0 a 10 e para o 10+ (Diplomacia: 3, 3, 3, 3, 4, 4, 4, 5, 5, 5, 6 e 7). |
| `economy.workHpCost` | HP gasto por turno de trabalho (Diplomacia: 100). |
| `economy.workXpBase` / `workXpPerFactoryLevel` / `workXpPercent` | XP do turno = (50 + nível da fábrica × 5) × 30% (Seviye Sistemi); arredonda para o inteiro mais próximo (provisório: com a fábrica nível 3 dá os 20 XP do exemplo). Bônus de XP somam por cima. |
| `economy.*Bp` | Bônus em pontos-base (100 = 1%): nível do jogador na renda (Diplomacia: 75, conferido no caso real) e efeitos do Cientista na renda, na produção e no armazém (Diplomacia: 25, 50 e 50). |
| `economy.diamondBase` / `diamondBaseGrowthBp` / `diamondBaseMaxLevel` | Base do turno na fábrica de diamante: 1.293 × (1 + (nível − 1) × 3,9%), nível travado em 200 (Diplomacia). |
| `economy.diamondsPerTurn` / `provinceDailyDiamondQuota` | 20 diamantes por turno para quem trabalha (Diplomacia), até a cota diária da província (provisório 1.700). |
| `economy.resourceUnitsPerFactoryLevel` | Produção da fábrica de recurso por nível (provisório 10). |
| `economy.provinceDailyQuota` | Cota diária por recurso e província (provisório: 1.700). |
| `economy.warehouseBaseCapacity` / `warehousePerPlayerLevel` | Armazém **por recurso** (página Pazar): (8.000 + nível × 2.000) × (1 + Cientista × 0,5% + Armazém Grande × 1%). |
| `economy.upgradeDiamondsPerLevel` / `workerSlotsBase` | Upgrade do nível n custa este valor × n diamantes; vagas = base + nível (provisórios: 10 e 3). |
| `economy.marketCooldownMinutes` | Espera entre anúncios do mesmo recurso no mercado (wiki, página Pazar: 10). |
| `economy.marketMinPrice` / `marketMaxPrice` / `marketMaxUnits` | Preço unitário de 1 a 1.000.000 e até 40.000 unidades por anúncio (wiki). |
| `economy.marketChartMinutes` / `marketChartTop` | Gráfico: um ponto a cada 120 minutos, com a média ponderada dos 10 anúncios mais baratos (wiki). |
| `economy.marketChartDays` | Dias de gráfico guardados e recuperados (wiki mostra 1 dia e 1 semana: 7). |
| `economy.transferMinLevel` / `transferMin` / `transferMax` | Transferência de dinheiro: nível 20+, de 100 a 1.000.000.000 por vez (wiki, página Bağış & Para Transferi). |
| `economy.transferHistoryHours` | Horas de histórico de transferências (wiki: 48). |
| `economy.factories` | Custo de construção e Cientista exigido de cada fábrica (Diplomacia). |
| `travel.costPerHop` / `travel.minutesPerHop` | Custo e tempo por fronteira cruzada numa viagem (provisório: R$ 200 e 10 min; a levantar). |
| `politics.partySalaryMax` | Salário diário máximo por pessoa que o líder define para um cargo do partido (Diplomacia: R$ 2.500.000). |
| `politics.partyEliteDays` / `partyEliteLevel` | Membro de elite: dias de partido e nível mínimos, além de ter entrado no jogo naquele dia (Diplomacia: 3 e 70). |
| `politics.partyDiamondsPerElite` | Diamantes que cada membro de elite gera por noite: metade ao líder, metade aos cargos de elite (Diplomacia: 10). |
| `politics.partyInactiveDays` | Dias sem entrar no jogo até sair do partido sozinho (Diplomacia: 14). |
| `politics.stateSalaryProvinceBase` / `stateSalaryPerIndexPoint` | Salário do Estado em diamantes: cada província vale a base mais este valor por ponto dos quatro índices (provisórios: 50 e 5; a levantar). |
| `politics.partyBuildingCosts` / `partyBuildingHours` | Custo (do caixa) e tempo de obra de cada nível dos prédios de partido; o número de níveis é o nível máximo (Diplomacia: R$ 5, 15, 35, 75 e 150 milhões; 1, 3, 8, 16 e 24 horas). |
| `politics.partyMaintenancePermille` | Manutenção por noite, em milésimos do total investido em prédios (Diplomacia: 5 = 0,5%). |
| `politics.partyBonusDays` | Dias de partido para receber o bônus dos prédios (Diplomacia: 3). |
| `politics.partyXpBpPerLevel` / `partyDamageBpPerLevel` / `partyTravelBpPerLevel` | Bônus por nível: Sede de formação +2% de XP, Quartel-general +1,5% de dano, Agência de viagens −3% no tempo de viagem (Diplomacia). |
| `politics.partyHqMoveDays` / `partyHqMoveCost*` | Intervalo mínimo entre mudanças de sede e o custo no mesmo país e para outro (Diplomacia: 7 dias, R$ 5 milhões e R$ 25 milhões). |
| `politics.formLockDays` | Dias sem nova troca de forma de governo depois de uma troca (Diplomacia: 7). |
| `politics.returnedBillMinPercent` | Sim mínimo, em % dos votos dados, de um projeto devolvido ao parlamento (Diplomacia: 60). |
| `politics.officeCandidateLevel` / `officeCandidateAccountDays` | Nível e idade da conta do candidato a monarca, herdeiro e primeiro-ministro por moção de censura (Diplomacia: 20 e 14 dias). |
| `politics.monarchRegentHours` / `monarchInactiveDays` | Horas sem o monarca votar até o 1º herdeiro virar regente, e dias sem entrar no jogo até o trono passar ao herdeiro (Diplomacia: 48 h e 7 dias). |
| `politics.prestigeVotedPoints` / `prestigeIdlePenalty` | Prestígio dinástico ganho por noite se o monarca votou nas últimas 24 h, e perdido se não votou (Diplomacia: +2 e −3). Os termos de felicidade e guerra perdida entram com esses sistemas. |
| `politics.titleDukes` / `titleCounts` / `titleBarons` | Quantos títulos de cada o monarca pode dar (Diplomacia: 3 duques, 5 condes, 10 barões). |
| `politics.stateSalaryMonarchMinPercent` / `stateSalaryMonarchMaxPercent` | Parte do monarca no salário do Estado, de prestígio 0 a 100; o resto dos 35% vai ao primeiro-ministro (Diplomacia: de 10% a 20%; a escala linear é provisória). |
| `politics.dictatorshipCountryAgeDays` | Idade mínima do Estado, em dias, para declarar ditadura (Diplomacia: 14). |
| `politics.dictatorshipSalaryPercent` / `dictatorshipSalaryAfterDays` | Quanto dos salários do Estado se paga na ditadura, e por quantos dias depois dela (Diplomacia: metade, 7 dias). |
| `politics.provinceTransferApprovalHours` | Duração da aprovação da transferência de província no país que recebe (Diplomacia: 1 h). |
| `politics.provinceTransferLockHours` | Horas sem transferir província depois de trocar de forma de governo (Diplomacia: 72). |
| `politics.chatMessageMax` / `chatCooldownSeconds` / `chatHistory` | Chat do país: tamanho da mensagem, espera entre mensagens e quantas a tela mostra (provisórios: 300, 10 s, 50). |
| `politics.privateMessageMax` / `inboxHistory` | Mensagem privada: tamanho e quantas a caixa mostra (provisórios: 1000, 100). |
| `politics.stateMessageMax` / `stateMessageIntervalHours` | Mensagem de Estado do Ministro do Interior a todos os cidadãos (Diplomacia: 200 caracteres, 1 por dia). |
| `politics.foundingDelayHours` / `foundingVotingHours` / `foundingRetryDays` | Eleição de fundação da província independente: começa 72 h depois, dura 24 h e, sem votos válidos, adia 3 dias (Diplomacia). |
| `politics.independentParliamentSize` | Cadeiras do parlamento da república nascida de independência (Diplomacia: 20). |
| `politics.visaMaxApproved` | Vistos aprovados ao mesmo tempo por jogador; o 4º derruba o mais antigo (Diplomacia: 3). |
| `politics.bordersFeePerProvince` | **Provisório:** taxa noturna de fronteira fechada por província, multiplicada pelo número de países fechados no mundo. Valor e fórmula reais a levantar. |
| `military.units` | Poder, custo por unidade (dinheiro e recursos do armazém) e nível de Quartel que libera cada unidade (Diplomacia, Birimler & Silahlar; NTE = TRM, Deri = couro, Altın = ouro). |
| `military.baseCapacity` | Capacidade do exército principal = 400 + nível do Quartel; a reserva tem metade, para baixo (Diplomacia, Kışla). |
| `military.warPreparationMinutes` / `warHours` | Guerra de conquista: 30 min de preparação e 24 h de luta (Diplomacia, Savaş Mekaniği). |
| `military.freeAttackMinutes` / `attackHpCost` | Um ataque grátis por hora; fora dele, cada ataque custa 100 HP (Diplomacia). |
| `military.minRawPower` | Poder bruto mínimo considerado no dano: 10 (sem soldado nenhum, não contribui). |
| `military.levelDamageBp` / `defenseMinisterBp` | Bônus aditivos: +3% por nível acima do 1; Ministro da Defesa +20% nas guerras do próprio país (Diplomacia). |
| `military.xpDamageDivisor` / `xpMin` | XP de cada golpe = dano ÷ 10, no mínimo 5 (Diplomacia). |
| `military.casualtyChancePercent` / `casualtyBp` | Depois de cada golpe, 9% de chance de perder 1% do exército principal, no mínimo 1 unidade (Diplomacia). |
| `military.lootPercent` | Saque da conquista: 30% do valor dos prédios da província (Diplomacia). |
| `military.peaceDaysAfterIndependence` | Dias de paz da província que ficou independente (Diplomacia: 5). |
| `military.autoHours` | Duração da guerra automática e da participação na operação militar (Diplomacia: 24 h). |
| `military.autoNormalMinutes` | Intervalo do automático NORMAL: ataque grátis da hora e mais um com HP, no máximo 2 por hora (Diplomacia); 30 min é a forma do Warzation de caber os 2. |
| `military.autoFocusMinutes` | Intervalo do automático FOCO TOTAL, que completa o HP com pílulas (Diplomacia: cerca de 10 min, até 7 golpes por hora com o grátis). |
| `military.operationDays` | Duração de cada operação militar da província; ao acabar, abre outra (Diplomacia: 7 dias). |
| `military.operationHitMinutes` | Um golpe por hora na operação, com o ataque grátis; se o grátis foi usado à mão, o golpe espera o próximo (Diplomacia). |
| `military.happinessTaxPercent` | Felicidade do povo (HALK HUZURU) = 100 − soma dos impostos do país × 0,2 (Diplomacia). |
| `military.happinessAttackPenalty` / `happinessDefensePenalty` | −20 por guerra em que o país ataca e −10 por guerra em que defende, contando a preparação; a revolta conta as duas (Diplomacia). |
| `military.happinessPrestigeDivisor` / `happinessPrestigeMax` | Monarquia: +1 de felicidade por 10 de prestígio da dinastia, até +10 (Diplomacia). |
| `military.happinessMajorityBonus` | Parlamentarismo: +5 quando o partido do primeiro-ministro tem mais da metade das cadeiras (Diplomacia). |
| `military.revoltBelow` | Abaixo de 50 de felicidade, qualquer cidadão abre revolta (Diplomacia). |
| `military.revoltPreparationMinutes` | Preparação da revolta (Diplomacia: 5 min; a luta dura `warHours`). |
| `military.revoltCooldownDays` | Dias sem nova revolta depois do fim de uma (Diplomacia: 3). |
| `military.revoltWarBlockHours` | Horas sem declarar guerra de conquista depois de revolta vencida (Diplomacia: 48). |
| `military.revoltMonarchyPrestige` | Revolta vencida na monarquia: com prestígio abaixo de 50 a monarquia cai e vira república (Diplomacia). |
| `military.prestigeHappyAt` / `prestigeHappyPoints` / `prestigeUnhappyBelow` / `prestigeUnhappyPenalty` | Prestígio da dinastia à noite pela felicidade: 60 ou mais dá +1; abaixo de 40 tira 2 (Diplomacia). |
| `military.independenceIndexBelow` | Declaração de independência só na província cujos quatro índices somam menos de 15 (Diplomacia; a outra porta, felicidade regional abaixo de 70, depende do imposto regional, que o Warzation ainda não tem). |
| `military.independenceSignatures` / `independenceMinLevel` / `independenceAccountDays` / `independenceDiamonds` | 3 assinaturas de quem está na província, nível 20+, conta com 14 dias ou mais, 250 diamantes cada, sem devolução (Diplomacia). |
| `military.independenceOpenHours` | A declaração fica aberta 48 h (Diplomacia). |
| `military.independencePreparationMinutes` | 5 min de preparação; a luta dura `warHours` (Diplomacia). |
| `military.independenceCooldownDays` | 3 dias sem nova declaração na província depois de uma guerra de independência (Diplomacia). |
| `military.independencePrize` | Diamantes para cada um dos 3 primeiros assinantes quando a província funda o Estado (Diplomacia: 1.000). |
| `military.independenceMottoMax` | Lema de cada assinante (Diplomacia: até 100 caracteres). |
| `military.independenceDistanceKm` / `independenceDistanceBp` | Dano cai com a distância até a província, por último: mesma província 0; até 1.000 km −10%; até 3.000 −25%; até 6.000 −40%; até 10.000 −55%; mais longe ou em viagem −70% (Diplomacia). |
| `military.startingUnits` | Exército de quem entra no mundo: 200 infantarias e 100 caças (Diplomacia). |
| `politics.announcementMax` | Tamanho do anúncio do país (Diplomacia: 500 caracteres). |
| `politics.stateSalaryPrimeMinisterPercent` / `stateSalaryPresidentPercent` | Parte do salário do Estado do primeiro-ministro e do presidente no parlamentarismo (Diplomacia: 25% e 10%, no lugar dos 35% do chefe de Estado). |
| `politics.stateSalary*Percent` | Parte do valor que cada cargo recebe por noite: governador 40% da província, chefe de Estado 35% e gabinete 25% do país (Diplomacia). |

`GET /api/v1/rules` devolve esses valores e a duração do dia em segundos.

Para testar sem esperar dias, suba o Backend com `GAME_SPEED` (ex.:
`GAME_SPEED=1440`): o dia do mundo dura 1 minuto e a temporada, 45 minutos.

### Imprensa (`press`)

| Campo | O que é |
|---|---|
| `press.articleCooldownMinutes` / `articleMinCooldownMinutes` | Espera entre artigos: 60 minutos menos a passiva Propaganda, até 30 (wiki, página Basın ve Gazeteler). |
| `press.titleMin` / `titleMax` / `bodyMin` / `bodyMax` | Título de 3 a 80 caracteres e texto de 10 a 5.000 (wiki). |
| `press.languages` | Os 17 idiomas do seletor do jogo, passados pelo usuário em 07/12/2026: turco, inglês, azeri, espanhol, árabe, indonésio, russo, português (BR), francês, italiano, alemão, coreano, híndi, japonês, malaio, romeno e polonês. |
| `press.prizeLanguages` | Os 9 que concorrem ao prêmio diário (wiki): turco, português, espanhol, árabe, indonésio, italiano, azeri, inglês e malaio. |
| `press.voteHours` | Horas em que o artigo recebe votos (wiki: 48). |
| `press.voteLevels` / `voteWeights` | Peso do voto pelo nível de quem vota (wiki: 1–4 → 1, 5–9 → 2, 10–14 → 3, 15–19 → 4, 20–29 → 5, 30–39 → 6, 40–49 → 8, 50+ → 10). |
| `press.commentMax` | Caracteres do comentário (wiki: 500). |
| `press.prizeMinChars` / `prizeDiamonds` / `prizeTopDiamonds` | Prêmio diário: 100 caracteres ou mais; 250 diamantes por idioma, 500 para o primeiro de todos (wiki). |
| `press.pageSize` | Artigos por página na lista (provisório: 20). |
| `press.newspaperMinLevel` / `newspaperCost` | Criar jornal: nível 10 e R$ 100.000 (wiki). |
| `press.newspaperNameMin` / `newspaperNameMax` / `newspaperSloganMax` | Nome de 3 a 40 caracteres e lema de até 100 (wiki). |
| `press.newspaperInviteDays` | Dias que vale o convite para a equipe (wiki: 3). |
| `press.newspaperSubscribeMinLevel` | Nível para assinar um jornal (wiki: 10). |
| `press.newspaperDailyPosts` | Textos por membro da equipe a cada dia (wiki: 1). |
| `press.newspaperChiefSlots` / `EditorSlots` / `ColumnistSlots` / `ReporterSlots` | Vagas: 1 editor-chefe, 2 editores, 2 colunistas e 2 repórteres (wiki). |
| `press.newspaperAdMinPrice` / `newspaperAdMaxPrice` | Preço do anúncio por 24 horas, fixado pelo dono: mínimo R$ 10.000 (wiki); o teto é provisório. |
| `press.newspaperAdTextMax` / `newspaperAdMaxActive` | Texto do anúncio até 200 caracteres e no máximo 3 ativos por jornal (wiki). |
| `press.newspaperAdHours` | Durações do anúncio: 24 horas ou 3 dias (wiki). O de 3 dias custa 3 vezes o preço (provisório). |
| `press.newspaperSalaryMax` | Teto do salário diário de um cargo (provisório). |
| `press.newspaperMoveCost` / `newspaperMoveSealedCost` / `newspaperMoveDays` | Mudar a sede: R$ 5.000.000, ou R$ 1.000.000 com o jornal selado, a cada 5 dias (wiki). |
| `press.partyPressMinDays` / `partyPressMaxPosts` | Imprensa do partido: o porta-voz precisa de 3 dias de filiação e publica 1 texto por dia por nível da Assessoria de Imprensa, até 5 (wiki). |
| `economy.diamondLotSize` / `diamondLotMinLevel` / `diamondLotMinBid` | Leilão de diamantes: lote de 500 a cada hora cheia (UTC), lance de nível 30+, a partir de R$ 1.000.000 (usuário). Superar é dar mais que o lance atual (provisório). |
| `economy.factoryAuctionMinFactoryLevel` / `factoryAuctionBidLevel` | Leilão de fábricas: fábrica de nível 100+, lance de nível 60+ (usuário). |
| `economy.factoryAuctionHourUtc` / `factoryAuctionPerDay` / `factoryAuctionHours` | Às 15:00 UTC, as 2 primeiras da fila vão a leilão por 24 horas (usuário). Horas de relógio, sem a velocidade do mundo. |
| `economy.factoryAuctionExtendMinutes` | Lance nos últimos 5 minutos estende o leilão em 5 minutos (usuário). |
| `economy.factoryAuctionRaisePercent` / `factoryAuctionFeePercent` | Lance novo ao menos 10% acima do atual; taxa de 5% do vendedor (usuário). |
| `economy.factoryAuctionResaleDays` / `factoryAuctionMinBidPerLevel` | A vendida volta a leilão depois de 30 dias; lance mínimo = nível × 10 diamantes (usuário; o mínimo é provisório). |
| `player.dailyTasks` | Missões diárias da página Günlük Rutinler: trabalhar 1, 3 e 5 vezes, entrar numa guerra e curtir 5 autores (nível 10+), com dinheiro, XP e diamantes; zeram às 00:00 UTC e o prêmio se resgata no mesmo dia. |
| `player.starterTasks` | As 6 tarefas de início da página Başlangıç Görevleri, em ordem, com dinheiro e diamantes (sem XP). |
| `player.xpHistoryHours` | Horas do histórico de XP do perfil (wiki: 24). |
