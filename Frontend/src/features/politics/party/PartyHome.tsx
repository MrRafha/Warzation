import { useCallback, useEffect, useState, type KeyboardEvent } from "react";
import { ErrorState } from "../../states/States";
import { ApiError, type ApiClient } from "../../../lib/apiClient";
import { useDeadline } from "../../../lib/time";
import { money } from "../../economy/format";
import type { PlayerView } from "../../world/types";
import { ideologyLabel, roleLabel } from "../labels";
import { getParty } from "../politicsApi";
import type { PartyCommandResult, PartyRole, PartyView, PoliticsRules } from "../types";
import { BuildingsTab } from "./BuildingsTab";
import { HqTab } from "./HqTab";
import { MembersTab } from "./MembersTab";
import { useIsDesktop } from "../ui";
import { eliteCount, handlesRequests, type PartyContext } from "./shared";
import { TreasuryPanel, TreasuryTab } from "./TreasuryTab";
import { SpokesArticles } from "./SpokesArticles";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  partyId: string;
  role: PartyRole;
  onPlayer: (player: PlayerView) => void;
};

const TABS = [
  { id: "membros", label: "Membros" },
  { id: "caixa", label: "Caixa" },
  { id: "predios", label: "Prédios" },
  { id: "sede", label: "Sede" },
] as const;

type TabId = (typeof TABS)[number]["id"];

/** Partido do jogador: resumo e caixa à esquerda (desktop), abas de trabalho à direita. */
export function PartyHome({ api, worldId, me, rules, partyId, role, onPlayer }: Props) {
  const [party, setParty] = useState<PartyView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [tab, setTab] = useState<TabId>("membros");
  const desktop = useIsDesktop();

  const reload = useCallback(async () => {
    try {
      setParty(await getParty(api, worldId, partyId));
      setError(null);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro ao carregar o partido");
    }
  }, [api, worldId, partyId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  // A obra termina sozinha no servidor: pede o partido de novo quando o prazo passa.
  const onBuilt = useCallback(() => void reload(), [reload]);
  useDeadline(party?.construction?.endsAt, onBuilt);

  const apply = useCallback(
    (result: PartyCommandResult | null) => {
      if (!result) {
        return;
      }
      if (result.party) {
        setParty(result.party);
      }
      onPlayer(result.player);
    },
    [onPlayer],
  );

  if (!party) {
    return error ? (
      <ErrorState message={error} onRetry={() => void reload()} />
    ) : (
      <p className="pol-muted">Carregando o partido...</p>
    );
  }

  const ctx: PartyContext = { api, worldId, me, rules, party, role, apply };
  const requests = handlesRequests(role) ? party.requests.length : 0;
  const elite = eliteCount(party);

  const onTabKey = (event: KeyboardEvent<HTMLDivElement>) => {
    const index = TABS.findIndex((item) => item.id === tab);
    const step = event.key === "ArrowRight" ? 1 : event.key === "ArrowLeft" ? -1 : 0;
    if (step !== 0) {
      const next = TABS[(index + step + TABS.length) % TABS.length].id;
      setTab(next);
      document.getElementById(`aba-partido-${next}`)?.focus();
    }
  };

  return (
    <div className="pol-layout pol-party">
      <aside className="pol-column pol-party-aside" aria-label="Resumo do partido">
        <div className="pol-party-head">
          <span className="pol-party-badge" aria-hidden="true">
            {party.acronym ?? party.name.slice(0, 3).toUpperCase()}
          </span>
          <div className="pol-grow">
            <h2>{party.name}</h2>
            <p className="pol-party-role">{role === "LIDER" ? "Você lidera o partido" : `Você é ${roleLabel[role].toLowerCase()}`}</p>
          </div>
          {!desktop && (
            <div className="pol-party-cash">
              <span className="pol-party-cash-value">{money.format(party.treasury)}</span>
              <span className="pol-muted pol-small">em caixa</span>
            </div>
          )}
        </div>
        <dl className="pol-party-facts">
          {party.acronym && (
            <>
              <dt>Sigla</dt>
              <dd>{party.acronym}</dd>
            </>
          )}
          <dt>Ideologia</dt>
          <dd>{party.ideology ? (ideologyLabel[party.ideology] ?? party.ideology) : "Nenhuma"}</dd>
          <dt>Sede</dt>
          <dd>{party.hqProvinceName}</dd>
          <dt>Membros</dt>
          <dd>
            {party.members.length}, {elite === 1 ? "1 de elite hoje" : `${elite} de elite hoje`}
          </dd>
          <dt>Entrada</dt>
          <dd>{party.openAccess ? "Aberta" : "Por aprovação"}</dd>
        </dl>
        {party.manifesto && (
          <section className="pol-manifesto" aria-label="Manifesto">
            <p className="lbl">Manifesto</p>
            <p className="pol-ink-2 pol-small pol-party-manifesto">{party.manifesto}</p>
          </section>
        )}
        <SpokesArticles api={api} worldId={worldId} partyId={party.id}
          spokesName={party.members.find((m) => m.role === "PORTA_VOZ")?.name ?? null} />
        {desktop && <TreasuryPanel ctx={ctx} />}
      </aside>

      <div className="pol-column">
        <div className="pol-tabs pol-tabs-row" role="tablist" aria-label="Seções do partido" onKeyDown={onTabKey}>
          {TABS.map((item) => (
            <button
              key={item.id}
              id={`aba-partido-${item.id}`}
              type="button"
              role="tab"
              aria-selected={tab === item.id}
              aria-controls="painel-partido"
              tabIndex={tab === item.id ? 0 : -1}
              onClick={() => setTab(item.id)}
            >
              {item.label}
              {item.id === "membros" && requests > 0 && (
                <span className="pol-chip warn pol-tab-badge">{requests === 1 ? "1 pedido" : `${requests} pedidos`}</span>
              )}
            </button>
          ))}
        </div>
        <div id="painel-partido" role="tabpanel" aria-labelledby={`aba-partido-${tab}`} className="pol-column">
          {tab === "membros" && <MembersTab ctx={ctx} />}
          {tab === "caixa" && <TreasuryTab ctx={ctx} showPanel={!desktop} />}
          {tab === "predios" && <BuildingsTab ctx={ctx} />}
          {tab === "sede" && <HqTab ctx={ctx} />}
        </div>
      </div>
    </div>
  );
}
