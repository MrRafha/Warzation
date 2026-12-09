import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { getHistory } from "./profileApi";
import type {
  ArticleLine,
  DonationLine,
  FactoryLine,
  HistoryKind,
  HistoryView,
  PartyLine,
  WarLine,
  XpLine,
} from "./types";

const KINDS: Array<{ kind: HistoryKind; label: string }> = [
  { kind: "XP", label: "XP (24 h)" },
  { kind: "PARTIDOS", label: "Partidos" },
  { kind: "DOACOES", label: "Doações" },
  { kind: "GUERRAS", label: "Guerras" },
  { kind: "ARTIGOS", label: "Artigos" },
  { kind: "FABRICAS", label: "Fábricas" },
];

const PARTY_ACTION: Record<PartyLine["action"], string> = {
  FUNDOU: "Fundou",
  ENTROU: "Entrou em",
  SAIU: "Saiu de",
  EXPULSO: "Expulso de",
};

const XP_SOURCE: Record<string, string> = { TRABALHO: "trabalho", GUERRA: "guerra", MISSAO: "missão" };

const when = (at: string | null) => (at ? new Date(at).toLocaleString("pt-BR") : "");

function warTitle(line: WarLine): string {
  const target = line.target ? ` em ${line.target.name}` : "";
  if (line.kind === "REVOLTA") return `Revolta em ${line.attacker?.name ?? ""}`;
  if (line.kind === "INDEPENDENCIA") return `Independência${target}`;
  return `${line.attacker?.name ?? ""} contra ${line.defender?.name ?? ""}${target}`;
}

function warResult(line: WarLine): string {
  if (!line.closedAt) return "em curso";
  if (line.result === line.side) return "vitória";
  if (line.result === "ATAQUE" || line.result === "DEFESA") return "derrota";
  if (line.result === "CESSAR_FOGO") return "cessar-fogo";
  return "empate";
}

function Line({ kind, line }: { kind: HistoryKind; line: HistoryView["lines"][number] }) {
  switch (kind) {
    case "XP": {
      const l = line as XpLine;
      return <>+{number.format(l.amount)} XP de {XP_SOURCE[l.source] ?? l.source.toLowerCase()} · {when(l.at)}</>;
    }
    case "PARTIDOS": {
      const l = line as PartyLine;
      return <>{PARTY_ACTION[l.action]} {l.party.name} · {when(l.at)}</>;
    }
    case "DOACOES": {
      const l = line as DonationLine;
      const goods = Object.entries(l.resources).filter(([, amount]) => amount > 0)
        .map(([resource, amount]) => `${number.format(amount)} de ${resource.toLowerCase()}`);
      return (
        <>
          {[l.money > 0 ? money.format(l.money) : null, ...goods].filter(Boolean).join(", ")} para{" "}
          {l.province?.name ?? "uma província"} · {when(l.at)}
        </>
      );
    }
    case "GUERRAS": {
      const l = line as WarLine;
      return (
        <>
          {warTitle(l)}: {l.side === "ATAQUE" ? "ataque" : "defesa"}, {number.format(l.damage)} de dano em{" "}
          {l.hits} golpes, {warResult(l)}
        </>
      );
    }
    case "ARTIGOS": {
      const l = line as ArticleLine;
      return <>{l.title} · {l.score} pontos · {new Date(l.createdAt).toLocaleDateString("pt-BR")}</>;
    }
    case "FABRICAS": {
      const l = line as FactoryLine;
      return <>{l.type.toLowerCase()} nível {l.level} em {l.province.name}</>;
    }
  }
}

/** Históricos do perfil (Oyuncu Profili): abre um por vez. */
export function ProfileHistory({ api, worldId, accountId }: { api: ApiClient; worldId: string; accountId: string }) {
  const [view, setView] = useState<HistoryView | null>(null);
  const { busy, error, run } = useCommand();

  const open = async (kind: HistoryKind) => {
    const result = await run(() => getHistory(api, worldId, accountId, kind));
    if (result) {
      setView({ ...result, lines: Array.isArray(result.lines) ? result.lines : [] });
    }
  };

  return (
    <div className="card prof-panel" aria-label="Históricos">
      <h3 className="lbl">Históricos</h3>
      <div className="prof-segments" role="group" aria-label="Escolha o histórico">
        {KINDS.map((item) => (
          <button key={item.kind} type="button" className="prof-segment" disabled={busy}
            aria-pressed={view?.kind === item.kind} onClick={() => void open(item.kind)}>
            {item.label}
          </button>
        ))}
      </div>
      {view && (
        <>
          {view.total != null && <p className="small">Total doado: {money.format(view.total)}</p>}
          {view.lines.length === 0 ? (
            <p className="muted small">Nada por aqui.</p>
          ) : (
            <ul className="rows" aria-label={`Histórico: ${KINDS.find((k) => k.kind === view.kind)?.label}`}>
              {view.lines.map((line, index) => (
                <li key={index} className="small">
                  <Line kind={view.kind} line={line} />
                </li>
              ))}
            </ul>
          )}
        </>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
