import { useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { getProfile, saveProfileSettings } from "./profileApi";

type Props = { api: ApiClient; worldId: string; accountId: string };

/**
 * Contatos que o jogador mostra no perfil. Para entrar outro (o Discord está
 * previsto), basta uma linha aqui e o campo no servidor.
 */
type ContactKey = "telegram";
const CONTACTS: Array<{ key: ContactKey; label: string; prefix: string; placeholder: string; icon: ReactNode }> = [
  {
    key: "telegram",
    label: "Telegram",
    prefix: "@",
    placeholder: "seu_nome",
    icon: <path d="M21 4L3 11l6 2 2 6 3-4 5 4z M9 13l8-6" />,
  },
];

const BIO_MAX = 500;

/** Configurações do perfil: biografia, contatos e a sigla do partido antes do nome. */
export function ProfileSettings({ api, worldId, accountId }: Props) {
  const [bio, setBio] = useState("");
  const [contacts, setContacts] = useState<Record<ContactKey, string>>({ telegram: "" });
  const [showPartyPrefix, setShowPartyPrefix] = useState(false);
  const [saved, setSaved] = useState(false);
  const { busy, error, run } = useCommand();

  useEffect(() => {
    let alive = true;
    getProfile(api, worldId, accountId).then((profile) => {
      if (!alive) return;
      setBio(profile.bio ?? "");
      setContacts({ telegram: profile.telegram ?? "" });
      setShowPartyPrefix(profile.showPartyPrefix ?? false);
    }, () => undefined);
    return () => {
      alive = false;
    };
  }, [api, worldId, accountId]);

  const save = async () => {
    setSaved(false);
    const result = await run(() =>
      saveProfileSettings(api, worldId, { bio, telegram: contacts.telegram, showPartyPrefix }),
    );
    if (result) {
      setBio(result.profile.bio ?? "");
      setContacts({ telegram: result.profile.telegram ?? "" });
      setSaved(true);
    }
  };

  return (
    <section className="card prof-panel prof-settings" aria-label="Configurações do perfil">
      <h3 className="lbl">Configurações do perfil</h3>

      <div className="prof-field">
        <label htmlFor="perfil-bio">Biografia</label>
        <textarea
          id="perfil-bio"
          className="prof-input"
          value={bio}
          maxLength={BIO_MAX}
          rows={4}
          placeholder="Conte quem você é no jogo: ideias, partido, o que procura."
          onChange={(e) => setBio(e.target.value)}
        />
        <span className="sm mut prof-count">
          {bio.length}/{BIO_MAX}
        </span>
      </div>

      <fieldset className="prof-contacts">
        <legend className="lbl">Contatos</legend>
        {CONTACTS.map((contact) => (
          <div key={contact.key} className="prof-field">
            <label htmlFor={`perfil-${contact.key}`}>{contact.label}</label>
            <div className={`prof-contact prof-contact-${contact.key}`}>
              <svg viewBox="0 0 24 24" aria-hidden="true">
                {contact.icon}
              </svg>
              <span className="prof-contact-prefix" aria-hidden="true">
                {contact.prefix}
              </span>
              <input
                id={`perfil-${contact.key}`}
                value={contacts[contact.key]}
                placeholder={contact.placeholder}
                onChange={(e) => setContacts({ ...contacts, [contact.key]: e.target.value })}
              />
            </div>
          </div>
        ))}
      </fieldset>

      <label className="prof-check">
        <input type="checkbox" checked={showPartyPrefix} onChange={(e) => setShowPartyPrefix(e.target.checked)} />
        Mostrar a sigla do partido antes do nome
      </label>

      <div className="prof-row">
        <button type="button" className="btn" disabled={busy} onClick={() => void save()}>
          Salvar
        </button>
        {saved && (
          <span className="sm prof-ok" role="status">
            Salvo.
          </span>
        )}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
