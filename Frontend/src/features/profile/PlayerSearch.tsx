import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { PlayerLink } from "./PlayerLink";
import { searchPlayers } from "./profileApi";
import type { FoundPlayer } from "./types";

/** Busca de jogador pelo nome (Oyuncu Ara), no próprio perfil. */
export function PlayerSearch({ api, worldId }: { api: ApiClient; worldId: string }) {
  const [name, setName] = useState("");
  const [found, setFound] = useState<FoundPlayer[] | null>(null);
  const { busy, error, run } = useCommand();

  const search = async () => {
    const result = await run(() => searchPlayers(api, worldId, name));
    if (result) {
      setFound(Array.isArray(result) ? result : []);
    }
  };

  return (
    <div className="card" aria-label="Buscar jogador">
      <h3>Buscar jogador</h3>
      <form
        className="pol-field"
        onSubmit={(event) => {
          event.preventDefault();
          void search();
        }}
      >
        <label htmlFor="busca-jogador">Nome</label>
        <input id="busca-jogador" value={name} onChange={(event) => setName(event.target.value)} />
        <button type="submit" className="link-button" disabled={busy || name.trim() === ""}>
          Buscar
        </button>
      </form>
      {found && found.length === 0 && <p className="muted small">Ninguém com esse nome.</p>}
      {found && found.length > 0 && (
        <ul className="rows" aria-label="Jogadores encontrados">
          {found.map((player) => (
            <li key={player.accountId}>
              <PlayerLink accountId={player.accountId}>{player.name}</PlayerLink>{" "}
              <span className="muted small">
                nível {player.level} · {player.citizenship.name}
              </span>
            </li>
          ))}
        </ul>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
