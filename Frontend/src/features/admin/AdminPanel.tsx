import { useCallback, useEffect, useId, useState, type FormEvent } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { money, number } from "../economy/format";
import type { WorldView } from "../world/types";
import {
  adjustDiamonds,
  adjustMoney,
  banAccount,
  finishWorld,
  kickPlayer,
  listAdminWorlds,
  listScenarios,
  listWorldPlayers,
  openEventWar,
  openWorld,
  readAdminToken,
  storeAdminToken,
  type AdminCall,
  type AdminPlayer,
  type EventWarOpened,
  type ScenarioSummary,
} from "./adminApi";
import { isLive, messageOf, when } from "./adminFormat";
import { AccountsView } from "./AdminAccounts";
import { AdminOffices } from "./AdminOffices";
import { MetricsView } from "./AdminMetrics";
import { ModerationView } from "./AdminModeration";
import { NoticeView } from "./AdminNotice";
import "../../styles/politics.css";
import "../../styles/admin.css";
import { ObserverScreen } from "./ObserverScreen";

type Props = { api: ApiClient };
type View = "mundos" | "contas" | "metricas" | "moderacao" | "aviso" | "evento" | "observar";

const STATUS_LABEL: Record<WorldView["status"], string> = {
  SCHEDULED: "Agendado",
  OPEN: "Aberto",
  RUNNING: "Em andamento",
  FINISHED: "Encerrado",
  ARCHIVED: "Arquivado",
};

/**
 * Painel do admin em `/admin` (Docs/06, seção 8, parte 1). O token é
 * digitado aqui e fica só na aba; o servidor confere em cada pedido.
 */
export function AdminPanel({ api }: Props) {
  const [token, setToken] = useState<string | null>(() => readAdminToken());
  const [worlds, setWorlds] = useState<WorldView[] | null>(null);
  const [loginError, setLoginError] = useState<string | null>(null);
  const [view, setView] = useState<View>("mundos");
  const [observing, setObserving] = useState<{ id: string; name: string } | null>(null);

  const signOut = useCallback((reason: string | null) => {
    storeAdminToken(null);
    setToken(null);
    setWorlds(null);
    setLoginError(reason);
  }, []);

  /** Executa uma chamada do admin; com 401, esquece o token e volta ao login. */
  const call = useCallback(
    async <T,>(run: (current: string) => Promise<T>): Promise<T> => {
      if (!token) {
        throw new ApiError("http", "Sem token de admin", 401);
      }
      try {
        return await run(token);
      } catch (caught) {
        if (caught instanceof ApiError && caught.status === 401) {
          signOut("Token de admin inválido ou rotas do admin desligadas no servidor.");
        }
        throw caught;
      }
    },
    [token, signOut],
  );

  const reloadWorlds = useCallback(async () => {
    setWorlds(await call((current) => listAdminWorlds(api, current)));
  }, [api, call]);

  useEffect(() => {
    if (token) {
      reloadWorlds().catch(() => {
        // o erro já aparece no login (401) ou o painel mostra a lista vazia
      });
    }
  }, [token, reloadWorlds]);

  if (!token) {
    return (
      <AdminLogin
        error={loginError}
        onSubmit={(given) => {
          storeAdminToken(given);
          setLoginError(null);
          setToken(given);
        }}
      />
    );
  }

  if (observing) {
    return (
      <ObserverScreen
        api={api}
        adminToken={token}
        worldId={observing.id}
        worldName={observing.name}
        onBack={() => setObserving(null)}
      />
    );
  }

  return (
    <div className="pol admin">
      <p className="admin-mobile-note sm">O painel do admin foi feito para o PC. Abra numa tela de 1200px ou mais.</p>
      <div className="pol-subnav">
        <span className="pol-country">Painel do admin</span>
        <div className="pol-tabs" role="tablist" aria-label="Seções do painel">
          <button type="button" role="tab" aria-selected={view === "mundos"} onClick={() => setView("mundos")}>
            Mundos e jogadores
          </button>
          <button type="button" role="tab" aria-selected={view === "contas"} onClick={() => setView("contas")}>
            Contas
          </button>
          <button type="button" role="tab" aria-selected={view === "metricas"} onClick={() => setView("metricas")}>
            Métricas
          </button>
          <button type="button" role="tab" aria-selected={view === "moderacao"} onClick={() => setView("moderacao")}>
            Moderação
          </button>
          <button type="button" role="tab" aria-selected={view === "aviso"} onClick={() => setView("aviso")}>
            Aviso
          </button>
          <button type="button" role="tab" aria-selected={view === "evento"} onClick={() => setView("evento")}>
            Guerra de evento
          </button>
          <button type="button" role="tab" aria-selected={view === "observar"} onClick={() => setView("observar")}>
            Observar mundo
          </button>
        </div>
        <button type="button" className="pol-button ghost admin-signout" onClick={() => signOut(null)}>
          Sair do painel
        </button>
      </div>
      {worlds === null ? (
        <p className="pol-muted">Carregando mundos…</p>
      ) : view === "mundos" ? (
        <WorldsView api={api} call={call} worlds={worlds} onChanged={reloadWorlds} />
      ) : view === "contas" ? (
        <AccountsView api={api} call={call} />
      ) : view === "metricas" ? (
        <MetricsView api={api} call={call} worlds={worlds} />
      ) : view === "moderacao" ? (
        <ModerationView api={api} call={call} worlds={worlds} />
      ) : view === "aviso" ? (
        <NoticeView api={api} call={call} worlds={worlds} onChanged={reloadWorlds} />
      ) : view === "observar" ? (
        <section className="pol-section admin-narrow" aria-label="Observar mundo">
          <h3>Ver o mundo como jogador</h3>
          <p className="pol-help">
            Abre o jogo com a conta de admin, sem perfil no mundo: dá para conferir denúncias de conta e de partido e
            tirar prints antes de banir. Ações de jogo ficam desativadas.
          </p>
          <ul className="pol-list">
            {worlds.filter(isLive).map((world) => (
              <li key={world.id}>
                <span className="pol-grow">{world.name}</span>
                <button type="button" className="pol-button accent" onClick={() => setObserving({ id: world.id, name: world.name })}>
                  Observar
                </button>
              </li>
            ))}
          </ul>
        </section>
      ) : (
        <EventWarView api={api} call={call} worlds={worlds.filter(isLive)} />
      )}
    </div>
  );
}

type Call = AdminCall;

function AdminLogin({ error, onSubmit }: { error: string | null; onSubmit: (token: string) => void }) {
  const id = useId();
  const [value, setValue] = useState("");
  return (
    <form
      className="pol admin admin-login"
      onSubmit={(event) => {
        event.preventDefault();
        if (value.trim()) {
          onSubmit(value.trim());
        }
      }}
    >
      <h2>Painel do admin</h2>
      <div className="pol-field">
        <label htmlFor={`${id}-token`}>Token do admin</label>
        <input
          id={`${id}-token`}
          type="password"
          autoComplete="off"
          value={value}
          onChange={(event) => setValue(event.target.value)}
        />
        <span className="pol-help">O mesmo valor de ADMIN_TOKEN no servidor. Fica guardado só nesta aba.</span>
      </div>
      <div className="pol-actions">
        <button type="submit" className="pol-button primary" disabled={!value.trim()}>
          Entrar
        </button>
      </div>
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}

function WorldsView({
  api,
  call,
  worlds,
  onChanged,
}: {
  api: ApiClient;
  call: Call;
  worlds: WorldView[];
  onChanged: () => Promise<void>;
}) {
  const [selected, setSelected] = useState<string | null>(null);
  const chosen = worlds.find((world) => world.id === selected) ?? null;
  return (
    <div className="pol-layout admin-layout">
      <div className="pol-column">
        <OpenWorldForm api={api} call={call} onOpened={onChanged} />
      </div>
      <div className="pol-column">
        <section className="pol-section" aria-labelledby="admin-mundos">
          <h3 id="admin-mundos">Mundos</h3>
          {worlds.length === 0 ? (
            <p className="pol-muted">Nenhum mundo ainda. Abra o primeiro ao lado.</p>
          ) : (
            <div className="pol-table-wrap">
              <table className="pol-table" aria-labelledby="admin-mundos">
                <thead>
                  <tr>
                    <th scope="col">Mundo</th>
                    <th scope="col">Situação</th>
                    <th scope="col">Dia</th>
                    <th scope="col">Jogadores</th>
                    <th scope="col">Aberto em</th>
                    <th scope="col">
                      <span className="admin-sr-only">Ações</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {worlds.map((world) => (
                    <tr key={world.id} aria-current={world.id === selected ? "true" : undefined}>
                      <td>{world.name}</td>
                      <td>{STATUS_LABEL[world.status]}</td>
                      <td>{number.format(world.day)}</td>
                      <td>
                        {number.format(world.players)} de {number.format(world.maxPlayers)}
                      </td>
                      <td>{when(world.opensAt)}</td>
                      <td>
                        <button
                          type="button"
                          className="pol-button ghost"
                          aria-label={`Ver jogadores de ${world.name}`}
                          onClick={() => setSelected(world.id)}
                        >
                          Jogadores
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
      {chosen && (
        <div className="admin-full">
          <WorldPlayers key={chosen.id} api={api} call={call} world={chosen} onFinished={onChanged} />
        </div>
      )}
    </div>
  );
}

function OpenWorldForm({ api, call, onOpened }: { api: ApiClient; call: Call; onOpened: () => Promise<void> }) {
  const id = useId();
  const [scenarios, setScenarios] = useState<ScenarioSummary[]>([]);
  const [scenarioId, setScenarioId] = useState("");
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<string | null>(null);

  useEffect(() => {
    listScenarios(api)
      .then((found) => {
        setScenarios(found);
        setScenarioId((current) => current || found[0]?.id || "");
      })
      .catch((caught) => setError(messageOf(caught)));
  }, [api]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setDone(null);
    try {
      const result = await call((token) => openWorld(api, token, scenarioId, name));
      setError(null);
      setName("");
      setDone(`Mundo "${result.world.name}" aberto. Os jogadores já podem entrar.`);
      await onOpened();
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="pol-section pol-well" aria-labelledby={`${id}-titulo`} onSubmit={(event) => void submit(event)}>
      <h3 id={`${id}-titulo`}>Abrir mundo</h3>
      <div className="pol-field">
        <label htmlFor={`${id}-cenario`}>Mapa</label>
        <select id={`${id}-cenario`} value={scenarioId} onChange={(event) => setScenarioId(event.target.value)}>
          {scenarios.map((scenario) => (
            <option key={scenario.id} value={scenario.id}>
              {scenario.name} ({scenario.provinces} províncias)
            </option>
          ))}
        </select>
      </div>
      <div className="pol-field">
        <label htmlFor={`${id}-nome`}>Nome</label>
        <input id={`${id}-nome`} value={name} maxLength={60} onChange={(event) => setName(event.target.value)} />
        <span className="pol-help">Vazio vira "Mundo N".</span>
      </div>
      <div className="pol-actions">
        <button type="submit" className="pol-button primary" disabled={busy || !scenarioId}>
          Abrir mundo
        </button>
      </div>
      {done && <p role="status">{done}</p>}
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}

type Kind = "kick" | "ban" | "money" | "diamonds" | "office";

function WorldPlayers({
  api,
  call,
  world,
  onFinished,
}: {
  api: ApiClient;
  call: Call;
  world: WorldView;
  onFinished: () => Promise<void>;
}) {
  const [players, setPlayers] = useState<AdminPlayer[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  /** Ação de moderação esperando confirmação, sobre um jogador. */
  const [pending, setPending] = useState<{ kind: Kind; player: AdminPlayer } | null>(null);
  const [reason, setReason] = useState("");
  const [amount, setAmount] = useState("");
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      setPlayers(await call((token) => listWorldPlayers(api, token, world.id)));
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    }
  }, [api, call, world.id]);

  useEffect(() => {
    void load();
  }, [load]);

  async function finish() {
    setBusy(true);
    try {
      await call((token) => finishWorld(api, token, world.id));
      setConfirming(false);
      await Promise.all([onFinished(), load()]);
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  async function moderate() {
    if (!pending) {
      return;
    }
    setBusy(true);
    try {
      const { kind, player } = pending;
      if (kind === "money") {
        const value = Number(amount);
        const updated = await call((token) => adjustMoney(api, token, world.id, player.accountId, value, reason));
        setPlayers((current) => current?.map((row) => (row.accountId === updated.accountId ? updated : row)) ?? null);
        setNotice(
          `${value > 0 ? "Deu" : "Tirou"} ${money.format(Math.abs(value))} ${value > 0 ? "para" : "de"} ${player.name}. Saldo: ${money.format(updated.money)}.`,
        );
      } else if (kind === "diamonds") {
        const value = Number(amount);
        const updated = await call((token) => adjustDiamonds(api, token, world.id, player.accountId, value, reason));
        setPlayers((current) => current?.map((row) => (row.accountId === updated.accountId ? updated : row)) ?? null);
        setNotice(
          `${value > 0 ? "Deu" : "Tirou"} ${number.format(Math.abs(value))} diamantes ${value > 0 ? "para" : "de"} ${player.name}. Agora tem ${number.format(updated.diamonds)}.`,
        );
      } else if (kind === "kick") {
        setPlayers(await call((token) => kickPlayer(api, token, world.id, player.accountId)));
        setNotice(`${player.name} foi expulso do mundo. Pode voltar pelo Entrar no jogo.`);
      } else {
        await call((token) => banAccount(api, token, player.accountId, reason));
        setNotice(`${player.name} foi banido. A conta não entra em mundo nenhum até ser liberada (aba Moderação).`);
        await load();
      }
      setPending(null);
      setReason("");
      setAmount("");
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  const active = players?.filter((player) => !player.leftAt).length ?? 0;
  const adjusting = pending?.kind === "money" || pending?.kind === "diamonds";
  return (
    <section className="pol-section" aria-labelledby="admin-jogadores">
      <div className="pol-section-head">
        <h3 id="admin-jogadores">Jogadores de {world.name}</h3>
        {players && (
          <span className="pol-muted">
            {number.format(active)} no mundo, {number.format(players.length - active)} saíram
          </span>
        )}
      </div>
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
      {!players ? (
        <p className="pol-muted">Carregando jogadores…</p>
      ) : players.length === 0 ? (
        <p className="pol-muted">Ninguém entrou neste mundo ainda.</p>
      ) : (
        <div className="pol-table-wrap">
          <table className="pol-table" aria-labelledby="admin-jogadores">
            <thead>
              <tr>
                <th scope="col">Jogador</th>
                <th scope="col">Ações</th>
                <th scope="col">País</th>
                <th scope="col">Província</th>
                <th scope="col">Nível</th>
                <th scope="col">Dinheiro</th>
                <th scope="col">Diamantes</th>
                <th scope="col">Visto por último</th>
                <th scope="col">Situação</th>
              </tr>
            </thead>
            <tbody>
              {players.map((player) => (
                <tr key={player.accountId}>
                  <td>{player.name}</td>
                  <td className="admin-row-actions">
                    <button
                      type="button"
                      className="pol-button ghost"
                      aria-label={`Ajustar dinheiro de ${player.name}`}
                      onClick={() => setPending({ kind: "money", player })}
                    >
                      Dinheiro
                    </button>
                    <button
                      type="button"
                      className="pol-button ghost"
                      aria-label={`Ajustar diamantes de ${player.name}`}
                      onClick={() => setPending({ kind: "diamonds", player })}
                    >
                      Diamantes
                    </button>
                    {!player.leftAt && (
                      <button
                        type="button"
                        className="pol-button ghost"
                        aria-label={`Cargos de ${player.name}`}
                        onClick={() => setPending({ kind: "office", player })}
                      >
                        Cargos
                      </button>
                    )}
                    {!player.leftAt && (
                      <button
                        type="button"
                        className="pol-button ghost"
                        aria-label={`Expulsar ${player.name}`}
                        onClick={() => setPending({ kind: "kick", player })}
                      >
                        Expulsar
                      </button>
                    )}
                    {!player.banned && (
                      <button
                        type="button"
                        className="pol-button ghost"
                        aria-label={`Banir ${player.name}`}
                        onClick={() => setPending({ kind: "ban", player })}
                      >
                        Banir
                      </button>
                    )}
                  </td>
                  <td>{player.countryId}</td>
                  <td>{player.provinceId}</td>
                  <td>{number.format(player.level)}</td>
                  <td>{money.format(player.money)}</td>
                  <td>{number.format(player.diamonds)}</td>
                  <td>{when(player.lastSeenAt)}</td>
                  <td>
                    {player.banned ? "Banido" : player.leftAt ? `Saiu em ${when(player.leftAt)}` : "No mundo"}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {notice && <p role="status">{notice}</p>}
      {pending?.kind === "office" && (
        <AdminOffices
          api={api}
          call={call}
          worldId={world.id}
          player={pending.player}
          onClose={() => setPending(null)}
          onDone={(message) => {
            setNotice(message);
            void load();
          }}
        />
      )}
      {pending && pending.kind !== "office" && (
        <div className="pol-well warn" role="group" aria-label="Confirmar moderação">
          <p>
            {pending.kind === "money"
              ? `Dinheiro de ${pending.player.name} (saldo ${money.format(pending.player.money)}). Valor negativo tira.`
              : pending.kind === "diamonds"
                ? `Diamantes de ${pending.player.name} (tem ${number.format(pending.player.diamonds)}). Valor negativo tira.`
              : pending.kind === "kick"
                ? `Expulsar ${pending.player.name} do mundo? O personagem fica guardado e a pessoa pode voltar.`
                : `Banir ${pending.player.name}? Sai do mundo agora e não entra em nenhum até você liberar.`}
          </p>
          {(pending.kind === "money" || pending.kind === "diamonds") && (
            <>
              <div className="pol-field">
                <label htmlFor="admin-valor">{pending.kind === "money" ? "Valor (R$)" : "Diamantes"}</label>
                <input
                  id="admin-valor"
                  type="number"
                  step={1}
                  value={amount}
                  onChange={(event) => setAmount(event.target.value)}
                />
              </div>
              <div className="pol-field">
                <label htmlFor="admin-motivo-dinheiro">Motivo (fica no histórico do mundo)</label>
                <input
                  id="admin-motivo-dinheiro"
                  value={reason}
                  maxLength={200}
                  onChange={(event) => setReason(event.target.value)}
                />
              </div>
            </>
          )}
          {pending.kind === "ban" && (
            <div className="pol-field">
              <label htmlFor="admin-motivo">Motivo (a pessoa vê ao tentar entrar)</label>
              <input id="admin-motivo" value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} />
            </div>
          )}
          <div className="pol-actions">
            <button
              type="button"
              className={adjusting ? "pol-button primary" : "pol-button danger"}
              disabled={
                busy ||
                (adjusting &&
                  (!Number.isInteger(Number(amount)) || Number(amount) === 0 || !reason.trim()))
              }
              onClick={() => void moderate()}
            >
              {adjusting
                ? "Confirmar ajuste"
                : pending.kind === "kick"
                  ? "Confirmar expulsão"
                  : "Confirmar banimento"}
            </button>
            <button
              type="button"
              className="pol-button ghost"
              onClick={() => {
                setPending(null);
                setReason("");
                setAmount("");
              }}
            >
              Cancelar
            </button>
          </div>
        </div>
      )}
      {isLive(world) && (
        <div className="pol-well danger">
          <p>
            Encerrar para a virada do dia e tira todos os jogadores deste mundo. Os personagens ficam guardados, mas
            ninguém entra mais nele.
          </p>
          <div className="pol-actions">
            {confirming ? (
              <>
                <button type="button" className="pol-button danger" disabled={busy} onClick={() => void finish()}>
                  Confirmar: encerrar {world.name}
                </button>
                <button type="button" className="pol-button ghost" onClick={() => setConfirming(false)}>
                  Cancelar
                </button>
              </>
            ) : (
              <button type="button" className="pol-button danger" onClick={() => setConfirming(true)}>
                Encerrar mundo
              </button>
            )}
          </div>
        </div>
      )}
    </section>
  );
}

function EventWarView({ api, call, worlds }: { api: ApiClient; call: Call; worlds: WorldView[] }) {
  const id = useId();
  const [worldId, setWorldId] = useState(worlds[0]?.id ?? "");
  const [name, setName] = useState("");
  const [attackLabel, setAttackLabel] = useState("");
  const [defenseLabel, setDefenseLabel] = useState("");
  const [hours, setHours] = useState("");
  const [xpMultiplier, setXpMultiplier] = useState("");
  const [prizeMoney, setPrizeMoney] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [opened, setOpened] = useState<EventWarOpened | null>(null);

  if (worlds.length === 0) {
    return <p className="pol-muted">Nenhum mundo aberto. Abra um mundo antes de criar a guerra de evento.</p>;
  }

  const optional = (value: string) => (value.trim() === "" ? undefined : Number(value));

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    try {
      const result = await call((token) =>
        openEventWar(api, token, worldId, {
          name: name.trim(),
          attackLabel: attackLabel.trim(),
          defenseLabel: defenseLabel.trim(),
          hours: optional(hours),
          xpMultiplier: optional(xpMultiplier),
          prizeMoney: optional(prizeMoney),
        }),
      );
      setOpened(result);
      setError(null);
    } catch (caught) {
      setError(messageOf(caught));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form
      className="pol-section admin-narrow"
      aria-labelledby={`${id}-titulo`}
      onSubmit={(event) => void submit(event)}
    >
      <h3 id={`${id}-titulo`}>Abrir guerra de evento</h3>
      <p className="pol-muted">
        Dois lados fixos; qualquer jogador luta de onde estiver. O prêmio vai ao lado vencedor pela porcentagem do
        dano. Campos vazios usam o padrão das regras.
      </p>
      <div className="pol-field">
        <label htmlFor={`${id}-mundo`}>Mundo</label>
        <select id={`${id}-mundo`} value={worldId} onChange={(event) => setWorldId(event.target.value)}>
          {worlds.map((world) => (
            <option key={world.id} value={world.id}>
              {world.name}
            </option>
          ))}
        </select>
      </div>
      <div className="pol-field">
        <label htmlFor={`${id}-nome`}>Nome da guerra</label>
        <input id={`${id}-nome`} value={name} onChange={(event) => setName(event.target.value)} />
      </div>
      <div className="admin-pair">
        <div className="pol-field">
          <label htmlFor={`${id}-ataque`}>Lado de ataque</label>
          <input id={`${id}-ataque`} value={attackLabel} onChange={(event) => setAttackLabel(event.target.value)} />
        </div>
        <div className="pol-field">
          <label htmlFor={`${id}-defesa`}>Lado de defesa</label>
          <input id={`${id}-defesa`} value={defenseLabel} onChange={(event) => setDefenseLabel(event.target.value)} />
        </div>
      </div>
      <div className="admin-pair">
        <div className="pol-field">
          <label htmlFor={`${id}-horas`}>Horas</label>
          <input id={`${id}-horas`} type="number" min={1} value={hours} onChange={(e) => setHours(e.target.value)} />
        </div>
        <div className="pol-field">
          <label htmlFor={`${id}-xp`}>Multiplicador de XP</label>
          <input
            id={`${id}-xp`}
            type="number"
            min={1}
            value={xpMultiplier}
            onChange={(event) => setXpMultiplier(event.target.value)}
          />
        </div>
        <div className="pol-field">
          <label htmlFor={`${id}-premio`}>Prêmio (R$)</label>
          <input
            id={`${id}-premio`}
            type="number"
            min={0}
            value={prizeMoney}
            onChange={(event) => setPrizeMoney(event.target.value)}
          />
        </div>
      </div>
      <div className="pol-actions">
        <button
          type="submit"
          className="pol-button primary"
          disabled={busy || !worldId || !name.trim() || !attackLabel.trim() || !defenseLabel.trim()}
        >
          Abrir guerra
        </button>
      </div>
      {opened && (
        <p role="status">
          "{opened.name}" aberta: {opened.attackLabel} contra {opened.defenseLabel}, até {when(opened.endsAt)}, XP ×
          {opened.xpMultiplier}, prêmio de {money.format(opened.prizeMoney)}.
        </p>
      )}
      {error && (
        <p className="pol-error" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}
