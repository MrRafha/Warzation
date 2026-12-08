import { useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { getProfile, saveProfileSettings } from "./profileApi";

type Props = { api: ApiClient; worldId: string; accountId: string };

/** Configurações do perfil: biografia, Telegram e a sigla do partido antes do nome. */
export function ProfileSettings({ api, worldId, accountId }: Props) {
  const [bio, setBio] = useState("");
  const [telegram, setTelegram] = useState("");
  const [showPartyPrefix, setShowPartyPrefix] = useState(false);
  const [saved, setSaved] = useState(false);
  const { busy, error, run } = useCommand();

  useEffect(() => {
    let alive = true;
    getProfile(api, worldId, accountId).then((profile) => {
      if (!alive) return;
      setBio(profile.bio ?? "");
      setTelegram(profile.telegram ?? "");
      setShowPartyPrefix(profile.showPartyPrefix ?? false);
    }, () => undefined);
    return () => {
      alive = false;
    };
  }, [api, worldId, accountId]);

  const save = async () => {
    setSaved(false);
    const result = await run(() => saveProfileSettings(api, worldId, { bio, telegram, showPartyPrefix }));
    if (result) {
      setBio(result.profile.bio ?? "");
      setTelegram(result.profile.telegram ?? "");
      setSaved(true);
    }
  };

  return (
    <div className="card" aria-label="Configurações do perfil">
      <h3>Configurações do perfil</h3>
      <label className="profile-field">
        Biografia
        <textarea value={bio} maxLength={500} rows={3} onChange={(e) => setBio(e.target.value)} />
      </label>
      <label className="profile-field">
        Telegram
        <input value={telegram} placeholder="@seu_nome" onChange={(e) => setTelegram(e.target.value)} />
      </label>
      <label className="small">
        <input type="checkbox" checked={showPartyPrefix} onChange={(e) => setShowPartyPrefix(e.target.checked)} />{" "}
        Mostrar a sigla do partido antes do nome
      </label>
      <div>
        <button type="button" className="pol-button" disabled={busy} onClick={() => void save()}>
          Salvar
        </button>
        {saved && <span className="small" role="status"> Salvo.</span>}
      </div>
      <ErrorLine message={error} />
    </div>
  );
}
