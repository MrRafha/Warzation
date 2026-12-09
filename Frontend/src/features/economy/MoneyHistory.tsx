import "../../styles/business.css";
import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { money } from "./format";
import { ErrorState } from "../states/States";

export type MoneyMove = { reason: string; amount: number; balance: number; at: string };
export type MoneyHistoryView = {
  balance: number;
  totalIn: number;
  totalOut: number;
  since: string;
  moves: MoneyMove[];
};

export const getMoneyHistory = (api: ApiClient, w: string) =>
  api.get<MoneyHistoryView>(`/api/v1/worlds/${encodeURIComponent(w)}/me/money-history`);

const REASON: Record<string, string> = {
  TRABALHO: "Trabalho",
  FABRICA: "Fábrica",
  MERCADO: "Mercado",
  LEILAO: "Leilão",
  EXERCITO: "Exército",
  GUERRA: "Guerra",
  VIAGEM: "Viagem",
  MISSAO: "Missão",
  TRANSFERENCIA: "Transferência",
  PARTIDO: "Partido",
  JORNAL: "Jornal",
  PROVINCIA: "Província",
  HABILIDADE: "Habilidade",
  ADMIN: "Ajuste do admin",
};

type Direction = "todos" | "entradas" | "saidas";

function when(iso: string): string {
  return new Date(iso).toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });
}

/**
 * Histórico econômico de 48 horas (Docs/06, T4): cada entrada e saída de
 * dinheiro com o motivo e o saldo depois, com filtro por direção e motivo.
 */
export function MoneyHistory({ api, worldId }: { api: ApiClient; worldId: string }) {
  const [history, setHistory] = useState<MoneyHistoryView | null>(null);
  const [failed, setFailed] = useState(false);
  const [direction, setDirection] = useState<Direction>("todos");
  const [reason, setReason] = useState("");
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    getMoneyHistory(api, worldId).then(
      (view) => {
        const valid = view && Array.isArray(view.moves);
        setHistory(valid ? view : null);
        setFailed(!valid);
      },
      () => setFailed(true),
    );
  }, [api, worldId, attempt]);

  const retry = () => {
    setFailed(false);
    setAttempt((n) => n + 1);
  };

  if (failed) {
    return <ErrorState message="Não deu para carregar o histórico." onRetry={retry} />;
  }
  if (!history) {
    return <p className="muted">Carregando o histórico...</p>;
  }
  const reasons = [...new Set(history.moves.map((move) => move.reason))];
  const shown = history.moves.filter(
    (move) =>
      (direction === "todos" || (direction === "entradas" ? move.amount > 0 : move.amount < 0)) &&
      (reason === "" || move.reason === reason),
  );

  return (
    <section className="tab-panel money-history" aria-label="Histórico econômico">
      <div className="card money-summary">
        <p>
          <span className="muted">Saldo</span> <strong>{money.format(history.balance)}</strong>
        </p>
        <p className="small">
          <span className="money-in">+{money.format(history.totalIn)}</span> entrou ·{" "}
          <span className="money-out">−{money.format(history.totalOut)}</span> saiu nas últimas 48 h
        </p>
      </div>
      <div className="money-filters">
        <div role="group" aria-label="Direção" className="frame-subtabs">
          {(["todos", "entradas", "saidas"] as Direction[]).map((id) => (
            <button
              key={id}
              type="button"
              aria-pressed={direction === id}
              onClick={() => setDirection(id)}
            >
              {id === "todos" ? "Todos" : id === "entradas" ? "Entradas" : "Saídas"}
            </button>
          ))}
        </div>
        <label>
          Motivo{" "}
          <select value={reason} onChange={(event) => setReason(event.target.value)}>
            <option value="">Todos</option>
            {reasons.map((id) => (
              <option key={id} value={id}>
                {REASON[id] ?? id}
              </option>
            ))}
          </select>
        </label>
      </div>
      {shown.length === 0 ? (
        <p className="muted">Nenhum movimento nas últimas 48 horas.</p>
      ) : (
        <ul className="money-moves" aria-label="Movimentos">
          {shown.map((move, index) => (
            <li key={`${move.at}-${index}`}>
              <span>
                {REASON[move.reason] ?? move.reason}
                <small className="muted"> {when(move.at)}</small>
              </span>
              <strong className={move.amount > 0 ? "money-in" : "money-out"}>
                {move.amount > 0 ? "+" : "−"}
                {money.format(Math.abs(move.amount))}
              </strong>
              <small className="muted">saldo {money.format(move.balance)}</small>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
