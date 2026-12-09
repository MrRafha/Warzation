# Guia de desenvolvimento local

Este guia prepara o ambiente para o desenvolvimento do Warzation sem Docker.

> **Atualizado em 06/12/2026.** A preparação do ambiente (Java, Node, PostgreSQL
> ou Neon, modo leve, testes e CI) continua valendo. Os roteiros de
> verificação no fim testam o modelo de mundos da Etapa A0 (ver
> `02_DIRECAO_DE_DESENVOLVIMENTO.md`). Regras do jogo em `01`, telas em `05`.
>
> **Banco local de antes da Etapa A0:** a migration `V11` apaga partidas, a sala
> de teste e os mundos criados antes dela (o cenário mudou para ter capitais).
> As contas ficam. Se o banco aplicou a antiga `V9` (comida), recrie-o.
> Mundos criados antes da `V13` mantêm a temporada que tinham; os novos não
> têm temporada (Fase A).

## Pré-requisitos

- Java 21 (JDK);
- Node.js 20 LTS ou uma versão LTS mais recente compatível com Vite, e npm;
- PostgreSQL 15 ou superior;
- Git;
- VS Code.

Confirme as versões instaladas:

```powershell
java -version
node --version
npm --version
psql --version
git --version
```

O Backend usará Java 21 com Spring Boot. O Frontend usará React, TypeScript e
Vite. O PostgreSQL e os serviços da aplicação serão executados localmente.

## Configuração do PostgreSQL

Crie um banco e um usuário dedicados ao desenvolvimento:

```sql
CREATE USER warzation_dev WITH PASSWORD 'defina-uma-senha-local';
CREATE DATABASE warzation OWNER warzation_dev;
```

Não reutilize senhas de produção nem publique a senha em arquivos rastreados.
O serviço do PostgreSQL deve estar iniciado antes do Backend.

## Alternativa: banco no Neon

Para não rodar o PostgreSQL na sua máquina, use um banco gratuito no
[Neon](https://neon.com). É PostgreSQL normal: o Backend, o Flyway e as
migrations funcionam sem mudança, só a conexão é diferente.

1. Crie um projeto no Neon na região **AWS South America (São Paulo)**
   (`aws-sa-east-1`). A região não muda depois de criada.
2. Em **Connect**, escolha a conexão **direta**: o host **sem** `-pooler` no
   nome. A conexão com pooler usa PgBouncer em modo transação, que não combina
   bem com o driver JDBC e com o Flyway.
3. Monte a URL JDBC a partir do host e do banco mostrados pelo Neon:

   ```text
   jdbc:postgresql://ep-exemplo-123456.sa-east-1.aws.neon.tech/neondb?sslmode=require
   ```

4. Coloque URL, usuário e senha no `application-local.yml` (próxima seção) ou
   nas variáveis `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`. Nunca versione a senha.

Coisas para saber do plano gratuito:

- O banco **pausa após 5 minutos sem uso**. A primeira consulta depois disso
  o acorda em alguns centésimos de segundo, então a primeira requisição fica um
  pouco mais lenta.
- Há limite mensal de compute e de armazenamento (1 GB por projeto). Com o perfil
  `dev-leve`, o Backend não segura conexões ociosas e o banco pode pausar
  enquanto você não está usando.
- Para testar algo sem bagunçar seus dados, crie um **branch** do banco no
  Neon e aponte a URL para ele.

Os testes automatizados não usam o Neon: rodam com H2, e o CI tem o próprio
PostgreSQL.

## Configuração local

### Backend

Configure o Maven localmente e confirme:

```powershell
mvn -version
```

Depois copie:

```powershell
Copy-Item Backend\src\main\resources\application-local.example.yml `
  Backend\src\main\resources\application-local.yml
```

Edite `application-local.yml` com a conexão do banco (PostgreSQL local ou
Neon). Esse arquivo é ignorado pelo Git.

### Frontend

Copie o arquivo de exemplo:

```powershell
Copy-Item Frontend\.env.example Frontend\.env
```

`VITE_API_BASE_URL` e `VITE_WS_URL` são obrigatórias: sem elas a tela inicial
avisa qual variável falta. Ajuste os valores somente se as portas locais forem
alteradas. O arquivo `.env` também é ignorado pelo Git.

Para testar sem esperar horas, defina `GAME_SPEED` antes de subir o
Backend (ex.: `$env:GAME_SPEED = "1440"` no PowerShell): todos os prazos ficam
1440 vezes mais rápidos. Hoje isso vale para a virada do dia (com 1440, o dia
dura 1 minuto), a regeneração do HP, a espera das pílulas e a viagem; nas
próximas etapas vale também para upgrades, eleições e guerras. O padrão é 1 e
o máximo, 86400.

Se o Frontend rodar em outra origem (outra porta ou `127.0.0.1`), libere-a no
Backend com a variável `CORS_ALLOWED_ORIGINS`, separando várias origens por
vírgula. Coringas (`*`) não são aceitos.

## Executar as aplicações

```powershell
# Backend
Set-Location Backend
mvn spring-boot:run

# Frontend, em outro terminal
Set-Location Frontend
npm install
npm run dev
```

### Modo leve (pouca memória)

O `mvn spring-boot:run` mantém duas JVMs abertas (o Maven e o Backend). Em
máquinas mais modestas, use o script do perfil `dev-leve`, que compila uma vez
e roda só o Backend, com memória limitada:

```powershell
# Backend (Windows)
.\Backend\scripts\dev-leve.ps1              # compila e sobe
.\Backend\scripts\dev-leve.ps1 -SkipBuild   # sobe o jar já compilado
.\Backend\scripts\dev-leve.ps1 -MaxMemory 512m
```

```bash
# Backend (Linux/macOS)
Backend/scripts/dev-leve.sh [--skip-build] [--max-memory 512m]
```

O script ativa os perfis `local,dev-leve`, então usa a conexão do
`application-local.yml`. O que muda no modo leve:

| Ajuste | Efeito |
|---|---|
| `-Xmx384m`, `-XX:+UseSerialGC` | heap limitada e coletor de lixo mais leve |
| `-XX:TieredStopAtLevel=1` | menos CPU e memória para compilação JIT; sobe mais rápido |
| `spring.main.lazy-initialization` | cria componentes só quando usados; cenário e jogadores continuam validados no startup |
| pool de até 3 conexões, nenhuma ociosa | menos memória e banco serverless livre para pausar |
| até 20 threads no Tomcat | suficiente para desenvolvimento |

Se aparecer `OutOfMemoryError`, aumente com `-MaxMemory 512m`. O CI sobe o
Backend com essas mesmas opções no smoke com PostgreSQL.

O Backend aplica as migrations Flyway ao iniciar. Se o PostgreSQL estiver
parado, o banco não existir ou as credenciais estiverem incorretas, o startup
para com um bloco `APPLICATION FAILED TO START` que explica a causa e lista o
que conferir; corrija a configuração e execute novamente.

## Executar testes

Backend:

```powershell
Set-Location Backend
mvn test
```

Os testes usam o perfil `test` e um banco H2 em memória. Para validar a conexão
real com PostgreSQL, inicie o serviço, configure `DB_URL`, `DB_USERNAME` e
`DB_PASSWORD` e execute:

```powershell
Set-Location Backend
$env:SPRING_PROFILES_ACTIVE = "local"
mvn test
```

Frontend:

```powershell
Set-Location Frontend
npm test
```

O teste de integração da API grava e lê metadata usando a camada de
persistência. A migration PostgreSQL é aplicada automaticamente no perfil
local.

## Integração contínua

Todo push na `main` e todo pull request rodam `.github/workflows/ci.yml`:

- **Backend (testes):** `mvn verify`, com o H2 do perfil `test`;
- **Backend (smoke com PostgreSQL):** sobe a aplicação contra um PostgreSQL 16,
  abre um mundo com dois jogadores, reinicia e confere persistência,
  idempotência e a virada do dia
  (`.github/scripts/postgres-smoke.sh`);
- **Dados do mapa:** valida os cenários de `Backend/data/scenarios`
  (`tools/mapdata/validate_scenario.py`);
- **Frontend (testes e build):** `npm ci`, `npm test` e `npm run build`.

Um PR só deve ser mergeado com todos os jobs verdes.

## Contratos da API e do WebSocket

Rotas, formato de erro, comandos e mensagens do WebSocket estão em
[03_ARQUITETURA_E_STACK.md](./03_ARQUITETURA_E_STACK.md).

## Roteiros de verificação

### Contas

Cada jogador cria a própria conta na tela de entrada (aba **Criar conta**: nome,
e-mail e senha). Para testar dois jogadores na mesma máquina, use dois
navegadores ou uma janela anônima: o login fica em `localStorage`, que as abas
do mesmo navegador compartilham.

Senha esquecida: o pedido aparece no painel do admin (`/admin`, seção
**Contas**), que gera uma senha provisória. Na mesma seção dá para ligar e-mail
e senha a uma conta antiga dos jogadores de teste (`jogador-1`, `jogador-2`).

### Mundo com dois jogadores (portão da Etapa A0)

1. Suba o Backend (com `GAME_SPEED=1440`, se quiser
   ver o dia do mundo andar a cada minuto) e o Frontend.
2. Abra `http://localhost:5173` em dois navegadores (ou um normal e uma
   janela anônima) e crie uma conta em cada um.
3. Abra o mundo como admin (só o admin abre mundo, Docs/06, E1). Defina
   `ADMIN_TOKEN` antes de subir o Backend, abra `http://localhost:5173/admin`,
   digite o token e clique em **Abrir mundo**. O token fica guardado só na aba.
   Sem o painel, a mesma rota responde pelo PowerShell:

   ```powershell
   $id = [guid]::NewGuid().ToString()
   Invoke-RestMethod -Method Post http://localhost:8080/api/v1/admin/worlds `
     -Headers @{ "X-Admin-Token" = $env:ADMIN_TOKEN } -ContentType "application/json" `
     -Body "{`"commandId`":`"$id`",`"scenarioId`":`"nordeste-teste`"}"
   ```

4. Nos dois navegadores, clique em **Entrar no jogo**. O servidor põe cada jogador
   no mundo aberto, na província de menos jogadores (o primeiro em São Luís,
   o segundo em Imperatriz), com a cidadania do dono dela. Na primeira
   entrada, o jogo pede a classe antes do resto.
5. Clique numa província para ver o país dono no painel.
6. Reinicie o Backend: as abas mostram "reconectando..." e voltam sozinhas com
   o mesmo estado. Recarregar a página abre direto o mundo ativo.
7. **Sair do mundo** volta ao lobby e libera a conta para outro mundo.

A lista de mundos se atualiza sozinha a cada 10 s. Os testes automatizados
equivalentes são `WorldControllerTests`, `WorldRealtimeTests` e
`WorldPersistenceAfterRestartTests`, e no Frontend `WorldLobby.test.tsx` e
`WorldScreen.test.tsx`.

### Persistência após reinicialização

Com o Backend rodando (PowerShell):

```powershell
$conta = @{ name = "Jogador Um"; email = "um@local.test"; password = "senha-local-1" } | ConvertTo-Json
$token = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/register `
  -ContentType "application/json" -Body $conta).token
# Na segunda vez, a conta já existe: use /api/v1/auth/login com email e password.
$auth = @{ Authorization = "Bearer $token" }
$abrir = @{ commandId = [guid]::NewGuid().ToString(); scenarioId = "nordeste-teste" } | ConvertTo-Json
$mundo = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/worlds `
  -ContentType "application/json" -Headers $auth -Body $abrir).world.id
$entrar = @{ commandId = [guid]::NewGuid().ToString(); countryId = "PI" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/worlds/$mundo/join" `
  -ContentType "application/json" -Headers $auth -Body $entrar
Invoke-RestMethod "http://localhost:8080/api/v1/worlds/$mundo"
```

1. Anote `players` e `clock.daysProcessed`.
2. Pare o Backend (`Ctrl+C`) e inicie de novo com `mvn spring-boot:run`.
3. Rode de novo `Invoke-RestMethod "http://localhost:8080/api/v1/worlds/$mundo"`:
   os jogadores são os mesmos, e com `GAME_SPEED` alto `daysProcessed` continua
   subindo (até 3 viradas perdidas são recuperadas na volta).
4. Reenvie o mesmo `$entrar` (com `-Headers $auth`): a resposta vem com
   `status: DUPLICATE` e o mundo não ganha jogador nem evento.
5. Consulte `http://localhost:8080/api/v1/worlds/$mundo/events` para ver o
   histórico gravado.

Os testes automatizados equivalentes são `WorldPersistenceAfterRestartTests` e
`DayClockRestartTests`, que sobem a aplicação mais de uma vez sobre o mesmo
banco H2 em arquivo. O CI faz o mesmo contra um PostgreSQL real
(`.github/scripts/postgres-smoke.sh`).

## Problemas comuns

### Porta ocupada

Verifique qual processo usa uma porta:

```powershell
Get-NetTCPConnection -LocalPort 8080 -ErrorAction SilentlyContinue
Get-NetTCPConnection -LocalPort 5173 -ErrorAction SilentlyContinue
```

Altere a porta do serviço responsável e atualize as URLs do Frontend.

### Falha de conexão com PostgreSQL

Confirme que:

1. o serviço do PostgreSQL está em execução;
2. o banco `warzation` existe;
3. usuário, senha, host e porta estão corretos;
4. `application-local.yml` foi criado a partir do exemplo;
5. nenhuma variável de ambiente está sobrescrevendo a configuração.

### Dependências não encontradas

Verifique Java, Node.js, npm e PostgreSQL com os comandos da seção de
pré-requisitos. Depois execute novamente o comando da aplicação correspondente.

## Segurança local

- Nunca versione `.env`, `application-local.yml` ou senhas.
- Use somente credenciais locais nos exemplos.
- Não coloque tokens ou credenciais em issues, README ou logs.
