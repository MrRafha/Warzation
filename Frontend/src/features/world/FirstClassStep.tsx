import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { ClassCard } from "../economy/ClassCard";
import { chooseClass } from "../economy/economyApi";
import type { RulesView } from "../economy/types";
import { ErrorLine, useCommand } from "../economy/useCommand";
import { Avatar } from "../profile/Avatar";
import { bumpPhoto, photoProblem, shrinkPhoto } from "../../lib/photos";
import { renamePlayer, uploadPhoto } from "./tutorialApi";
import type { PlayerView } from "./types";
import "../../styles/tutorial.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: RulesView | null;
  onPlayer: (player: PlayerView) => void;
};

/**
 * Tutorial, passo 1 (design/telas/escuro/TutorialPerfil): nome, foto e
 * classe logo ao entrar, antes do resto do jogo. A classe não muda depois
 * (fica travada pelos dias da regra).
 */
export function FirstClassStep({ api, worldId, me, rules, onPlayer }: Props) {
  const { busy, error, run } = useCommand();
  const [name, setName] = useState(me.name);
  const [photo, setPhoto] = useState<string | null>(null);
  const [photoError, setPhotoError] = useState<string | null>(null);
  const where = [me.location?.name, me.citizenship?.name].filter(Boolean).join(", ");

  async function pick(file: File | undefined) {
    setPhotoError(null);
    if (!file) return;
    const problem = photoProblem(file);
    if (problem) {
      setPhotoError(problem);
      return;
    }
    try {
      setPhoto(await shrinkPhoto(file));
    } catch (caught) {
      setPhotoError(caught instanceof Error ? caught.message : "Não deu para abrir essa imagem.");
    }
  }

  const choose = async (value: Parameters<typeof chooseClass>[2]) => {
    // Nome e foto são o melhor esforço: sem a rota no servidor, o tutorial segue.
    const trimmed = name.trim();
    if (trimmed && trimmed !== me.name) {
      await renamePlayer(api, worldId, trimmed).catch(() => undefined);
    }
    if (photo) {
      const saved = await uploadPhoto(api, worldId, photo).catch(() => null);
      if (saved) {
        bumpPhoto(me.accountId);
      }
    }
    const result = await run(() => chooseClass(api, worldId, value));
    if (result) {
      onPlayer(result.player);
    }
  };

  return (
    <div className="tut-backdrop">
      <section className="tut-dialog" role="dialog" aria-modal="true" aria-labelledby="first-class-title">
        <div className="tut-steps" aria-hidden="true">
          {Array.from({ length: 6 }, (_, i) => (
            <span key={i} className={i === 0 ? "on" : ""} />
          ))}
        </div>
        <div>
          <p className="lbl">Passo 1 de 6 · seu perfil</p>
          <h2 id="first-class-title">Bem-vindo</h2>
          <p className="tut-lead">Quem é você em Warzation?</p>
          {where && <p className="sm mut">Você começa em {where}.</p>}
          <p className="sm mut">Nome, foto e classe aparecem para todos. A classe não muda depois.</p>
        </div>

        <div className="tut-photo">
          {photo ? (
            <img className="avatar avatar-lg" src={photo} alt="Sua foto" width={64} height={64} />
          ) : (
            <Avatar id={me.accountId} name={name || me.name} size="lg" />
          )}
          <div>
            <label className="btn2 tut-upload">
              Enviar foto
              <input type="file" accept="image/png,image/jpeg,image/webp" onChange={(event) => void pick(event.target.files?.[0])} />
            </label>
            <span className="sm mut">JPG, PNG ou WEBP, até 5 MB. Ajuda a não te confundirem com outra pessoa.</span>
            {photoError && <span className="sm tut-error">{photoError}</span>}
          </div>
        </div>

        <label className="sm mut tut-field">
          Nome no jogo
          <input type="text" maxLength={50} value={name} onChange={(event) => setName(event.target.value)} />
          <span className="tut-hint">
            <span>Pode repetir com outros jogadores; seu id é único.</span>
            <span className="fig">{name.length}/50</span>
          </span>
        </label>

        <ClassCard me={me} rules={rules} busy={busy} onChoose={(value) => void choose(value)} />
        <ErrorLine message={error} />
      </section>
    </div>
  );
}
