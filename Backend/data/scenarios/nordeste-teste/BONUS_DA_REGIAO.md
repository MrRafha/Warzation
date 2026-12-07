# Bônus da região no mapa do Nordeste

No Diplomacia, cada região tem um bônus fixo por tipo de fábrica, de 3% a 20%,
mostrado no card "bônus de recursos da região". Ele soma ao turno sobre o
subtotal (`Docs/01`, seção 5.1). O mapa do Warzation é próprio, então os
valores do original não servem: cada província recebe o seu bônus pela
vocação econômica real da região que ela cobre. Os valores ficam em
`scenario.json`, campo `factoryBonus` de cada província.

## Valores (%)

| Província | Diamante (dinheiro) | Couro | TRM | Petróleo | Ouro |
|---|---|---|---|---|---|
| São Luís | 13 | 14 | 3 | 3 | 16 |
| Imperatriz | 11 | 20 | 3 | 3 | 3 |
| Caxias | 10 | 16 | 3 | 12 | 3 |
| Parnaíba | 3 | 3 | 3 | 3 | 3 |
| Teresina | 10 | 6 | 3 | 3 | 3 |
| Floriano | 13 | 13 | 10 | 3 | 3 |
| Fortaleza | 17 | 11 | 3 | 7 | 3 |
| Sobral | 10 | 10 | 12 | 3 | 3 |
| Juazeiro do Norte | 9 | 17 | 3 | 3 | 3 |
| Natal | 13 | 9 | 14 | 3 | 14 |
| Mossoró | 10 | 10 | 3 | 20 | 3 |
| João Pessoa | 12 | 4 | 3 | 3 | 3 |
| Campina Grande | 8 | 10 | 10 | 3 | 3 |
| Patos | 7 | 11 | 3 | 3 | 3 |
| Recife | 18 | 5 | 3 | 3 | 3 |
| Caruaru | 12 | 15 | 3 | 3 | 3 |
| Petrolina | 9 | 14 | 12 | 3 | 3 |
| Maceió | 13 | 7 | 8 | 10 | 3 |
| Arapiraca | 9 | 11 | 3 | 3 | 3 |
| Aracaju | 11 | 8 | 16 | 16 | 3 |
| Itabaiana | 6 | 10 | 3 | 3 | 3 |
| Salvador | 20 | 20 | 16 | 20 | 20 |
| Vitória da Conquista | 17 | 20 | 20 | 3 | 8 |
| Barreiras | 13 | 18 | 3 | 3 | 3 |

## Método

Cada província cobre os municípios listados em `municipalities.json`
(códigos do IBGE). Os dados reais foram somados por província.

- **Diamante (fábrica que rende dinheiro):** PIB municipal de 2023 (IBGE,
  tabela SIDRA 5938), somado por província e convertido para 3% a 20% em
  escala logarítmica (o menor PIB fica com 3%, o maior com 20%). Mais 3
  pontos onde houve garimpo histórico de diamante: Chapada Diamantina
  (Lençóis, Mucugê, Andaraí, na província de Vitória da Conquista), desde
  1844, e Gilbués (província de Floriano).
- **Couro:** rebanho de 2025 (IBGE, Pesquisa da Pecuária Municipal, tabela
  SIDRA 3939): bovinos + 1/4 de caprinos e ovinos (o couro de um bode ou
  carneiro vale cerca de um quarto do de um boi; peso escolhido para o jogo).
  Mesma escala logarítmica. Mais 3 pontos para os polos históricos do couro:
  os curtumes de Campina Grande e o artesanato em couro do Cariri (Juazeiro do
  Norte). É a "civilização do couro" de Capistrano de Abreu: a pecuária que
  ocupou o sertão.
- **Petróleo:** campos reais, em faixas (não há produção por município no
  IBGE; a ANP publica por estado e por campo):
  - 20: Salvador (Recôncavo: Lobato, primeiro petróleo do país em 1939;
    Candeias, primeiro campo comercial em 1941; refinaria de Mataripe) e
    Mossoró (bacia Potiguar, maior produção em terra do RN; Guamaré, Macau,
    Alto do Rodrigues);
  - 16: Aracaju (Carmópolis e Siririzinho, bacia Sergipe-Alagoas);
  - 12: Caxias (gás da bacia do Parnaíba, Santo Antônio dos Lopes e Capinzal
    do Norte);
  - 10: Maceió (Pilar);
  - 7: Fortaleza (campos no mar em Paracuru);
  - 3: as demais.
- **Ouro:** minas em operação, com o ranking de CFEM 2025 (royalty da
  mineração) como apoio:
  - 20: Salvador (Jacobina, maior produtora do Nordeste; Santaluz; Teofilândia
    e Barrocas);
  - 16: São Luís (Aurizona, em Godofredo Viana, primeira fora da Bahia na
    CFEM);
  - 14: Natal (mina Borborema, em Currais Novos, primeira barra em 2025);
  - 8: Vitória da Conquista (ouro colonial de Rio de Contas, século XVIII);
  - 3: as demais.
- **TRM (terras raras e minérios):** polos minerais reais:
  - 20: Vitória da Conquista (vanádio de Maracás, único produtor do país;
    urânio e ferro de Caetité; magnesita de Brumado);
  - 16: Aracaju (potássio de Taquari-Vassouras, 100% da produção nacional;
    Rosário do Catete) e Salvador (cromo de Campo Formoso; terras raras do
    Vale do Jiquiriçá);
  - 14: Natal (scheelita de Currais Novos; pegmatitos do Seridó);
  - 12: Sobral (urânio e fosfato de Itataia, Santa Quitéria) e Petrolina
    (gipsita do Araripe, Araripina);
  - 10: Campina Grande (bentonita de Boa Vista; pegmatitos de Picuí e Pedra
    Lavrada) e Floriano (níquel de Capitão Gervásio Oliveira);
  - 8: Maceió (sal-gema);
  - 3: as demais.

**Observação de equilíbrio:** a província de Salvador cobre o Recôncavo, a
região de Feira de Santana e o norte da Bahia, e por isso fica com 20% em
quatro dos cinco tipos. É fiel aos dados, mas a concentra; se isso pesar no
jogo, o ajuste é uma melhoria da Fase B.

## Dados somados por província

| Província | PIB 2023 (R$ bilhões) | Bovinos 2025 | Caprinos + ovinos 2025 |
|---|---|---|---|
| São Luís | 73,2 | 1.925.639 | 209.536 |
| Imperatriz | 41,5 | 5.585.590 | 168.836 |
| Caxias | 34,5 | 2.811.915 | 282.821 |
| Parnaíba | 8,7 | 163.967 | 369.720 |
| Teresina | 38,7 | 270.092 | 882.131 |
| Floriano | 33,3 | 925.069 | 2.721.906 |
| Fortaleza | 165,6 | 800.935 | 1.151.096 |
| Sobral | 35,6 | 642.723 | 1.073.370 |
| Juazeiro do Norte | 31,1 | 1.545.357 | 1.506.516 |
| Natal | 68,0 | 752.683 | 395.624 |
| Mossoró | 33,7 | 743.064 | 992.671 |
| João Pessoa | 53,8 | 310.915 | 76.168 |
| Campina Grande | 24,1 | 412.544 | 689.042 |
| Patos | 19,1 | 835.736 | 965.304 |
| Recife | 190,6 | 326.951 | 128.498 |
| Caruaru | 52,6 | 1.830.031 | 1.788.102 |
| Petrolina | 27,3 | 622.517 | 5.213.105 |
| Maceió | 62,6 | 499.907 | 91.118 |
| Arapiraca | 27,1 | 985.479 | 327.217 |
| Aracaju | 43,1 | 637.675 | 101.612 |
| Itabaiana | 17,7 | 841.528 | 147.885 |
| Salvador | 278,9 | 4.082.522 | 7.778.339 |
| Vitória da Conquista | 89,4 | 5.822.154 | 532.116 |
| Barreiras | 62,8 | 3.887.369 | 2.370.799 |

## Fontes

- IBGE, API de localidades (nomes dos municípios) e SIDRA, tabelas 5938 (PIB
  dos municípios, 2023) e 3939 (efetivo dos rebanhos, 2025).
- ANP, Anuário Estatístico 2025, tabela 2.9 (produção por estado, terra e mar).
- ANM, Sumário Mineral Brasileiro 2026 (ouro; potássio de Taquari-Vassouras).
- Ranking de CFEM 2025 no Nordeste (Jacobina, Santaluz, Godofredo Viana),
  noticiado pelo Movimento Econômico.
- Governo da Bahia (vanádio de Maracás).
- Revista Pesquisa FAPESP e USP (Lobato, 1939; Candeias, 1941).
- Capistrano de Abreu, *Capítulos de História Colonial* (1907), "civilização do
  couro".
- Os demais polos (Caetité, Brumado, Itataia, Araripe, Seridó, Boa Vista,
  Capitão Gervásio Oliveira, Campo Formoso, sal-gema de Maceió, Chapada
  Diamantina, Gilbués, Rio de Contas) são casos conhecidos da geologia e da
  história do Nordeste e estão citados nos relatórios do Serviço Geológico do
  Brasil e da ANM; vale conferir os números se o bônus de algum deles mudar.
