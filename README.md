# Warzation

[![CI](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml/badge.svg)](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml)

Jogo multiplayer de navegador, persistente, de política, economia e guerra.
Cada jogador é uma pessoa dentro de um país: trabalha, sobe habilidades, funda
partidos, disputa eleições, vota leis, escreve na imprensa e luta em guerras.

> **Princípio central:** não basta conquistar o mundo; é preciso conseguir
> governá-lo.

## Visão do produto

O jogo roda em **mundos separados com início e fim**. Cada mundo é uma
temporada de 45 dias no mapa do Nordeste, em que os 9 estados são os países e
há 24 províncias. Quem chega num mundo novo encontra o mapa aberto, e ninguém
leva vantagem mecânica de uma temporada para a outra.

O ciclo principal é:

1. entrar num mundo e escolher um país;
2. trabalhar em fábricas e subir habilidades;
3. entrar num partido e disputar eleições;
4. governar: impostos, orçamento, prédios, fronteiras e leis;
5. declarar e lutar guerras de 24 horas de dano acumulado;
6. terminar a temporada no hall da fama e recomeçar num mundo novo.

A interface é de **painéis, listas e formulários**, com um mapa SVG simples
colorido pelo país dono. Não há eras históricas nem unidades andando no mapa.

As regras estão em [01_CONTEXTO_DO_PROJETO.md](Docs/01_CONTEXTO_DO_PROJETO.md)
e o roadmap em [02_DIRECAO_DE_DESENVOLVIMENTO.md](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md).

## Princípios técnicos

- **Servidor autoritativo:** o cliente envia ordens; o servidor valida e
  decide o estado oficial.
- **Mundo persistente:** upgrades, guerras, eleições e a virada do dia
  continuam avançando sem jogadores conectados.
- **Tudo por mundo:** todo dado de jogo leva `world_id`; conta e perfil são
  globais.
- **Dados configuráveis:** mapa, custos, tempos, limites e fórmulas ficam
  separados da lógica de execução.
- **Sistemas desacoplados:** economia, habilidades, política, guerra,
  imprensa, mercado e temporada possuem responsabilidades claras.
- **Tempo e eventos idempotentes:** reinícios e reprocessamentos não podem
  duplicar custos, produção, votos, dano ou recompensas.
- **Fidelidade cartográfica:** fronteiras reais ou reconhecíveis têm prioridade;
  o balanceamento deve ser feito por recursos e condições iniciais.

## Estrutura do repositório

```text
Backend/
  pom.xml            Projeto Maven com Java 21/Spring Boot
  data/              Dados configuráveis do mundo e das regras
  src/
    application/     Casos de uso e orquestração
    config/          Configuração da aplicação
    domain/          Regras e entidades do jogo
    infrastructure/ Persistência, relógio e integrações externas
    main/resources/  Configuração e dados de execução
    realtime/        Gateway de sincronização em tempo real
  tests/             Testes do servidor e do domínio

Frontend/
  package.json       Projeto npm com React/TypeScript/Vite
  public/            Arquivos públicos e assets
  src/
    components/      Componentes visuais compartilhados
    features/        Funcionalidades organizadas por domínio
    lib/              Clientes, estado e utilitários
    styles/           Estilos globais e tokens visuais
  tests/             Testes da interface e dos fluxos

tools/
  mapdata/          Scripts que geram e validam os dados do mapa

Docs/
  01_CONTEXTO_DO_PROJETO.md         Regras do jogo e pendências
  02_DIRECAO_DE_DESENVOLVIMENTO.md  Roadmap, portões, testes e riscos
  03_ARQUITETURA_E_STACK.md         Stack, módulos e modelo de dados
  04_GUIA_DESENVOLVIMENTO_LOCAL.md  Instalação, execução e API inicial
```

## Estado atual

As regras fundamentais e a sequência de desenvolvimento estão documentadas.
A stack técnica foi definida: Java 21 com Spring Boot no backend, React com
TypeScript e Vite no frontend, PostgreSQL como banco de dados e WebSocket para
comunicação em tempo real. O desenvolvimento será feito no VS Code, com Git e
GitHub para versionamento, em instalação local sem Docker.

Os detalhes e responsabilidades da stack estão em
[03_ARQUITETURA_E_STACK.md](Docs/03_ARQUITETURA_E_STACK.md).

A fundação técnica da Sprint 1 está implementada: persistência no PostgreSQL
com Flyway, API HTTP com erros padronizados e CORS restrito, WebSocket em
`/ws` com salas, e comandos validados pelo servidor e idempotentes, que
sobrevivem a reinicializações.

A Sprint 2 entregou o mapa de teste do Nordeste (24 províncias) servido pela
API, jogadores de teste identificados, partidas com escolha de nação, posição
inicial, sincronização da partida em tempo real e histórico de eventos. Depois
vieram as regras configuráveis em `game-rules.json` e o relógio econômico
persistente.

Em 06/12/2026 o projeto mudou de direção: o jogo de partidas entre nações, com
eras e comida, deu lugar a mundos com temporada no estilo Diplomacia. A
produção e o consumo de comida (PR #39) foram revertidos. O que já existe de
partidas será migrado para o modelo de mundos na Etapa 0.

## Documentação

- [Contexto do projeto](Docs/01_CONTEXTO_DO_PROJETO.md) — fonte única das regras do jogo
- [Direção de desenvolvimento](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md) — roadmap, portões e testes
- [Arquitetura e stack](Docs/03_ARQUITETURA_E_STACK.md)
- [Guia de desenvolvimento local](Docs/04_GUIA_DESENVOLVIMENTO_LOCAL.md)
- [Análise do Diplomacia e plano de implementação](<Docs/Warzation — Análise do Diplomacia e plano de implementação.md>) — origem do pivô

## Próximo passo

Etapa 0: migrar partidas para mundos (`World`, `Player`, `Province` com
`world_id`), lobby de mundos e regras v0
([02_DIRECAO_DE_DESENVOLVIMENTO.md](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md), seção 2).
