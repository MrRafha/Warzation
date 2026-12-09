import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { bumpPhoto, photoProblem, shrinkPhoto } from "../../lib/photos";
import { number } from "../economy/format";
import type { RulesView } from "../economy/types";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { renamePlayer, uploadPhoto } from "../world/tutorialApi";
import { Avatar } from "./Avatar";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

/** Foto e nome do próprio perfil: a foto troca a cada 2 dias; o nome custa diamantes. */
export function IdentityCard({ api, worldId, me, rules, onPlayer }: Props) {
  const renameCost = rules?.profile?.renameDiamonds ?? 250;
  const photoHours = rules?.profile?.photoEveryHours ?? 48;
  const [preview, setPreview] = useState<string | null>(null);
  const [pickError, setPickError] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [confirming, setConfirming] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const { busy, error, run } = useCommand();

  async function pick(file: File | undefined) {
    setPickError(null);
    setNotice(null);
    if (!file) return;
    const problem = photoProblem(file);
    if (problem) {
      setPickError(problem);
      return;
    }
    try {
      setPreview(await shrinkPhoto(file));
    } catch (caught) {
      setPickError(caught instanceof Error ? caught.message : "Não deu para abrir essa imagem.");
    }
  }

  async function savePhoto() {
    if (!preview) return;
    const result = await run(() => uploadPhoto(api, worldId, preview));
    if (result) {
      bumpPhoto(me.accountId);
      setPreview(null);
      setNotice("Foto trocada.");
      onPlayer(result.player);
    }
  }

  const trimmed = name.trim().replace(/\s+/g, " ");
  const free = !me.skills.playerClass.current;
  const cost = free ? 0 : renameCost;
  const canRename = trimmed.length >= 3 && trimmed.length <= 50 && trimmed !== me.name && me.diamonds >= cost;

  async function rename() {
    const result = await run(() => renamePlayer(api, worldId, trimmed));
    setConfirming(false);
    if (result) {
      setName("");
      setNotice(`Agora você é ${result.player.name}.`);
      onPlayer(result.player);
    }
  }

  return (
    <section className="card prof-panel" aria-label="Foto e nome">
      <h3 className="lbl">Foto e nome</h3>

      <div className="prof-photo">
        <Avatar id={me.accountId} name={me.name} size="xl" photoUrl={preview} />
        <div className="prof-field">
          <label className="btn2 sm prof-file">
            Escolher foto
            <input type="file" accept="image/png,image/jpeg,image/webp"
              onChange={(event) => void pick(event.target.files?.[0])} />
          </label>
          <span className="sm mut">JPG, PNG ou WEBP até 5 MB. Dá para trocar a cada {photoHours} horas.</span>
          {pickError && <span className="sm notice">{pickError}</span>}
          {preview && (
            <div className="prof-row">
              <button type="button" className="btn sm" disabled={busy} onClick={() => void savePhoto()}>
                Salvar foto
              </button>
              <button type="button" className="btn2 sm" disabled={busy} onClick={() => setPreview(null)}>
                Cancelar
              </button>
            </div>
          )}
        </div>
      </div>

      <div className="prof-field">
        <label htmlFor="perfil-nome">Novo nome</label>
        {confirming ? (
          <div className="prof-confirm" role="group" aria-label="Confirmar nome">
            <p>
              Trocar <strong>{me.name}</strong> por <strong>{trimmed}</strong>
              {cost > 0 ? (
                <>
                  {" "}por <strong className="fig">{number.format(cost)}</strong> diamantes?
                </>
              ) : (
                "?"
              )}
            </p>
            <div className="prof-row">
              <button type="button" className="btn" disabled={busy} onClick={() => void rename()}>
                Confirmar
              </button>
              <button type="button" className="btn2" onClick={() => setConfirming(false)}>
                Cancelar
              </button>
            </div>
          </div>
        ) : (
          <div className="prof-compose">
            <input id="perfil-nome" className="prof-input" value={name} maxLength={50} placeholder={me.name}
              onChange={(event) => setName(event.target.value)} />
            <button type="button" className="btn2" disabled={busy || !canRename} onClick={() => setConfirming(true)}>
              Trocar nome
            </button>
          </div>
        )}
        <span className="sm mut">
          Custa {number.format(renameCost)} diamantes; você tem {number.format(me.diamonds)}.
        </span>
      </div>
      {notice && (
        <p className="sm prof-ok" role="status">
          {notice}
        </p>
      )}
      <ErrorLine message={error} />
    </section>
  );
}
