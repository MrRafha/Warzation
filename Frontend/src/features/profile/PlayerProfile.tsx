import { useCallback, useEffect, useState } from "react";
import { ErrorState } from "../states/States";
import type { ApiClient } from "../../lib/apiClient";
import { sendMessage } from "../chat/chatApi";
import { getTransfers, sendMoney, type TransfersView } from "../diplomacy/diplomacyApi";
import { Avatar } from "./Avatar";
import { BadgesCard } from "../economy/Badges";
import { classLabel, money, number, passiveLabel, skillLabel } from "../economy/format";
import { ProgressBar } from "../economy/ProgressBar";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { cabinetLabel } from "../politics/labels";
import type { CabinetRole } from "../politics/types";
import type { PassiveName, PlayerView, SkillName } from "../world/types";
import { getMe } from "../world/worldApi";
import { ProfileHistory } from "./ProfileHistory";
import { askTelegram, blockPlayer, getProfile } from "./profileApi";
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
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    setProfile(null);
    setLoadError(null);
    getProfile(api, worldId, accountId).then(setProfile, () => setLoadError("Não deu para abrir este jogador."));
  }, [api, worldId, accountId, attempt]);

  const back = (
    <button type="button" className="link-button" onClick={onClose}>
      Voltar
    </button>
  );
  if (!profile) {
    return (
      <section className="tab-panel" aria-label="Perfil do jogador">
        {back}
        {loadError ? (
          <ErrorState message={loadError} onRetry={() => setAttempt((n) => n + 1)} />
        ) : (
          <p className="muted">Carregando...</p>
        )}
      </section>
    );
  }

  const winRate = profile.war.wins + profile.war.losses > 0
    ? Math.round((profile.war.wins * 100) / (profile.war.wins + profile.war.losses))
    : null;
  return (
    <section className="tab-panel prof" aria-labelledby="player-profile-title">
      {back}
      <div className="card prof-head">
        <div className="prof-id">
        <Avatar id={profile.accountId} name={profile.name} size="lg" />
        <div className="prof-id-text">
        <div className="prof-name">
        <h2 id="player-profile-title">
          {profile.partyPrefix ? `[${profile.partyPrefix}] ` : ""}
          {profile.name}
          {profile.king && (
            <span className="king-crown" title={`Rei de ${profile.king.country.name}`}>
              {" "}♛
            </span>
          )}
        </h2>
        <span className="lbl brand">Nv {profile.level}</span>
        </div>
        <p className="sm mut">
          desde {new Date(profile.joinedAt).toLocaleDateString("pt-BR", { month: "short", year: "numeric" })} ·{" "}
          {number.format(profile.rank)}º no ranking
        </p>
        </div>
        </div>
        {profile.king && (
          <p className="small">
            ♛ Rei de {profile.king.country.name}
            {profile.king.days != null && ` há ${profile.king.days} ${profile.king.days === 1 ? "dia" : "dias"}`}
          </p>
        )}
        <div className="prof-links sm">
          <span>
            <span className="mut">Classe</span> {profile.playerClass ? classLabel[profile.playerClass] : "Sem classe"}
          </span>
          <span>
            <span className="mut">Cidadania</span> {profile.citizenship.name}
          </span>
          <span>
            <span className="mut">Partido</span>{" "}
            {profile.party ? `${profile.party.name}${profile.party.leader ? " · líder" : ""}` : "nenhum"}
          </span>
          <span>
            <span className="mut">Em</span> {profile.location.name}
          </span>
        </div>
        {profile.bio && <p className="profile-bio">{profile.bio}</p>}
        <ProgressBar label={`Nível ${profile.level}`} value={profile.xp} max={profile.xpToNextLevel}
          text={`${number.format(profile.xp)}/${number.format(profile.xpToNextLevel)} XP`} />
      </div>

      <div className="card prof-box" aria-label="Posição política">
        <h3 className="lbl">Política</h3>
        {profile.offices.length === 0 ? (
          <p className="muted">Sem cargo.</p>
        ) : (
          <ul className="rows">
            {profile.offices.map((office) => (
              <li key={`${office.kind}-${office.country?.id ?? office.province?.id}`}>{officeText(office)}</li>
            ))}
          </ul>
        )}
      </div>

      <div className="card prof-box" aria-label="Habilidades do jogador">
        <h3 className="lbl">Habilidades</h3>
        <ul className="player-card">
          {(Object.keys(profile.skills) as SkillName[]).map((skill) => (
            <li key={skill}>
              <span>{skillLabel[skill]}</span> {profile.skills[skill]}
            </li>
          ))}
        </ul>
        <h3 className="lbl">Passivas</h3>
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

      <dl className="facts card prof-box prof-facts" aria-label="Informações">
        <dt>XP total</dt>
        <dd>{number.format(profile.totalXp)}</dd>
        <dt>Fábricas</dt>
        <dd>{number.format(profile.factories)}</dd>
        <dt>Reputação</dt>
        <dd>{number.format(profile.reputation)}</dd>
        <dt>Artigos publicados</dt>
        <dd>{number.format(profile.articles)}</dd>
        <dt>Doações</dt>
        <dd>{money.format(profile.donated)}</dd>
        <dt>Dano recente (7 dias)</dt>
        <dd>{number.format(profile.recentDamage)}</dd>
        <dt>No mundo desde</dt>
        <dd>{new Date(profile.joinedAt).toLocaleDateString("pt-BR")}</dd>
        <dt>Guerra</dt>
        <dd>
          {profile.war.wins} vitórias, {profile.war.losses} derrotas
          {winRate != null && ` (${winRate}%)`}, {profile.war.wars} guerras
        </dd>
      </dl>

      <BadgesCard honors={{ badges: profile.badges, warWins: profile.war.wins }} />

      <ProfileHistory api={api} worldId={worldId} accountId={profile.accountId} />

      {!profile.self && (
        <ProfileActions api={api} worldId={worldId} profile={profile} onPlayer={onPlayer} onProfile={setProfile} />
      )}
    </section>
  );
}

type ActionsProps = {
  api: ApiClient;
  worldId: string;
  profile: PlayerProfileView;
  onPlayer: (player: PlayerView) => void;
  onProfile: (profile: PlayerProfileView) => void;
};

/** Mensagem e envio de dinheiro a partir do perfil (Bağış & Para Transferi: valor, continuar e confirmar). */
function ProfileActions({ api, worldId, profile, onPlayer, onProfile }: ActionsProps) {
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

  const telegram = async () => {
    setNotice(null);
    if (await run(() => askTelegram(api, worldId, profile.accountId))) {
      setNotice(`Pedimos o Telegram a ${profile.name} por mensagem.`);
    }
  };
  const toggleBlock = async () => {
    setNotice(null);
    const result = await run(() => blockPlayer(api, worldId, profile.accountId, !profile.blockedByMe));
    if (result) {
      onProfile(result.profile);
      setNotice(result.profile.blockedByMe
        ? `${profile.name} não pode mais mandar mensagens a você.`
        : `${profile.name} pode mandar mensagens de novo.`);
    }
  };

  return (
    <div className="prof-actions" aria-label="Ações">
      <section className="card prof-panel" aria-label="Contato">
        <h3 className="lbl">Contato</h3>
        <div className="prof-row">
          {profile.telegram ? (
            <a className="btn2 sm" href={`https://t.me/${encodeURIComponent(profile.telegram)}`} target="_blank"
              rel="noreferrer">
              Telegram (@{profile.telegram})
            </a>
          ) : (
            <button type="button" className="btn2 sm" disabled={busy} onClick={() => void telegram()}>
              Pedir Telegram
            </button>
          )}
          <button type="button" className={`btn2 sm${profile.blockedByMe ? "" : " prof-danger"}`} disabled={busy}
            onClick={() => void toggleBlock()}>
            {profile.blockedByMe ? "Desbloquear" : "Bloquear"}
          </button>
        </div>

        <div className="prof-field">
          <label htmlFor="perfil-mensagem">Mensagem para {profile.name}</label>
          <div className="prof-compose">
            <textarea id="perfil-mensagem" className="prof-input" rows={2} value={text}
              placeholder="Escreva sua mensagem" onChange={(event) => setText(event.target.value)} />
            <button type="button" className="btn" disabled={busy || text.trim() === ""}
              onClick={() => void message()}>
              Enviar mensagem
            </button>
          </div>
        </div>
      </section>

      <section className="card prof-panel prof-money" aria-label="Enviar dinheiro">
        <h3 className="lbl">Enviar dinheiro</h3>
        {transfers && (
          <p className="sm mut">
            Chega na hora e não volta. A partir do nível {transfers.minLevel}, de {money.format(transfers.min)} a{" "}
            {money.format(transfers.max)} por vez. Você tem{" "}
            <span className="fig prof-ink">{money.format(transfers.money)}</span>.
          </p>
        )}
        {transfers?.problem ? (
          <p className="sm notice">Não dá: {transfers.problem}.</p>
        ) : confirming ? (
          <div className="prof-confirm" role="group" aria-label="Confirmar envio">
            <p>
              Enviar <strong className="fig">{money.format(value)}</strong> para <strong>{profile.name}</strong>?
            </p>
            <div className="prof-row">
              <button type="button" className="btn" disabled={busy} onClick={() => void send()}>
                Confirmar
              </button>
              <button type="button" className="btn2" onClick={() => setConfirming(false)}>
                Cancelar
              </button>
            </div>
          </div>
        ) : (
          <div className="prof-field">
            <label htmlFor="perfil-valor">Valor</label>
            <div className="prof-compose">
              <div className="prof-money-input">
                <span aria-hidden="true">R$</span>
                <input id="perfil-valor" type="number" inputMode="numeric" min={transfers?.min} max={transfers?.max}
                  value={amount} placeholder={transfers ? String(transfers.min) : ""}
                  onChange={(event) => setAmount(event.target.value)} />
              </div>
              <button type="button" className="btn2"
                disabled={!transfers || !(value >= transfers.min) || value > transfers.max || value > transfers.money}
                onClick={() => setConfirming(true)}>
                Continuar
              </button>
            </div>
          </div>
        )}
      </section>
      {notice && (
        <p className="sm prof-ok" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
