# Warzation

[![CI](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml/badge.svg)](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml)

Jogo de estratégia política multiplayer para navegador, persistente e por
temporadas. Cada jogador é um cidadão de um país num mapa real: trabalha,
investe, sobe habilidades, entra num partido, vota, governa, escreve na
imprensa e luta pelas províncias. Os países são governados pelos jogadores.

> **Princípio central:** não basta conquistar o mundo; é preciso conseguir
> governá-lo.

O jogo roda em **mundos com temporada de 45 dias**: quando um mundo abre,
todo mundo começa igual, e ninguém cai num mapa já dominado.

## Ciclo principal

1. entrar num mundo e escolher um país;
2. trabalhar em fábricas, abrir as suas e negociar no mercado;
3. subir habilidades (Quartel, Técnicas de Guerra, Cientista, Suprimento);
4. entrar num partido, votar e se candidatar;
5. governar: impostos, leis, prédios, alianças;
6. escrever na imprensa e disputar a opinião;
7. recrutar unidades e lutar por províncias;
8. terminar a temporada no hall da fama e começar num mundo novo.

## Documentação

| Documento | Conteúdo |
|---|---|
| [`01_CONTEXTO_DO_PROJETO.md`](Docs/01_CONTEXTO_DO_PROJETO.md) | Regras do jogo e números v0 |
| [`02_DIRECAO_DE_DESENVOLVIMENTO.md`](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md) | Etapas, portões, critérios de aceitação, testes e riscos |
| [`03_ARQUITETURA_E_STACK.md`](Docs/03_ARQUITETURA_E_STACK.md) | Arquitetura alvo, modelo de dados, contratos e o protótipo atual |
| [`04_GUIA_DESENVOLVIMENTO_LOCAL.md`](Docs/04_GUIA_DESENVOLVIMENTO_LOCAL.md) | Como rodar e testar localmente |
| [`05_INTERFACE_E_TELAS.md`](Docs/05_INTERFACE_E_TELAS.md) | Navegação e inventário de telas |
| [Análise do Diplomacia](<Docs/Warzation — Análise do Diplomacia e plano de implementação.md>) | Levantamento do jogo de referência que originou o pivô |

> **Pivô (06/12/2026):** o projeto deixou de ser um jogo de partidas com eras
> e movimento de tropas e passou a ser focado em sistemas, no estilo do
> Diplomacia. O código atual ainda é o protótipo de partidas; a migração é a
> Etapa 0 do roadmap.

## Escopo do beta

- Mapa de teste do Nordeste com 24 províncias; os 9 estados começam como países.
- Economia com trabalho, fábricas, aço, petróleo e eletrônicos.
- Política com partidos, eleições, parlamento e gabinete.
- Guerra por dano acumulado em 24 horas, com cinco unidades e vagas no quartel.
- Imprensa com votos ponderados e mercado sem taxa.
- Temporadas, hall da fama e premium só cosmético.

## Princípios técnicos

- **Servidor autoritativo:** o cliente envia comandos; o servidor valida e
  decide o estado oficial.
- **Tempo por prazo:** upgrades, eleições e guerras guardam o horário de fim e
  são processados mesmo sem jogadores conectados.
- **Multi-mundo por coluna:** toda tabela de jogo leva `world_id`.
- **Dados configuráveis:** mapa e regras ficam em `Backend/data`.
- **Comandos idempotentes:** reenvios nunca duplicam custo, produção ou dano.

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
  02_DIRECAO_DE_DESENVOLVIMENTO.md  Escopo, fases, aceitação e testes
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
inicial, sincronização da partida em tempo real e histórico de eventos.

## Próximo passo

Etapa 0 do roadmap: migrar o protótipo de partidas para o modelo de mundo
persistente (`World`, `Player`, `Country`, `Province` com `world_id`), com lobby
de mundos e mapa SVG colorido pelos 9 países. Detalhes em
[`02_DIRECAO_DE_DESENVOLVIMENTO.md`](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md).
