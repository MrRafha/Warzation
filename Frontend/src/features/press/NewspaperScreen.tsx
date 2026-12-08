import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { getInbox } from "../chat/chatApi";
import { NewspaperAds } from "./NewspaperAds";
import { NewspaperOwnerPanel } from "./NewspaperOwnerPanel";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import {
  answerOfficial,
  closeNewspaper,
  inviteOfficial,
  getNewspaper,
  inviteToNewspaper,
  LANGUAGE_NAMES,
  publishInNewspaper,
  removeFromStaff,
  ROLE_NAMES,
  setHeadline,
  subscribeNewspaper,
  withdrawArticle,
  type NewspaperResult,
  type NewspaperRole,
  type NewspaperView,
} from "./pressApi";
import { PlayerLink } from "../profile/PlayerLink";

type Props = {
  api: ApiClient;
  worldId: string;
  newspaperId: string;
  myId: string;
  onBack: () => void;
  onOpenArticle: (articleId: string) => void;
};

type Contact = { accountId: string; name: string; countryName: string | null };

const INVITABLE: NewspaperRole[] = ["EDITOR_CHEFE", "EDITOR", "COLUNISTA", "REPORTER"];

/** Um jornal: manchete, textos, equipe, convites, assinatura e, para o dono, fechar. */
export function NewspaperScreen({ api, worldId, newspaperId, myId, onBack, onOpenArticle }: Props) {
  const [view, setView] = useState<NewspaperView | null>(null);
  const [contacts, setContacts] = useState<Contact[]>([]);
  const [invite, setInvite] = useState<{ accountId: string; role: NewspaperRole }>({ accountId: "", role: "REPORTER" });
  const [draft, setDraft] = useState({ language: "PT", title: "", body: "" });
  const [confirmClose, setConfirmClose] = useState(false);
  const { busy, error, run } = useCommand();

  const load = useCallback(async () => {
    const result = await run(() => getNewspaper(api, worldId, newspaperId));
    if (result) {
      setView(result);
    }
  }, [api, worldId, newspaperId, run]);

  useEffect(() => {
    void load();
  }, [load]);

  const manages = view?.myRole === "DONO" || view?.myRole === "EDITOR_CHEFE";
  useEffect(() => {
    if (manages) {
      getInbox(api, worldId).then(
        (inbox) => setContacts(Array.isArray(inbox?.contacts) ? inbox.contacts : []),
        () => setContacts([]),
      );
    }
  }, [api, worldId, manages]);

  const apply = async (action: () => Promise<NewspaperResult>) => {
    const result = await run(action);
    if (result) {
      setView(result.newspaper);
    }
    return result;
  };

  if (!view) {
    return (
      <div>
        <button type="button" className="link-button" onClick={onBack}>
          Voltar
        </button>
        <ErrorLine message={error} />
      </div>
    );
  }

  const card = view.newspaper;
  const general = card.language === "GERAL";
  const choosesHeadline = view.myRole === "DONO" || view.myRole === "EDITOR_CHEFE" || view.myRole === "EDITOR";
  const roles = INVITABLE.filter(
    (role) => (view.openSlots[role] ?? 0) > 0 && (role !== "EDITOR_CHEFE" || view.myRole === "DONO"),
  );

  return (
    <div aria-label="Jornal">
      <button type="button" className="link-button" onClick={onBack}>
        Voltar
      </button>
      <h2>{card.name}</h2>
      {card.slogan && <p className="muted">{card.slogan}</p>}
      <p className="muted small">
        {card.ownerName ?? card.ownerId} · {general ? "Geral" : (LANGUAGE_NAMES[card.language] ?? card.language)} · sede
        em {card.provinceName} · {number.format(card.subscribers)} assinantes
        {view.myRole === "DONO" && ` · caixa ${money.format(view.treasury)}`}
        {!view.open && " · fechado"}
      </p>
      {view.official && <p className="small">Jornal oficial de {view.countryName}.</p>}
      {view.sealed && (
        <p className="small">
          Selado pela censura de {view.countryName}: não publica até a censura acabar, a sede sair do país ou o jornal
          virar o oficial. Ler, assinar e anunciar continuam.
        </p>
      )}
      {view.officialInvited && (
        <p className="small">
          O chefe de Estado de {view.countryName} convidou este jornal para ser o oficial.{" "}
          <button
            type="button"
            className="link-button"
            disabled={busy}
            onClick={() => void apply(() => answerOfficial(api, worldId, card.id, true))}
          >
            Aceitar
          </button>{" "}
          <button
            type="button"
            className="link-button"
            disabled={busy}
            onClick={() => void apply(() => answerOfficial(api, worldId, card.id, false))}
          >
            Recusar
          </button>
        </p>
      )}
      {view.canInviteOfficial && (
        <p>
          <button
            type="button"
            className="link-button"
            disabled={busy}
            onClick={() => void apply(() => inviteOfficial(api, worldId, card.id))}
          >
            Convidar para jornal oficial de {view.countryName}
          </button>
        </p>
      )}
      {view.open && (
        <p>
          {view.subscribed ? (
            <button
              type="button"
              className="link-button"
              disabled={busy}
              onClick={() => void apply(() => subscribeNewspaper(api, worldId, card.id, false))}
            >
              Cancelar assinatura
            </button>
          ) : view.subscribeProblem ? (
            <span className="muted small">Assinar: {view.subscribeProblem}.</span>
          ) : (
            <button
              type="button"
              className="pol-button"
              disabled={busy}
              onClick={() => void apply(() => subscribeNewspaper(api, worldId, card.id, true))}
            >
              Assinar
            </button>
          )}
        </p>
      )}
      <ErrorLine message={error} />

      <NewspaperAds api={api} worldId={worldId} view={view} busy={busy} apply={apply} />

      {view.headline && (
        <div className="card" aria-label="Manchete">
          <p className="muted small">Manchete</p>
          <button type="button" className="link-button" onClick={() => onOpenArticle(view.headline!.id)}>
            <strong>{view.headline.title}</strong>
          </button>
          <p className="small">{view.headline.preview}</p>
        </div>
      )}

      <h3>Textos</h3>
      {view.articles.length === 0 ? (
        <p className="muted small">Nenhum texto ainda.</p>
      ) : (
        <ul className="rows" aria-label="Textos do jornal">
          {view.articles.map((article) => (
            <li key={article.id}>
              <button type="button" className="link-button" onClick={() => onOpenArticle(article.id)}>
                {article.title}
              </button>{" "}
              <span className="muted small">
                <PlayerLink accountId={article.authorId}>{article.authorName ?? article.authorId}</PlayerLink> ·{" "}
                {article.score} pontos
              </span>
              {choosesHeadline && view.headline?.id !== article.id && (
                <>
                  {" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => void apply(() => setHeadline(api, worldId, card.id, article.id))}
                  >
                    Pôr na manchete
                  </button>
                </>
              )}
              {manages && (
                <>
                  {" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => void apply(() => withdrawArticle(api, worldId, card.id, article.id))}
                  >
                    Retirar
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}

      {view.myRole && view.open && (
        <div className="card" aria-label="Publicar no jornal">
          <h3>Publicar em nome do jornal</h3>
          {view.publishProblem ? (
            <p className="muted small">Não dá: {view.publishProblem}.</p>
          ) : (
            <>
              {general && (
                <div className="pol-field">
                  <label htmlFor="jornal-texto-idioma">Idioma do texto</label>
                  <select
                    id="jornal-texto-idioma"
                    value={draft.language}
                    onChange={(event) => setDraft({ ...draft, language: event.target.value })}
                  >
                    {Object.entries(LANGUAGE_NAMES).map(([code, label]) => (
                      <option key={code} value={code}>
                        {label}
                      </option>
                    ))}
                  </select>
                </div>
              )}
              <div className="pol-field">
                <label htmlFor="jornal-texto-titulo">Título do texto</label>
                <input
                  id="jornal-texto-titulo"
                  value={draft.title}
                  onChange={(event) => setDraft({ ...draft, title: event.target.value })}
                />
              </div>
              <div className="pol-field">
                <label htmlFor="jornal-texto-corpo">Texto do jornal</label>
                <textarea
                  id="jornal-texto-corpo"
                  rows={6}
                  value={draft.body}
                  onChange={(event) => setDraft({ ...draft, body: event.target.value })}
                />
              </div>
              <p className="muted small">Cada membro publica 1 texto por dia; retirar não devolve a vez.</p>
              <button
                type="button"
                className="pol-button"
                disabled={busy || draft.title.trim() === "" || draft.body.trim() === ""}
                onClick={() =>
                  void run(() =>
                    publishInNewspaper(api, worldId, card.id, draft.language, draft.title, draft.body),
                  ).then((result) => {
                    if (result) {
                      setDraft({ ...draft, title: "", body: "" });
                      void load();
                    }
                  })
                }
              >
                Publicar no jornal
              </button>
            </>
          )}
        </div>
      )}

      <h3>Equipe</h3>
      <ul className="rows" aria-label="Equipe do jornal">
        {view.staff.map((member) => (
          <li key={member.accountId} className="small">
            {member.name ?? member.accountId}: {ROLE_NAMES[member.role].toLowerCase()}
            {member.postedToday && <span className="muted"> (já publicou hoje)</span>}
            {member.role !== "DONO" &&
              (member.accountId === myId ||
                (manages && (member.role !== "EDITOR_CHEFE" || view.myRole === "DONO"))) && (
                <>
                  {" "}
                  <button
                    type="button"
                    className="link-button"
                    disabled={busy}
                    onClick={() => void apply(() => removeFromStaff(api, worldId, card.id, member.accountId))}
                  >
                    {member.accountId === myId ? "Sair da equipe" : "Tirar da equipe"}
                  </button>
                </>
              )}
          </li>
        ))}
      </ul>
      {manages && view.open && (
        <>
          {view.invites.length > 0 && (
            <p className="muted small">
              Convites pendentes:{" "}
              {view.invites
                .map((item) => `${item.name ?? item.accountId} (${ROLE_NAMES[item.role].toLowerCase()})`)
                .join(", ")}
              .
            </p>
          )}
          {roles.length > 0 && (
            <div className="pol-field">
              <label htmlFor="jornal-convidar">Convidar</label>
              <select
                id="jornal-convidar"
                value={invite.accountId}
                onChange={(event) => setInvite({ ...invite, accountId: event.target.value })}
              >
                <option value="">Escolha um jogador</option>
                {contacts.map((contact) => (
                  <option key={contact.accountId} value={contact.accountId}>
                    {contact.name}
                  </option>
                ))}
              </select>
              <label htmlFor="jornal-cargo">Cargo</label>
              <select
                id="jornal-cargo"
                value={roles.includes(invite.role) ? invite.role : roles[0]}
                onChange={(event) => setInvite({ ...invite, role: event.target.value as NewspaperRole })}
              >
                {roles.map((role) => (
                  <option key={role} value={role}>
                    {ROLE_NAMES[role]} ({view.openSlots[role]} {view.openSlots[role] === 1 ? "vaga" : "vagas"})
                  </option>
                ))}
              </select>
              <button
                type="button"
                className="pol-button"
                disabled={busy || invite.accountId === ""}
                onClick={() =>
                  void apply(() =>
                    inviteToNewspaper(
                      api,
                      worldId,
                      card.id,
                      invite.accountId,
                      roles.includes(invite.role) ? invite.role : roles[0],
                    ),
                  )
                }
              >
                Convidar
              </button>
            </div>
          )}
        </>
      )}

      {view.myRole === "DONO" && view.open && (
        <NewspaperOwnerPanel api={api} worldId={worldId} view={view} busy={busy} apply={apply} />
      )}

      {view.myRole === "DONO" && view.open && (
        <div className="card" aria-label="Fechar jornal">
          {confirmClose ? (
            <>
              <p className="small">
                Fechar é <strong>irreversível</strong>: o jornal perde equipe, assinantes e convites. Os textos ficam
                com os autores e o caixa vai para você.
              </p>
              <button
                type="button"
                className="pol-button"
                disabled={busy}
                onClick={() => void apply(() => closeNewspaper(api, worldId, card.id))}
              >
                Fechar o jornal para sempre
              </button>{" "}
              <button type="button" className="link-button" onClick={() => setConfirmClose(false)}>
                Não fechar
              </button>
            </>
          ) : view.closeProblem ? (
            <p className="muted small">Fechar o jornal: {view.closeProblem}.</p>
          ) : (
            <button type="button" className="link-button" onClick={() => setConfirmClose(true)}>
              Fechar o jornal
            </button>
          )}
        </div>
      )}
    </div>
  );
}
