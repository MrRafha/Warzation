# Warzation

[![CI](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml/badge.svg)](https://github.com/MrRafha/Warzation/actions/workflows/ci.yml)

Jogo de estratégia política multiplayer para navegador, persistente. Cada jogador é um cidadão de um país num mapa real: trabalha,
investe, sobe habilidades, entra num partido, vota, governa, escreve na
imprensa e luta pelas províncias. Os países são governados pelos jogadores.

> **Princípio central:** não basta conquistar o mundo; é preciso conseguir
> governá-lo.

O projeto segue três fases: **A**, um clone fiel das regras e números do
Diplomacia num mundo único; **B**, melhorias testadas uma de cada vez contra
esse clone, com métricas (a maior delas são mundos com temporada); **C**, a
apresentação dos resultados à Targan Labs. Copiamos mecânica e números; nome,
textos, artes e identidade visual são próprios.

## Ciclo principal

1. entrar num mundo e escolher um país;
2. trabalhar em fábricas, abrir as suas e negociar no mercado;
3. subir habilidades (Quartel, Técnicas de Guerra, Cientista, Suprimento);
4. entrar num partido, votar e se candidatar;
5. governar: impostos, leis, prédios, alianças;
6. escrever na imprensa e disputar a opinião;
7. recrutar unidades e lutar por províncias;
8. (Fase B) terminar a temporada no hall da fama e começar num mundo novo.

## Documentação

| Documento | Conteúdo |
|---|---|
| [`01_CONTEXTO_DO_PROJETO.md`](Docs/01_CONTEXTO_DO_PROJETO.md) | Regras do jogo (Fase A) e números do Diplomacia |
| [`02_DIRECAO_DE_DESENVOLVIMENTO.md`](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md) | Etapas, portões, critérios de aceitação, testes e riscos |
| [`03_ARQUITETURA_E_STACK.md`](Docs/03_ARQUITETURA_E_STACK.md) | Arquitetura alvo, modelo de dados, contratos e o protótipo atual |
| [`04_GUIA_DESENVOLVIMENTO_LOCAL.md`](Docs/04_GUIA_DESENVOLVIMENTO_LOCAL.md) | Como rodar e testar localmente |
| [`05_INTERFACE_E_TELAS.md`](Docs/05_INTERFACE_E_TELAS.md) | Navegação e inventário de telas |
| [Análise do Diplomacia](<Docs/Warzation — Análise do Diplomacia e plano de implementação.md>) | Plano em três fases, números levantados e pontos fracos a melhorar |

> **Pivô (06/12/2026):** o projeto deixou de ser um jogo de partidas com eras
> e movimento de tropas e passou a ser focado em sistemas, no estilo do
> Diplomacia. A Etapa A0 trocou o protótipo de partidas pelo modelo de mundos.

## Escopo da Fase A

- Mapa de teste do Nordeste com 24 províncias; os 9 estados começam como países.
- Economia com trabalho, fábricas de diamante, couro, TRM, petróleo e ouro, cotas e armazém.
- Habilidades e passivas, prédios e índices.
- Política com partidos, eleições, parlamento e gabinete.
- Guerra por dano acumulado em 24 horas, com cinco unidades e vagas no quartel.
- Imprensa com votos ponderados e mercado sem taxa.
- Missões, premium, baús e itens, como no original.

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

Etapa A0 concluída: contas, mundos (na Fase A, um só e sem fim), os 9 estados do
Nordeste como países, jogadores com cidadania que começam na capital do
estado, lobby de mundos, mapa SVG colorido por país com painel da província,
tempo real por WebSocket e virada do dia no servidor. Tudo persiste no
PostgreSQL (Flyway), com comandos idempotentes e log de eventos por mundo.

## Próximo passo

Etapa A1 do roadmap: economia. HP, pílulas, nível, viagem, fábricas, trabalho,
cotas, armazém, habilidades, passivas, prédios, índices e carreira acadêmica
estão no Backend, e o Frontend tem as telas de Início, Trabalho, Fábricas,
Habilidades, Mapa (com as ações da província) e Perfil. Detalhes em
[`02_DIRECAO_DE_DESENVOLVIMENTO.md`](Docs/02_DIRECAO_DE_DESENVOLVIMENTO.md).
