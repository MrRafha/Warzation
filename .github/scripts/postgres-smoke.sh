#!/usr/bin/env bash
# Sobe o Backend contra um PostgreSQL real, abre um mundo com dois jogadores,
# reinicia a aplicação e confere que o estado persistiu, que o reenvio não
# duplica e que a virada do dia continua sem clientes conectados.
set -euo pipefail

API=http://localhost:8080
APP_ARGS=()
# Dia do mundo de 2 s para ver a virada do dia sem esperar 24 h.
export GAME_SPEED=43200
JAR=$(ls Backend/target/*.jar | grep -v plain | head -1)
PID=""

start_backend() { # argumentos extras vão para a JVM/aplicação (ex.: perfil dev-leve)
  java "$@" -jar "$JAR" "${APP_ARGS[@]}" >> backend.log 2>&1 &
  PID=$!
  for _ in $(seq 1 60); do
    if curl -fsS "$API/api/v1/health" > /dev/null 2>&1; then
      echo "Backend no ar (pid $PID)"
      return 0
    fi
    if ! kill -0 "$PID" 2> /dev/null; then
      echo "Backend encerrou durante o startup" >&2
      return 1
    fi
    sleep 2
  done
  echo "Backend não respondeu em 120s" >&2
  return 1
}

stop_backend() {
  kill "$PID"
  wait "$PID" || true
}

expect_eq() {
  if [ "$1" != "$2" ]; then
    echo "FALHA: $3 (esperado '$2', obtido '$1')" >&2
    exit 1
  fi
  echo "ok: $3"
}

post_as() { # token, caminho, corpo -> grava resposta em /tmp/resp.json e imprime o status
  curl -sS -o /tmp/resp.json -w '%{http_code}' -H 'Content-Type: application/json' \
    -H "Authorization: Bearer $1" -d "$3" "$API$2"
}
admin_post() { # caminho, corpo -> como post_as, com o token do admin
  curl -sS -o /tmp/resp.json -w '%{http_code}' -H 'Content-Type: application/json' \
    -H "X-Admin-Token: $ADMIN_TOKEN" -d "$2" "$API$1"
}
uuid() { cat /proc/sys/kernel/random/uuid; }
auth_post() { # caminho, corpo -> como post_as, sem token
  curl -sS -o /tmp/resp.json -w '%{http_code}' -H 'Content-Type: application/json' -d "$2" "$API$1"
}
# Senha aleatória por execução, para as duas contas do smoke.
PASSWORD=$(openssl rand -hex 12)
WRONG_PASSWORD=$(openssl rand -hex 12)
days_processed() { curl -fsS "$API/api/v1/worlds/$WORLD_ID" | jq .clock.daysProcessed; }

start_backend
expect_eq "$(curl -fsS "$API/api/v1/scenarios/nordeste-teste" | jq '.scenario.provinces | length')" "24" \
  "cenário do mapa empacotado no jar e servido pela API"
expect_eq "$(curl -fsS "$API/api/v1/scenarios/nordeste-teste" | jq -r '.scenario.states[] | select(.id == "PI") | .capital')" \
  "pi-teresina" "capitais dos estados no cenário"
expect_eq "$(curl -fsS "$API/api/v1/rules" | jq '.world.seasonDays')" "45" "regras v0 empacotadas no jar"
expect_eq "$(curl -sS -o /dev/null -w '%{http_code}' "$API/api/v1/rooms/dev")" "404" "sala de teste removida"

# Contas com e-mail e senha: o cadastro devolve o token da sessão.
expect_eq "$(auth_post /api/v1/auth/register "{\"name\":\"Sem Aceite\",\"email\":\"sem@smoke.local\",\"password\":\"$PASSWORD\"}")" "400" "cadastro sem aceite dos termos recusado"
expect_eq "$(auth_post /api/v1/auth/register "{\"name\":\"Jogador Um\",\"email\":\"um@smoke.local\",\"password\":\"$PASSWORD\",\"acceptTerms\":true}")" "201" "conta 1 criada"
PLAYER_1_TOKEN=$(jq -r .token /tmp/resp.json)
expect_eq "$(auth_post /api/v1/auth/register "{\"name\":\"Jogador Dois\",\"email\":\"dois@smoke.local\",\"password\":\"$PASSWORD\",\"acceptTerms\":true}")" "201" "conta 2 criada"
PLAYER_2_TOKEN=$(jq -r .token /tmp/resp.json)
expect_eq "$(auth_post /api/v1/auth/login "{\"email\":\"um@smoke.local\",\"password\":\"$WRONG_PASSWORD\"}")" "401" "senha errada é recusada"

# Portão da Etapa 0: um mundo com duas contas em países diferentes.
# Só o admin abre mundo (Docs/06, E1).
expect_eq "$(post_as "$PLAYER_1_TOKEN" /api/v1/admin/worlds "{\"commandId\":\"$(uuid)\",\"scenarioId\":\"nordeste-teste\"}")" \
  "401" "abrir mundo sem token de admin é recusado"
expect_eq "$(admin_post /api/v1/admin/worlds \
  "{\"commandId\":\"$(uuid)\",\"scenarioId\":\"nordeste-teste\",\"name\":\"Mundo smoke\"}")" "201" "mundo aberto"
WORLD_ID=$(jq -r .world.id /tmp/resp.json)
WORLD_JOIN_BODY="{\"commandId\":\"$(uuid)\",\"countryId\":\"PI\"}"
expect_eq "$(post_as "$PLAYER_1_TOKEN" "/api/v1/worlds/$WORLD_ID/join" "$WORLD_JOIN_BODY")" "201" "jogador 1 entrou no mundo"
expect_eq "$(post_as "$PLAYER_2_TOKEN" "/api/v1/worlds/$WORLD_ID/join" \
  "{\"commandId\":\"$(uuid)\",\"countryId\":\"BA\"}")" "201" "jogador 2 entrou no mundo"
expect_eq "$(curl -fsS -H "Authorization: Bearer $PLAYER_1_TOKEN" "$API/api/v1/worlds/$WORLD_ID/me" | jq -r .location.id)" \
  "pi-teresina" "jogador começa na capital do estado"
WORLD_MAP_BEFORE=$(curl -fsS "$API/api/v1/worlds/$WORLD_ID/map")

# A virada do dia roda sem nenhum cliente conectado.
sleep 5
DAYS_BEFORE=$(days_processed)
[ "$DAYS_BEFORE" -ge 1 ] || { echo "FALHA: virada do dia parada ($DAYS_BEFORE dias)" >&2; exit 1; }
echo "ok: relógio aplicou $DAYS_BEFORE viradas do dia sem clientes conectados"
stop_backend

# Segunda subida com o perfil dev-leve e a JVM limitada, como no script local.
APP_ARGS=(--spring.profiles.active=dev-leve)
start_backend -Xmx384m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1
sleep 3
DAYS_AFTER=$(days_processed)
[ "$DAYS_AFTER" -gt "$DAYS_BEFORE" ] || {
  echo "FALHA: viradas não continuaram após reinício ($DAYS_BEFORE -> $DAYS_AFTER)" >&2; exit 1; }
echo "ok: virada do dia retomou após reinício ($DAYS_BEFORE -> $DAYS_AFTER dias)"
expect_eq "$(curl -fsS "$API/api/v1/worlds/$WORLD_ID" | jq .players)" "2" "jogadores do mundo persistiram após reinício"
expect_eq "$(curl -fsS "$API/api/v1/worlds/$WORLD_ID/map")" "$WORLD_MAP_BEFORE" "mapa do mundo igual após reinício"
expect_eq "$(curl -fsS -H "Authorization: Bearer $PLAYER_2_TOKEN" "$API/api/v1/worlds/$WORLD_ID/me" | jq -r .citizenship.id)" \
  "BA" "cidadania do jogador 2 persistiu (sessão continua valendo após reinício)"
expect_eq "$(auth_post /api/v1/auth/login "{\"email\":\"dois@smoke.local\",\"password\":\"$PASSWORD\"}")" "200" "login com e-mail e senha após reinício"
# A virada do dia acrescenta eventos do calendário político (eleições abertas e
# fechadas), então só o começo do histórico é fixo.
expect_eq "$(curl -fsS "$API/api/v1/worlds/$WORLD_ID/events" | jq -c '[.[].type][0:3]')" \
  '["WORLD_CREATED","PLAYER_JOINED","PLAYER_JOINED"]' "histórico do mundo persistiu em ordem"
expect_eq "$(post_as "$PLAYER_1_TOKEN" "/api/v1/worlds/$WORLD_ID/join" "$WORLD_JOIN_BODY")" "200" \
  "reenvio da entrada no mundo após reinício"
expect_eq "$(jq -r .status /tmp/resp.json)" "DUPLICATE" "entrada no mundo reenviada não duplica"
expect_eq "$(curl -fsS "$API/api/v1/worlds/$WORLD_ID/events" | jq '[.[] | select(.type == "PLAYER_JOINED")] | length')"   "2" "reenvio não gera evento"
expect_eq "$(grep -c 'Cenário nordeste-teste carregado.*UNCHANGED' backend.log)" "1" \
  "recarga do cenário no reinício não regrava o banco"
stop_backend

echo "Smoke com PostgreSQL concluído"
