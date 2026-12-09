import { useEffect, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { Avatar } from "../profile/Avatar";
import { EmptyState, ErrorState } from "../states/States";
import type { PlayerView } from "../world/types";
import {
  donateFoundation,
  getFoundationHere,
  joinFoundation,
  openFoundation,
  type FoundationView,
} from "./foundationApi";
import "../../styles/founding.css";

/** Fundar um país na província onde o jogador está (FundacaoPais, FundacaoPC). */
export function FoundationScreen({ api, worldId, me }: { api: ApiClient; worldId: string; me: PlayerView }) {
  const [view, setView] = useState<FoundationView | null | undefined>(undefined);
  const [name, setName] = useState("");
  const [gift, setGift] = useState("");
  const { busy, error, run } = useCommand();
  const now = useNow();

  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    getFoundationHere(api, worldId).then(
      (found) => setView(found && typeof found === "object" && "id" in found ? found : null),
      // Resposta do servidor (404 etc.) quer dizer que não há fundação aqui; só a falta de conexão é erro.
      (caught) =>
        caught instanceof ApiError && (caught.kind === "network" || caught.kind === "timeout")
          ? setFailed(true)
          : setView(null),
    );
  }, [api, worldId, attempt]);

  const apply = async (command: () => Promise<FoundationView>) => {
    const result = await run(command);
    if (result) {
      setView(result);
    }
  };

  if (view === undefined) {
    if (failed) {
      return (
        <ErrorState
          message="Não deu para carregar a fundação."
          onRetry={() => {
            setFailed(false);
            setAttempt((n) => n + 1);
          }}
        />
      );
    }
    return <p className="sm mut">Carregando…</p>;
  }

  if (view === null) {
    return (
      <div className="fnd">
        <EmptyState
          title={`Fundar um país em ${me.location.name}`}
          icon={
            <g fill="none" stroke="currentColor" strokeWidth="2">
              <path d="M12 44V6" />
              <path d="M12 8c8-4 14 4 22 0v18c-8 4-14-4-22 0z" />
            </g>
          }
          action={
            <form
              className="fnd-open"
              onSubmit={(event) => {
                event.preventDefault();
                if (name.trim()) {
                  void apply(() => openFoundation(api, worldId, name.trim()));
                }
              }}
            >
              <label className="sm mut">
                Nome do país
                <input value={name} maxLength={40} onChange={(event) => setName(event.target.value)} />
              </label>
              <button type="submit" className="btn" disabled={busy || name.trim().length < 3}>
                Abrir fundação
              </button>
            </form>
          }
        >
          A província precisa estar sem dono ou independente. Junte fundadores e complete o tesouro antes do prazo.
        </EmptyState>
        <ErrorLine message={error} />
      </div>
    );
  }

  const left = secondsUntil(view.endsAt, now) ?? 0;
  const done = view.requirements.filter((item) => item.done).length;
  const free = Math.max(0, view.slots - view.founders.length);
  const amount = Number(gift);

  return (
    <section className="fnd" aria-label={`Fundação de ${view.countryName}`}>
      <section className="fnd-head">
        <span className="fnd-flag" aria-hidden="true" />
        <div>
          <h2>{view.countryName}</h2>
          <p className="sm mut">
            em {view.province.name} · aberta por {view.openedBy.name}
          </p>
        </div>
      </section>

      <div className="card fnd-deadline">
        <p className="sm">
          <span>Prazo para completar</span>
          <span className="fig">{left > 0 ? `faltam ${formatDuration(left)}` : "encerrado"}</span>
        </p>
        <p className="sm mut">Se o prazo acabar, o tesouro volta para quem doou.</p>
      </div>

      <section aria-label="Requisitos">
        <h3 className="lbl">
          Requisitos · {done} de {view.requirements.length}
        </h3>
        <ul className="card fnd-reqs">
          {view.requirements.map((item) => (
            <li key={item.label} className={item.done ? "done" : ""}>
              <span aria-label={item.done ? "cumprido" : "pendente"}>{item.done ? "✓" : "·"}</span>
              <span>
                <span>{item.label}</span>
                <span className="sm mut">{item.detail}</span>
              </span>
            </li>
          ))}
        </ul>
      </section>

      <section aria-label="Fundadores">
        <h3 className="lbl">
          Fundadores · {view.founders.length} de {view.slots}
        </h3>
        <ul className="fnd-founders">
          {view.founders.map((founder) => (
            <li key={founder.accountId} title={`${founder.name} · Nv ${founder.level}`}>
              <Avatar id={founder.accountId} name={founder.name} size="lg" />
              <span className="sm">{founder.name}</span>
            </li>
          ))}
          {Array.from({ length: free }, (_, i) => (
            <li key={`vaga-${i}`} className="empty">
              <span className="fnd-slot" aria-hidden="true">
                +
              </span>
              <span className="sm mut">vaga</span>
            </li>
          ))}
        </ul>
      </section>

      <div className="fnd-actions">
        {!view.iAmFounder && free > 0 && (
          <button type="button" className="btn" disabled={busy || me.level < view.minLevel}
            onClick={() => void apply(() => joinFoundation(api, worldId, view.id))}>
            Entrar como fundador
          </button>
        )}
        {view.treasuryMissing && (
          <span className="fnd-gift">
            <input type="number" min={1} placeholder="R$" aria-label="Valor da doação" value={gift}
              onChange={(event) => setGift(event.target.value)} />
            <button type="button" className="btn2" disabled={busy || !(amount > 0) || amount > me.money}
              onClick={() => void apply(() => donateFoundation(api, worldId, view.id, amount)).then(() => setGift(""))}>
              Doar ao tesouro
            </button>
          </span>
        )}
      </div>
      {me.level < view.minLevel && !view.iAmFounder && (
        <p className="sm mut">Fundador precisa de nível {view.minLevel}; você está no {me.level}.</p>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
