import { useCallback, useEffect, useState, type FormEvent } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { DEFAULT_SCENARIO_ID } from "../map/scenario";
import { createWorld, joinWorld, listWorlds } from "./worldApi";
import { dayLabel } from "./types";
import type { WorldStatus, WorldView } from "./types";

export const LOBBY_REFRESH_MS = 10_000;

const STATUS_LABEL: Record<WorldStatus, string> = {
  SCHEDULED: "agendado",
  OPEN: "cadastro aberto",
  RUNNING: "em andamento",
  FINISHED: "encerrado",
  ARCHIVED: "arquivado",
};

type Props = {
  api: ApiClient;
  /** Conta da aba; sem ela, o lobby só lista. */
  accountId: string | null;
  /** Mundo ativo da conta, se houver. */
  activeWorldId: string | null;
  /** Abre o mundo ativo (depois de entrar ou pelo botão). */
  onOpen: (worldId: string) => void;
};

/** Lobby de mundos (Docs/05, seção 4.1): lista, abre mundo novo e entra escolhendo o país. */
export function WorldLobby({ api, accountId, activeWorldId, onOpen }: Props) {
  const [worlds, setWorlds] = useState<WorldView[] | null>(null);
  const [listError, setListError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [name, setName] = useState("");
  const [choice, setChoice] = useState<Record<string, string>>({});

  const refresh = useCallback(async () => {
    try {
      setWorlds(await listWorlds(api));
      setListError(null);
    } catch (caught) {
      setListError(message(caught));
    }
  }, [api]);

  useEffect(() => {
    void refresh();
    // Lista leve: atualiza periodicamente; o mundo em si vem pelo WebSocket.
    const timer = setInterval(() => void refresh(), LOBBY_REFRESH_MS);
    return () => clearInterval(timer);
  }, [refresh]);

  async function run(action: () => Promise<unknown>) {
    setBusy(true);
    try {
      await action();
      setActionError(null);
    } catch (caught) {
      setActionError(message(caught));
    } finally {
      setBusy(false);
      await refresh();
    }
  }

  function submitCreate(event: FormEvent) {
    event.preventDefault();
    void run(async () => {
      await createWorld(api, DEFAULT_SCENARIO_ID, name);
      setName("");
    });
  }

  function join(world: WorldView) {
    const countryId = choice[world.id] ?? fewestPlayers(world);
    void run(async () => {
      await joinWorld(api, world.id, countryId);
      onOpen(world.id);
    });
  }

  return (
    <section className="world-lobby" aria-labelledby="lobby-title">
      <div className="lobby-header">
        <h2 id="lobby-title">Mundos</h2>
        <button type="button" className="link-button" onClick={() => void refresh()} disabled={busy}>
          Atualizar
        </button>
      </div>

      {worlds === null && !listError && <p className="muted">Carregando mundos...</p>}
      {worlds?.length === 0 && <p className="muted">Nenhum mundo aberto.</p>}

      <ul className="world-list">
        {worlds?.map((world) => {
          const mine = world.id === activeWorldId;
          const canJoin = accountId !== null && activeWorldId === null && world.acceptingPlayers;
          return (
            <li key={world.id} className="world-card">
              <p className="world-name">
                <strong>{world.name}</strong>
                <span className="muted">
                  {" "}
                  · {STATUS_LABEL[world.status]} · {dayLabel(world)} · {world.players}/
                  {world.maxPlayers} jogadores
                </span>
              </p>
              {mine && (
                <p className="world-mine">
                  Você está neste mundo.{" "}
                  <button type="button" className="link-button" onClick={() => onOpen(world.id)}>
                    Abrir mundo
                  </button>
                </p>
              )}
              {canJoin && (
                <div className="country-select">
                  <select
                    aria-label={`País em ${world.name}`}
                    value={choice[world.id] ?? fewestPlayers(world)}
                    onChange={(event) => setChoice({ ...choice, [world.id]: event.target.value })}
                  >
                    {world.countries.map((country) => (
                      <option key={country.id} value={country.id}>
                        {country.name} ({country.players} {country.players === 1 ? "jogador" : "jogadores"})
                      </option>
                    ))}
                  </select>
                  <button type="button" disabled={busy} onClick={() => join(world)}>
                    Entrar
                  </button>
                </div>
              )}
            </li>
          );
        })}
      </ul>

      {accountId ? (
        <form className="lobby-create" onSubmit={submitCreate}>
          <input
            aria-label="Nome do novo mundo"
            placeholder="Nome do mundo (opcional)"
            maxLength={60}
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
          <button type="submit" disabled={busy}>
            Abrir mundo novo
          </button>
        </form>
      ) : (
        <p className="muted">Entre como jogador de teste para abrir ou entrar num mundo.</p>
      )}

      {[actionError, listError].filter(Boolean).map((text) => (
        <p key={text} className="lobby-error" role="alert">
          {text}
        </p>
      ))}
    </section>
  );
}

/** Sugestão padrão: o país com menos jogadores, para equilibrar a distribuição. */
function fewestPlayers(world: WorldView): string {
  return [...world.countries].sort((a, b) => a.players - b.players)[0]?.id ?? "";
}

function message(error: unknown): string {
  return error instanceof ApiError ? error.message : "Erro inesperado";
}
