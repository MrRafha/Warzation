import { useCallback, useEffect, useMemo, useState } from "react";
import { ErrorState } from "../../states/States";
import { ApiError, type ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import type { PlayerView } from "../../world/types";
import { ideologyLabel, partyColors } from "../labels";
import { foundParty, joinParty, leaveParty, listParties } from "../politicsApi";
import type { PartyCommandResult, PartySummary, PoliticsRules } from "../types";
import { PartyTag } from "../ui";
import { Blocked } from "./shared";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  onPlayer: (player: PlayerView) => void;
};

/** Jogador sem partido: os partidos do país de cidadania e o formulário para fundar um. */
export function NoParty({ api, worldId, me, rules, onPlayer }: Props) {
  const [parties, setParties] = useState<PartySummary[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const countryId = me.citizenship.id;

  const reload = useCallback(async () => {
    try {
      setParties(await listParties(api, worldId, countryId));
      setLoadError(null);
    } catch (caught) {
      setLoadError(caught instanceof ApiError ? caught.message : "Erro ao carregar os partidos");
    }
  }, [api, worldId, countryId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  const apply = (result: PartyCommandResult | null) => {
    if (result) {
      onPlayer(result.player);
      void reload();
    }
  };

  return (
    <div className="pol-layout pol-party-none">
      <div className="pol-column">
        <FoundForm api={api} worldId={worldId} me={me} rules={rules} onResult={apply} />
      </div>
      <section className="pol-section" aria-labelledby="partidos-do-pais">
        <div className="pol-section-head">
          <h2 id="partidos-do-pais">Partidos de {me.citizenship.name}</h2>
          {parties && <span className="pol-muted pol-small">{parties.length === 1 ? "1 partido" : `${parties.length} partidos`}</span>}
        </div>
        <p className="pol-ink-2">Você não é membro de nenhum partido. Entre num aberto, peça entrada num fechado ou funde o seu.</p>
        {loadError && <ErrorState message={loadError} onRetry={() => void reload()} />}
        {parties === null && !loadError && <p className="pol-muted">Carregando os partidos...</p>}
        {parties && parties.length === 0 && <p className="pol-muted">Ainda não há partido neste país.</p>}
        {parties && parties.length > 0 && (
          <PartyList api={api} worldId={worldId} me={me} parties={parties} onResult={apply} />
        )}
      </section>
    </div>
  );
}

function PartyList({
  api,
  worldId,
  me,
  parties,
  onResult,
}: {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  parties: PartySummary[];
  onResult: (result: PartyCommandResult | null) => void;
}) {
  const { busy, error, run } = useCommand();
  const colors = useMemo(() => partyColors(parties.map((p) => p.id), null), [parties]);
  const pending = me.partyRequestId;

  return (
    <>
      <ul className="pol-list" aria-label="Partidos do país">
        {parties.map((party) => {
          const label = party.acronym ? `${party.acronym} ${party.name}` : party.name;
          return (
            <li key={party.id} aria-label={party.name}>
              <div className="pol-grow">
                <PartyTag color={colors.get(party.id)}>
                  {party.acronym && <strong className="pol-party-acronym">{party.acronym}</strong>}
                  <span>{party.name}</span>
                </PartyTag>
                <p className="pol-small pol-muted">
                  {party.ideology ? (ideologyLabel[party.ideology] ?? party.ideology) : "Sem ideologia"}
                  {", "}
                  {party.members === 1 ? "1 membro" : `${party.members} membros`}
                  {", líder "}
                  {party.leaderName}
                </p>
              </div>
              <span className={`pol-chip${party.openAccess ? " accent" : ""}`}>
                {party.openAccess ? "Aberto" : "Fechado, por aprovação"}
              </span>
              {pending === party.id ? (
                <div className="pol-actions">
                  <span className="pol-chip warn">Pedido enviado</span>
                  <button
                    type="button"
                    className="pol-button danger"
                    disabled={busy}
                    aria-label={`Cancelar pedido ao ${label}`}
                    onClick={async () => onResult(await run(() => leaveParty(api, worldId, party.id)))}
                  >
                    Cancelar pedido
                  </button>
                </div>
              ) : pending ? (
                <Blocked reason="Cancele o pedido pendente antes">
                  {(id) => (
                    <button type="button" className="pol-button" disabled aria-describedby={id}>
                      {party.openAccess ? "Entrar" : "Pedir entrada"}
                    </button>
                  )}
                </Blocked>
              ) : (
                <button
                  type="button"
                  className="pol-button accent"
                  disabled={busy}
                  aria-label={`${party.openAccess ? "Entrar no" : "Pedir entrada no"} ${label}`}
                  onClick={async () => onResult(await run(() => joinParty(api, worldId, party.id)))}
                >
                  {party.openAccess ? "Entrar" : "Pedir entrada"}
                </button>
              )}
            </li>
          );
        })}
      </ul>
      <ErrorLine message={error} />
    </>
  );
}

function FoundForm({
  api,
  worldId,
  me,
  rules,
  onResult,
}: {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  onResult: (result: PartyCommandResult | null) => void;
}) {
  const { busy, error, run } = useCommand();
  const [name, setName] = useState("");
  const trimmed = name.trim();

  let reason: string | null = null;
  if (rules && me.level < rules.partyFoundLevel) {
    reason = `Fundar partido exige nível ${rules.partyFoundLevel}; você está no ${me.level}`;
  } else if (me.travel) {
    reason = "A sede é a província onde você está; espere a viagem terminar";
  } else if (rules && (trimmed.length < rules.partyNameMin || trimmed.length > rules.partyNameMax)) {
    reason = `O nome tem de ${rules.partyNameMin} a ${rules.partyNameMax} caracteres`;
  } else if (!rules && trimmed.length === 0) {
    reason = "Escreva o nome do partido";
  }

  const submit = async () => {
    const result = await run(() => foundParty(api, worldId, trimmed));
    if (result) {
      setName("");
      onResult(result);
    }
  };

  return (
    <section className="pol-well" aria-labelledby="fundar-partido">
      <h2 id="fundar-partido">Fundar partido</h2>
      <p className="pol-ink-2 pol-small">
        A sede fica em <strong>{me.location.name}</strong>, a província onde você está. Você vira o líder.
      </p>
      <label className="pol-field">
        <span>Nome do partido</span>
        <input
          value={name}
          maxLength={rules?.partyNameMax}
          onChange={(event) => setName(event.target.value)}
          aria-describedby="fundar-ajuda"
        />
      </label>
      <p id="fundar-ajuda" className="pol-help">
        {rules
          ? `De ${rules.partyNameMin} a ${rules.partyNameMax} caracteres. Exige nível ${rules.partyFoundLevel}.`
          : "O nome não pode repetir o de outro partido do mundo."}
      </p>
      {reason ? (
        <Blocked reason={reason}>
          {(id) => (
            <button type="button" className="pol-button primary" disabled aria-describedby={id}>
              Fundar partido
            </button>
          )}
        </Blocked>
      ) : (
        <div className="pol-actions">
          <button type="button" className="pol-button primary" disabled={busy} onClick={() => void submit()}>
            Fundar partido
          </button>
        </div>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
