import { useId, useState, type FormEvent } from "react";
import type { ApiClient } from "../../lib/apiClient";
import type { WorldView } from "../world/types";
import { postNotice, type AdminCall } from "./adminApi";
import { isLive, messageOf, when } from "./adminFormat";

type Props = { api: ApiClient; call: AdminCall; worlds: WorldView[]; onChanged: () => Promise<void> };

const MAX = 500;

/**
 * Aviso para todos (Docs/06, seção 8.3): uma faixa no topo da tela do mundo,
 * para todos os jogadores, até o admin tirar. Chega na hora pelo canal em
 * tempo real do mundo.
 */
export function NoticeView({ api, call, worlds, onChanged }: Props) {
  const id = useId();
  const live = worlds.filter(isLive);
  const [worldId, setWorldId] = useState(live[0]?.id ?? "");
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const current = live.find((world) => world.id === worldId)?.notice ?? null;

  if (live.length === 0) {
    return <p className="pol-muted">Nenhum mundo aberto para receber aviso.</p>;
  }

  async function publish(value: string) {
    setBusy(true);
    try {
      await call((token) => postNotice(api, token, worldId, value));
      setText("");
      setError(null);
      await onChanged();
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
      onSubmit={(event: FormEvent) => {
        event.preventDefault();
        void publish(text);
      }}
    >
      <h3 id={`${id}-titulo`}>Aviso para todos</h3>
      <p className="pol-muted">
        Aparece numa faixa no topo da tela do mundo para todos os jogadores, até você tirar. Publicar de novo troca o
        aviso.
      </p>
      <div className="pol-field">
        <label htmlFor={`${id}-mundo`}>Mundo</label>
        <select id={`${id}-mundo`} value={worldId} onChange={(event) => setWorldId(event.target.value)}>
          {live.map((world) => (
            <option key={world.id} value={world.id}>
              {world.name}
            </option>
          ))}
        </select>
      </div>
      {current ? (
        <div className="pol-well warn">
          <p>
            <strong>No ar desde {when(current.at)}:</strong> {current.text}
          </p>
          <div className="pol-actions">
            <button type="button" className="pol-button ghost" disabled={busy} onClick={() => void publish("")}>
              Tirar aviso
            </button>
          </div>
        </div>
      ) : (
        <p className="pol-muted">Nenhum aviso no ar neste mundo.</p>
      )}
      <div className="pol-field">
        <label htmlFor={`${id}-texto`}>Texto do aviso</label>
        <textarea
          id={`${id}-texto`}
          value={text}
          maxLength={MAX}
          onChange={(event) => setText(event.target.value)}
        />
        <span className="pol-help">
          {text.length} de {MAX} caracteres.
        </span>
      </div>
      <div className="pol-actions">
        <button type="submit" className="pol-button primary" disabled={busy || !text.trim()}>
          Publicar aviso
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
