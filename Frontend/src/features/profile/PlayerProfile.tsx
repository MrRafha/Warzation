import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { sendMessage } from "../chat/chatApi";
import { getTransfers, sendMoney, type TransfersView } from "../diplomacy/diplomacyApi";
import { BadgesCard } from "../economy/Badges";
import { classLabel, money, number, passiveLabel, skillLabel } from "../economy/format";
import { ProgressBar } from "../economy/ProgressBar";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { cabinetLabel } from "../politics/labels";
import type { CabinetRole } from "../politics/types";
import type { PassiveName, PlayerView, SkillName } from "../world/types";
import { getMe } from "../world/worldApi";
import { getProfile } from "./profileApi";
import type { PlayerProfileView, ProfileOffice } from "./types";

type Props = {
  api: ApiClient;
  worldId: string;
  accountId: string;
  onClose: () => void;
  onPlayer: (player: PlayerView) => void;
};

function officeText(office: ProfileOffice): string {
  switch (office.kind) {
    case "CHEFE_DE_ESTADO":
      return `Chefe de Estado de ${office.country?.name}`;
    case "PRIMEIRO_MINISTRO":
      return `Primeiro-ministro de ${office.country?.name}`;
    case "MINISTRO":
      return `Ministro (${cabinetLabel[office.role as CabinetRole] ?? office.role}) de ${office.country?.name}`;
    case "GOVERNADOR":
      return `Governador de ${office.province?.name}`;
    case "DEPUTADO":
      return `Deputado de ${office.country?.name}`;
  }
}

/** Perfil de outro jogador (Docs/05, 4.17; página Oyuncu Profili): cartões e ações, sem saldo nem diamantes. */
export function PlayerProfile({ api, worldId, accountId, onClose, onPlayer }: Props) {
  const [profile, setProfile] = useState<PlayerProfileView | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);

  useEffect(() => {
    setProfile(null);
    setLoadError(null);
    getProfile(api, worldId, accountId).then(setProfile, () => setLoadError("Jogador não encontrado."));
  }, [api, worldId, accountId]);

  const back = (
    <button type="button" className="link-button" onClick={onClose}>
      Voltar
    </button>
  );
  if (!profile) {
    return (
      <section className="tab-panel" aria-label="Perfil do jogador">
        {back}
        <p className="muted">{loadError ?? "Carregando..."}</p>
      </section>
    );
  }

  const winRate = profile.war.wins + profile.war.losses > 0
    ? Math.round((profile.war.wins * 100) / (profile.war.wins + profile.war.losses))
    : null;
  return (
    <section className="tab-panel" aria-labelledby="player-profile-title">
      {back}
      <div className="card">
        <h2 id="player-profile-title">
          {profile.party && profile.party.acronym ? `[${profile.party.acronym}] ` : ""}
          {profile.name}
        </h2>
        <p className="muted">
          {profile.playerClass ? classLabel[profile.playerClass] : "Sem classe"} · {number.format(profile.rank)}º no
          ranking · {profile.citizenship.name} · em {profile.location.name}
        </p>
        <ProgressBar label={`Nível ${profile.level}`} value={profile.xp} max={profile.xpToNextLevel}
          text={`${number.format(profile.xp)}/${number.format(profile.xpToNextLevel)} XP`} />
      </div>

      <div className="card" aria-label="Posição política">
        <h3>Política</h3>
        {profile.offices.length === 0 ? (
          <p className="muted">Sem cargo.</p>
        ) : (
          <ul className="rows">
            {profile.offices.map((office) => (
              <li key={`${office.kind}-${office.country?.id ?? office.province?.id}`}>{officeText(office)}</li>
            ))}
          </ul>
        )}
        <p>
          Partido: {profile.party ? `${profile.party.name}${profile.party.leader ? " ★ líder" : ""}` : "nenhum"}
        </p>
      </div>

      <div className="card" aria-label="Habilidades do jogador">
        <h3>Habilidades</h3>
        <ul className="player-card">
          {(Object.keys(profile.skills) as SkillName[]).map((skill) => (
            <li key={skill}>
              <span>{skillLabel[skill]}</span> {profile.skills[skill]}
            </li>
          ))}
        </ul>
        <h4>Passivas</h4>
        <ul className="player-card">
          {(Object.keys(profile.passives) as PassiveName[]).map((passive) => (
            <li key={passive}>
              <span>{passiveLabel[passive]}</span> {profile.passives[passive]}
            </li>
          ))}
        </ul>
        <p className="muted small">
          Carreira acadêmica: {profile.academic ? profile.academic.province.name : "nenhuma"}
        </p>
      </div>

      <dl className="facts card" aria-label="Informações">
        <dt>XP total</dt>
        <dd>{number.format(profile.totalXp)}</dd>
        <dt>Fábricas</dt>
        <dd>{number.format(profile.factories)}</dd>
        <dt>Reputação</dt>
        <dd>{number.format(profile.reputation)}</dd>
        <dt>No mundo desde</dt>
        <dd>{new Date(profile.joinedAt).toLocaleDateString("pt-BR")}</dd>
        <dt>Guerra</dt>
        <dd>
          {profile.war.wins} vitórias, {profile.war.losses} derrotas
          {winRate != null && ` (${winRate}%)`}, {profile.war.wars} guerras
        </dd>
      </dl>

      <BadgesCard honors={{ badges: profile.badges, warWins: profile.war.wins }} />

      {!profile.self && (
        <ProfileActions api={api} worldId={worldId} profile={profile} onPlayer={onPlayer} />
      )}
    </section>
  );
}

type ActionsProps = {
  api: ApiClient;
  worldId: string;
  profile: PlayerProfileView;
  onPlayer: (player: PlayerView) => void;
};

/** Mensagem e envio de dinheiro a partir do perfil (Bağış & Para Transferi: valor, continuar e confirmar). */
function ProfileActions({ api, worldId, profile, onPlayer }: ActionsProps) {
  const [text, setText] = useState("");
  const [amount, setAmount] = useState("");
  const [confirming, setConfirming] = useState(false);
  const [transfers, setTransfers] = useState<TransfersView | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const { busy, error, run } = useCommand();

  const loadTransfers = useCallback(() => {
    getTransfers(api, worldId).then(
      (view) => setTransfers(view && typeof view.min === "number" ? view : null),
      () => setTransfers(null),
    );
  }, [api, worldId]);

  useEffect(() => {
    loadTransfers();
  }, [loadTransfers]);

  const value = Number(amount);
  const message = async () => {
    setNotice(null);
    if (await run(() => sendMessage(api, worldId, profile.accountId, text))) {
      setText("");
      setNotice("Mensagem enviada.");
    }
  };
  const send = async () => {
    setNotice(null);
    const result = await run(() => sendMoney(api, worldId, profile.accountId, value));
    setConfirming(false);
    if (result) {
      setTransfers(result.transfers);
      setNotice(`Enviou ${money.format(value)} para ${profile.name}.`);
      setAmount("");
      const me = await run(() => getMe(api, worldId));
      if (me) {
        onPlayer(me);
      }
    }
  };

  return (
    <div className="card" aria-label="Ações">
      <h3>Mensagem</h3>
      <label htmlFor="perfil-mensagem" className="muted small">
        Para {profile.name}
      </label>
      <textarea id="perfil-mensagem" value={text} onChange={(event) => setText(event.target.value)} />
      <button type="button" className="link-button" disabled={busy || text.trim() === ""}
        onClick={() => void message()}>
        Enviar mensagem
      </button>

      <h3>Enviar dinheiro</h3>
      {transfers && (
        <p className="muted small">
          Chega na hora e não volta. Nível {transfers.minLevel}+, de {money.format(transfers.min)} a{" "}
          {money.format(transfers.max)} por vez.
        </p>
      )}
      {transfers?.problem ? (
        <p className="muted small">Não dá: {transfers.problem}.</p>
      ) : confirming ? (
        <p>
          Enviar {money.format(value)} para {profile.name}?{" "}
          <button type="button" className="primary-button" disabled={busy} onClick={() => void send()}>
            Confirmar
          </button>{" "}
          <button type="button" className="link-button" onClick={() => setConfirming(false)}>
            Cancelar
          </button>
        </p>
      ) : (
        <div className="pol-field">
          <label htmlFor="perfil-valor">Valor</label>
          <input id="perfil-valor" type="number" min={transfers?.min} max={transfers?.max} value={amount}
            onChange={(event) => setAmount(event.target.value)} />
          <button type="button" className="link-button"
            disabled={!transfers || !(value >= transfers.min) || value > transfers.max || value > transfers.money}
            onClick={() => setConfirming(true)}>
            Continuar
          </button>
        </div>
      )}
      {notice && (
        <p className="small" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
