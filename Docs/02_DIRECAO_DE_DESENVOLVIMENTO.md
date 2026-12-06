# WARZATION — DIREÇÃO DE DESENVOLVIMENTO

**Versão:** 2.1  
**Última atualização:** 15 de novembro de 2026  
**Status:** Direção de execução consolidada.  
**Documentos de referência:** `01_CONTEXTO_DO_PROJETO.md` (regras) e `03_ARQUITETURA_E_STACK.md` (arquitetura)

Este documento transforma a visão do jogo em um plano de execução. Ele define os marcos de entrega, o escopo do protótipo técnico, o escopo da primeira versão completa jogável, os critérios de aceitação e as prioridades para a equipe.

> **Aviso (06/12/2026):** as eras e a interface rica descritas aqui foram
> substituídas por `05_PIVO_SISTEMAS_ESTILO_DIPLOMACIA.md`. Este documento será revisado.

---

## 1. Objetivo do desenvolvimento

Construir um jogo de estratégia multiplayer para navegador no qual o ciclo principal seja:

**escolher uma nação → desenvolver províncias → produzir e distribuir recursos → pesquisar tecnologias → recrutar e movimentar exércitos → disputar território e abastecimento → negociar, cercar e vencer.**

O desenvolvimento será dividido em dois marcos distintos:

1. **Protótipo técnico inicial:** validar a fundação do mundo persistente usando um recorte de mapa, dois jogadores e conteúdo funcional das Eras Antiga e Medieval.
2. **Primeira versão completa jogável (MVP jogável):** entregar o cenário das Américas, 50–60 províncias, 3–6 jogadores, todas as mecânicas fundamentais e as quatro eras com conteúdo reduzido e balanceado para partidas de 7–14 dias.

Não se deve confundir o protótipo técnico com a versão completa do MVP.

### 1.1 Princípios de desenvolvimento

- **Servidor autoritativo:** o cliente envia ordens; o servidor valida e decide o estado oficial.
- **Tempo persistente:** eventos continuam avançando sem jogadores conectados.
- **Dados configuráveis:** custos, tempos, atributos, produção e limiares ficam em dados/configurações.
- **Sistemas desacoplados:** mapa, economia, pesquisa, movimento, combate, logística, diplomacia e mercado possuem responsabilidades claras.
- **Escopo progressivo:** validar sistemas essenciais antes de expandir o conteúdo.
- **Fidelidade cartográfica:** preservar fronteiras reais/reconhecíveis; balancear recursos e condições iniciais sem inventar fronteiras.
- **Rastreabilidade:** eventos importantes geram registros e relatórios compreensíveis.

---

## 2. Escopo da primeira versão completa jogável (MVP jogável)

Esta é a entrega de produto a ser considerada quando a equipe disser que o MVP está pronto para teste fechado.

| Sistema | Escopo obrigatório |
|---|---|
| **Cenário** | Américas: América do Norte, Central e do Sul. |
| **Mapa** | Aproximadamente 50–60 províncias; fronteiras realistas/reconhecíveis; geografia e conexões fixas. |
| **Nações** | 3–6 jogadores escolhem nações predefinidas. Cada nação começa com capital e duas províncias próximas. |
| **Força inicial** | Duas unidades de infantaria básica em cada uma das três províncias iniciais: seis unidades por jogador. Estoques e força inicial equilibrados. |
| **Neutros** | Províncias não escolhidas podem começar neutras, com pequenas guarnições e sem edifícios ou estradas. Sem IA econômica completa. |
| **Construção** | Três espaços por província comum e quatro por capital; todas começam vazias; sem níveis individuais de edifícios. |
| **Recursos** | Comida e pedra na Antiga; metal a partir da Medieval; dinheiro e petróleo a partir da Industrial. |
| **Economia** | Estoques por província, demanda alimentar fixa por província, consumo de comida por tropas e abastecimento automático de comida. |
| **Mercado** | Mercado global com pedidos de compra/venda, escambo e taxa de 15% enquanto a moeda não estiver desbloqueada. |
| **Construções** | Fazenda, Celeiro, Mina, Porto, Curral, Acampamento, Biblioteca e Banco, cada uma disponível na era apropriada; o uso específico do Porto no MVP precisa ser detalhado. |
| **Tecnologia** | Quatro eras com evolução individual, uma pesquisa ativa por jogador e marcos de construção que concedem bônus únicos de 50% em pesquisas relacionadas. |
| **Militar** | Corpo a corpo, ranged, cavalaria e cerco; recrutamento em Acampamentos; movimento em tempo real. |
| **Combate** | Automático, em rodadas, com composição, atributos, terreno, fortificações, tecnologias e abastecimento; reforços podem chegar. |
| **Estradas** | Construídas sobre conexões entre províncias; aumentam deslocamento e capacidade/velocidade de abastecimento; podem ser danificadas ou destruídas. |
| **Logística** | Lente de abastecimento com setas, excedentes, déficits, prioridades, múltiplos fornecedores e rotas alternativas. No MVP, transporte automático de recursos limita-se à comida. |
| **Pilhagem e cercos** | Saque, sabotagem, interrupção de rotas, consumo de reservas, desgaste e rendição gradual. |
| **Diplomacia** | Paz, pacto de não agressão, aliança, acesso militar e acordo comercial. |
| **Vitória** | Dominação com 60% de todas as províncias ou vitória diplomática compartilhada. |
| **Persistência** | Mundo continua ativo offline; construções, pesquisas, produção, viagens e ordens permanecem registradas. |
| **Duração** | Partidas planejadas para 7–14 dias. |
| **Interface** | Mapa, província, recursos, construções, pesquisa, exércitos, lente de abastecimento, mercado, diplomacia e relatórios. |

### 2.1 Eras na versão completa

A primeira versão completa jogável deve incluir as quatro eras:

1. Antiga;
2. Medieval;
3. Industrial;
4. Moderna.

O conteúdo de cada era pode ser reduzido para caber em uma partida de 7–14 dias. A estrutura tecnológica deve suportar as quatro eras, mas não é necessário produzir uma grande quantidade de unidades, edifícios e pesquisas por era.

O Banco, dinheiro e petróleo pertencem à fase Industrial. Metalurgia pertence à Medieval. A infraestrutura de unidades aéreas da Era Moderna ainda precisa ser detalhada; não presumir que Aeroporto esteja aprovado como construção.

### 2.2 Conteúdo explicitamente fora do MVP

Não implementar na primeira versão completa, salvo decisão futura:

- transporte comercial físico com comboios terrestres ou embarcações;
- saque/interceptação de comboios comerciais;
- simulação de navios mercantes e rotas comerciais físicas;
- guerra naval complexa e combate naval próprio;
- IA que administre uma civilização completa;
- população simulada individualmente;
- deterioração automática de recursos;
- níveis ou melhorias individuais de edifícios;
- controle tático individual dos soldados durante o combate;
- editor de mapas ou geração procedural do cenário;
- aplicativo móvel nativo;
- vitória econômica separada;
- sistemas políticos/governamentais extensos e eventos aleatórios complexos.

O mercado global e a diplomacia comercial simplificada substituem o transporte físico durante o MVP.

---

## 3. Protótipo técnico inicial

### 3.1 Objetivo

Provar que o servidor consegue manter um mundo persistente e que economia, tecnologia, movimento, combate e abastecimento funcionam juntos antes da produção completa do conteúdo.

### 3.2 Escopo mínimo

- mapa de teste do Nordeste com 24 províncias: cada estado dividido em 2–3 regiões nomeadas por suas principais cidades, para que a disputa por um estado seja tática;
- dois jogadores de teste;
- recorte funcional das Eras Antiga e Medieval;
- dados de terreno, depósitos e adjacências;
- províncias com espaços de construção e estoques locais;
- produção de comida, pedra e metal conforme os requisitos da era;
- Fazenda, Mina, Celeiro, Acampamento e Biblioteca em versão inicial;
- uma pesquisa ativa por jogador;
- infantaria básica e ao menos uma categoria adicional para validar o sistema de unidade;
- movimento em tempo real pelo grafo;
- combate automático simplificado;
- abastecimento alimentar básico;
- persistência offline e sincronização de dois clientes.

O protótipo poderá usar dados de mapa reduzidos ou simplificados para validar as regras. Ele não substitui o trabalho cartográfico necessário ao cenário definitivo das Américas.

### 3.3 Critérios de saída do protótipo

- Dois clientes veem o mesmo estado territorial.
- Uma ordem enviada por um cliente é validada pelo servidor e refletida no outro.
- Construções e pesquisas concluem com base no tempo do servidor.
- Produção e consumo são atualizados sem o navegador aberto.
- Exércitos percorrem conexões válidas e chegam ao destino.
- Um combate básico é resolvido pelo servidor.
- O estado sobrevive ao reinício do servidor sem duplicação de recursos, ordens ou resultados.

---

## 4. Regras do jogo

As regras de mapa, nações, construções, economia, mercado, tecnologia, militar, combate, logística, cercos, diplomacia, vitória e tempo estão em `01_CONTEXTO_DO_PROJETO.md`. Este documento não as repete; os critérios de aceitação da seção 7 verificam essas regras.

---

## 5. Arquitetura

Módulos de domínio, modelo orientado a dados, tempo/idempotência, segurança e comunicação estão em `03_ARQUITETURA_E_STACK.md`.

---

## 6. Sequência recomendada de desenvolvimento

As fases abaixo representam entregas verificáveis. A equipe pode trabalhar em paralelo quando as dependências estiverem claras, mas deve manter os critérios de saída.

### Fase 0 — Especificação e mapa de teste

**Entregas:**
- mapa de teste do Nordeste com 24 províncias (`Backend/data/scenarios/nordeste-teste`);
- cidades, terrenos, depósitos e adjacências;
- modelo inicial de província e nação;
- protótipo visual para selecionar uma província;
- conjunto inicial de dados configuráveis.

**Saída:** equipe valida como o mapa é representado e como conexões são consultadas.

### Fase 1 — Mundo persistente e multiplayer

**Entregas:**
- criação e entrada em partida;
- dois jogadores de teste;
- nações e propriedade inicial;
- servidor autoritativo;
- armazenamento persistente;
- sincronização e registro de eventos.

**Saída:** dois clientes veem o mesmo mundo e mudanças persistem após desconexão/reinício.

### Fase 2 — Economia, armazenamento e construções

**Entregas:**
- comida, pedra e depósitos de metal;
- produção horária e consumo;
- estoque local por província;
- demanda alimentar fixa;
- Celeiro e capacidade local;
- espaços 3/4 e validação de terreno/depósito;
- construção temporizada;
- Fazenda, Celeiro, Mina, Curral, Acampamento e Biblioteca.

**Saída:** uma província pode ser desenvolvida e seu saldo permanece correto offline. Nenhum edifício começa instalado.

### Fase 3 — Pesquisa e progressão tecnológica

**Entregas:**
- árvore do recorte Antigo/Medieval para o protótipo;
- uma pesquisa ativa por jogador;
- desbloqueios;
- Biblioteca acelerando pesquisa;
- Metalurgia na Era Medieval;
- marcos únicos de 50% associados a construções;
- persistência de conclusão offline.

**Saída:** jogadores progridem individualmente, sem repetir bônus de marco.

### Fase 4 — Exércitos, movimentação e combate

**Entregas:**
- unidades de corpo a corpo, ranged, cavalaria e cerco, gradualmente;
- Acampamento e recrutamento;
- duas infantarias básicas por província inicial;
- exércitos compostos;
- movimento pelo grafo e tempos reais;
- combate automático em rodadas;
- chegada de reforços e relatórios.

**Saída:** uma guerra básica funciona sem controle tático individual.

### Fase 5 — Estradas, abastecimento e cercos

**Entregas:**
- estradas em conexões;
- velocidade e capacidade de estrada;
- distribuição automática de comida;
- cálculo de excedentes, déficits e rotas alternativas;
- prioridades de abastecimento;
- lente de rotas com setas e estados;
- dano, destruição e reparo de estradas;
- pilhagem;
- reservas, isolamento, desgaste e rendição.

**Saída:** é possível interromper o abastecimento, visualizar por quê, criar alternativas e vencer uma disputa por logística.

### Fase 6 — Diplomacia, mercado e condições de vitória

**Entregas:**
- paz, pacto de não agressão, aliança, acesso militar e acordo comercial;
- mercado global de compra/venda;
- escambo com taxa de 15% antes do desbloqueio da moeda;
- pedidos e aceite de negociações;
- vitória por 60% das províncias;
- vitória diplomática compartilhada;
- eliminação e modo espectador.

**Saída:** uma partida pode terminar por dominação ou coalizão diplomática estável.

### Fase 7 — Conteúdo completo das Américas e quatro eras

**Entregas:**
- mapa definitivo com 50–60 províncias;
- fronteiras, cidades, terrenos, depósitos e conexões validados;
- nações predefinidas e posições iniciais equilibradas;
- conteúdo reduzido das quatro eras;
- Banco, dinheiro e petróleo na Era Industrial;
- conteúdo necessário da Era Moderna, após definição da infraestrutura aérea;
- Porto e conexões marítimas conforme sua função aprovada;
- configuração para 3–6 jogadores.

**Saída:** o jogo contém todo o cenário e a progressão previstos para a primeira versão completa.

### Fase 8 — Balanceamento e teste fechado

**Entregas:**
- custos, produção, consumo, velocidades, durações e limiares ajustados;
- partidas completas de 7–14 dias;
- tutorial/ajuda mínima;
- relatórios e tratamento de desconexão;
- testes de estabilidade, exploração e abuso;
- revisão de documentação e implantação.

**Saída:** grupo de 3–6 jogadores consegue iniciar, jogar e concluir uma partida persistente sem intervenção manual da equipe.

---

## 7. Critérios de aceitação por sistema

### 7.1 Mapa e nações

- O cliente seleciona uma província e exibe nome, cidade principal, dono, terreno, depósitos, espaços, construções, estoque e conexões.
- Fronteiras e adjacências são idênticas para todos os jogadores.
- Movimento para uma conexão inexistente é rejeitado.
- Nenhuma província começa com edifícios ou estradas.
- Uma nação começa com capital e duas províncias próximas.
- Cada província inicial contém duas infantarias básicas.
- O total e a força inicial são iguais entre nações.

### 7.2 Economia e construções

- Produção/consumo são calculados com jogador offline.
- Estoques são associados a províncias.
- Demanda alimentar fixa por província é aplicada corretamente.
- Celeiro aumenta capacidade local de comida.
- O servidor impede gastos acima do estoque.
- O servidor valida terreno, depósito, tecnologia e espaço.
- Construções comuns ocupam um dos três espaços; capitais possuem quatro.
- Não existem níveis de edifício no MVP.
- Uma construção não termina antes ou depois do prazo persistido por divergência do relógio do cliente.

### 7.3 Mercado

- Jogadores conseguem publicar pedidos/ofertas de compra e venda.
- Escambo funciona sem recurso monetário.
- A taxa de 15% é aplicada de forma consistente e exibida antes da confirmação.
- A cobrança em bens é registrada e não pode ocorrer duas vezes.
- Nenhuma mercadoria exige navio ou comboio no MVP.

### 7.4 Tecnologia

- O jogador conhece os pré-requisitos e efeitos de cada pesquisa.
- Apenas uma pesquisa fica ativa por jogador.
- Biblioteca altera a velocidade conforme regra configurada.
- Primeira construção de uma categoria concede o marco uma única vez.
- O marco concede 50% de bônus na pesquisa associada.
- Metalurgia não aparece antes da Era Medieval.
- Jogadores podem estar em eras diferentes.

### 7.5 Movimento e combate

- Exército não atravessa província sem conexão válida.
- A velocidade considera a unidade mais lenta e os modificadores aprovados.
- Movimento continua offline.
- Combate é calculado no servidor em rodadas.
- Reforços podem chegar e entrar conforme regra definida.
- O relatório explica perdas e modificadores relevantes.

### 7.6 Logística e cerco

- O sistema identifica excedente e déficit alimentar.
- O jogador configura prioridades.
- A lente mostra setas, fontes, destinos e rotas interrompidas.
- Mais de uma fonte pode abastecer um destino.
- O sistema encontra rota alternativa quando possível.
- Estrada aumenta velocidade/capacidade e pode ser danificada, destruída e reparada.
- Danificar uma estrada não isola automaticamente uma cidade se existir rota alternativa válida.
- Reservas locais e Celeiros influenciam a resistência.
- Rendição exige condições e tempo configuráveis.

### 7.7 Diplomacia e vitória

- Tratados exigem proposta/aceite conforme tipo.
- Estados, duração e histórico dos tratados são visíveis.
- Mercado e negociação funcionam com taxa de 15% no escambo.
- Dominação exige 60% de todas as províncias, com arredondamento para cima.
- Vitória diplomática exige todos os jogadores não eliminados na mesma coalizão, aceite formal e estabilidade pelo período configurado.
- Perder a capital não elimina.
- Perder todas as províncias elimina e habilita espectador.

### 7.8 Persistência

- Desconectar e reconectar não duplica nem perde recursos.
- Reiniciar o servidor não apaga a partida.
- Construções, pesquisas e movimentos continuam offline.
- Um evento processado novamente não duplica seus efeitos.
- O estado final de batalhas e negociações é consistente entre clientes.

---

## 8. Estratégia de testes

### 8.1 Testes funcionais

- **Mapa:** geometrias, fronteiras, adjacência, terrenos, depósitos e acesso costeiro.
- **Nações:** capital, duas províncias próximas, estoques e seis unidades iniciais.
- **Economia:** produção, demanda fixa, consumo militar, capacidade, custos e concorrência.
- **Construções:** espaços 3/4, terreno, depósito, tecnologia, conclusão e ausência de níveis.
- **Tecnologia:** pré-requisitos, eras individuais, Biblioteca e marcos únicos.
- **Mercado:** pedidos concorrentes, escambo, taxa, cancelamento, aceite e duplicidade.
- **Movimento:** rotas, velocidade, chegada offline e mudança de propriedade.
- **Combate:** composição, modificadores, rodadas, reforços e relatório.
- **Logística:** fornecedores, prioridades, capacidade, rotas alternativas e interrupções.
- **Cerco:** reservas, desgaste, contrajogo, rendição e reabertura de rota.
- **Diplomacia:** proposta, aceite, expiração, dissolução e vitória compartilhada.
- **Persistência:** queda/reinício do servidor, reconexão, idempotência e concorrência.

### 8.2 Testes de abuso

- tentar construir sem tecnologia, terreno ou espaço;
- enviar ordens simultâneas que gastem o mesmo estoque;
- recrutar unidade antiga exigindo metal indevidamente;
- aplicar o mesmo marco tecnológico mais de uma vez;
- publicar ordens de mercado com estoque insuficiente;
- explorar taxas ou cancelar ordens para duplicar bens;
- tentar movimentar exército por conexão inexistente;
- danificar repetidamente estrada para contornar custos/limites;
- interromper rota durante deslocamento ou cerco;
- tentar render uma cidade enquanto ainda existe abastecimento válido;
- formar/dissolver coalizões repetidamente para explorar a vitória diplomática;
- desconectar durante batalha, cerco ou conclusão de construção;
- abrir múltiplas abas e enviar ordens concorrentes.

---

## 9. Parâmetros que devem permanecer configuráveis

Não fixar diretamente no código:

- produção por recurso, terreno e edifício;
- demanda alimentar por província;
- capacidade de armazenamento e bônus de Celeiro;
- estoques iniciais por nação;
- custo e duração de construção;
- custo, consumo e duração de treinamento de unidade;
- limite máximo de 24 horas para construção e treinamento;
- velocidade por unidade, terreno e estrada;
- capacidade e condição de estradas;
- prioridade, capacidade e velocidade das rotas alimentares;
- taxa do mercado (inicialmente 15%) e forma de cobrança;
- tempo de pesquisa e bônus de marcos;
- atributos e fórmulas de combate;
- reservas, desgaste e limiar de capitulação;
- percentual de dominação (60% aprovado);
- período de estabilidade diplomática;
- ciclos de produção e atualização;
- duração e ritmo de partida (alvo de 7–14 dias).

Os parâmetros que já foram aprovados como regra — por exemplo, 60% de dominação, 15% de taxa, três/quatro espaços e limite de 24 horas para construções/treinamento — devem ter esses valores como padrão. Configurável não significa que a equipe pode alterá-los sem decisão de design.

---

## 10. Riscos e medidas preventivas

| Risco | Consequência | Medida preventiva |
|---|---|---|
| Escopo excessivo | A versão jogável não termina. | Separar protótipo técnico e MVP completo; limitar conteúdo por era. |
| Mapa desbalanceado | Algumas nações começam superiores. | Preservar fronteiras e ajustar recursos, estoques e parâmetros iniciais. |
| Fronteiras pouco fiéis | O mapa perde a identidade geográfica desejada. | Validar cartografia antes do balanceamento final. |
| Economia sem moeda nas eras iniciais | Comércio fica bloqueado. | Escambo global com taxa em bens. |
| Logística opaca | Jogador não entende por que uma cidade está sem comida. | Lente de rotas, setas, prioridades e relatório de interrupção. |
| Rotas frágeis demais | Uma única sabotagem decide uma guerra. | Rotas alternativas, mais de um fornecedor e reservas. |
| Cercos sem contrajogo | Jogador perde sem oportunidade de reagir. | Reservas, reforços, rompimento de cerco e rendição gradual. |
| Simulação temporal inconsistente | Recursos/ordens duplicados ou perdidos. | Timestamps, idempotência, eventos e testes de reinício. |
| Comércio físico no MVP | Complexidade de transporte, navios e saque atrasa entrega. | Manter mercado global simplificado; comboios são expansão futura. |
| Edifícios com muitos níveis | Microgerenciamento e excesso de entidades. | Não implementar níveis; usar expansão e bônus tecnológicos globais. |
| Vitória diplomática explorável | Aliança momentânea encerra a partida. | Aceite formal e período de estabilidade configurável. |

---

## 11. Documentação

Manter no repositório:

- `README.md` — visão rápida, estrutura e links;
- `Docs/01_CONTEXTO_DO_PROJETO.md` — regras do jogo, decisões confirmadas e lista única de pendências;
- `Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md` — escopo, fases, critérios de aceitação, testes e riscos;
- `Docs/03_ARQUITETURA_E_STACK.md` — stack, módulos, modelo de dados, persistência e segurança;
- `Docs/04_GUIA_DESENVOLVIMENTO_LOCAL.md` — instalação, execução, testes e contrato inicial da API.

Toda mudança que altere regra confirmada deve atualizar primeiro o `01_CONTEXTO_DO_PROJETO.md` e depois os critérios e testes afetados neste documento.

---

## 12. Decisões pendentes

A lista única de pendências está em `01_CONTEXTO_DO_PROJETO.md`, seção 14.2. Elas são produção de conteúdo, parâmetros ou decisões de implementação, não motivos para reabrir os pilares aprovados.

Sempre que a implementação exigir um desses valores, usar parâmetro configurável e identificá-lo como **provisório para teste**. Não alterar uma decisão aprovada por conveniência técnica sem registrar a proposta e obter validação de design.

---

## 13. Orientação final à equipe

A ordem de prioridade é:

1. provar o mundo persistente e autoritativo;
2. validar economia, construções e pesquisa;
3. validar exércitos, movimento e combate;
4. validar abastecimento, estradas e cercos;
5. validar mercado, diplomacia e vitória;
6. expandir para o mapa completo das Américas e o conteúdo reduzido das quatro eras;
7. balancear partidas completas de 7–14 dias.

**Direção central:** construir primeiro um mundo que funcione e persista; depois, a interface pela qual os jogadores o governam. A logística deve afetar de verdade o resultado das guerras, e a diplomacia deve ser uma condição de vitória viável — não apenas um chat ou uma lista de alianças.
