import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { newId } from "../../lib/realtimeClient";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { getMe } from "../world/worldApi";

export type IndependenceView = {
  provinceId: string;
  provinceName: string;
  countryId: string;
  countryName: string;
  indexSum: number;
  indexBelow: number;
  provinceProblem: string | null;
  declaration: {
    id: string;
    openedAt: string;
    expiresAt: string;
    status: "ABERTA" | "GUERRA" | "VENCIDA" | "EXPIRADA" | "CANCELADA" | "PREMIADA";
    signers: { accountId: string; name: string | null; motto: string; signedAt: string }[];
    needed: number;
    warId: string | null;
  } | null;
  myProblem: string | null;
  diamonds: number;
  mottoMax: number;
};

type Props = { api: ApiClient; worldId: string; provinceId: string; onPlayer: (player: PlayerView) => void };

const path = (w: string, p: string) =>
  `/api/v1/worlds/${encodeURIComponent(w)}/provinces/${encodeURIComponent(p)}/independence`;

/**
 * Declaração de independência da província (Docs/01, seção 9.6): 3
 * assinaturas em 48 h abrem a guerra contra o Estado.
 */
export function IndependenceCard({ api, worldId, provinceId, onPlayer }: Props) {
  const [view, setView] = useState<IndependenceView | null>(null);
  const [motto, setMotto] = useState("");
  const { busy, error, run } = useCommand();
  const now = useNow();

  const load = useCallback(() => {
    api.get<IndependenceView>(path(worldId, provinceId)).then(
      (result) => setView(typeof result?.indexSum === "number" ? result : null),
      () => setView(null),
    );
  }, [api, worldId, provinceId]);

  useEffect(() => {
    load();
  }, [load]);

  if (!view) {
    return null;
  }

  const declaration = view.declaration;
  const sign = async () => {
    const result = await run(() =>
      api.post<{ independence: IndependenceView }>(`${path(worldId, provinceId)}/sign`, {
        commandId: newId(),
        motto: motto.trim(),
      }),
    );
    if (result) {
      setView(result.independence);
      setMotto("");
      const player = await run(() => getMe(api, worldId));
      if (player) {
        onPlayer(player);
      }
    }
  };
  const expiresIn = declaration ? secondsUntil(declaration.expiresAt, now) : null;

  return (
    <div className="card" aria-label="Independência">
      <h3>Independência de {view.provinceName}</h3>
      <p className="muted small">
        Índices somam {view.indexSum} (a declaração pede menos de {view.indexBelow}). Assinam {declaration?.needed ?? 3}{" "}
        jogadores nível 20+ presentes na província, com conta de 14 dias, por {view.diamonds} diamantes cada, sem
        devolução. Na guerra, qualquer jogador luta, e o dano cai com a distância até a província.
      </p>
      {declaration ? (
        <>
          <p className="small">
            {declaration.status === "GUERRA"
              ? "A declaração virou guerra: lute na tela Guerras."
              : `Assinaturas: ${declaration.signers.length} de ${declaration.needed}` +
                (expiresIn != null && expiresIn > 0 ? `; fecha em ${formatDuration(expiresIn)}.` : ".")}
          </p>
          <ul className="rows" aria-label="Assinaturas">
            {declaration.signers.map((signer) => (
              <li key={signer.accountId} className="small">
                <strong>{signer.name ?? signer.accountId}</strong>: “{signer.motto}”
              </li>
            ))}
          </ul>
        </>
      ) : (
        view.provinceProblem && <p className="muted small">Não dá para declarar: {view.provinceProblem}.</p>
      )}
      {declaration?.status !== "GUERRA" && !view.provinceProblem && (
        <div className="pol-field">
          <label htmlFor="ind-lema">Lema</label>
          <input
            id="ind-lema"
            maxLength={view.mottoMax}
            value={motto}
            onChange={(event) => setMotto(event.target.value)}
          />
          <button
            type="button"
            className="pol-button"
            disabled={busy || view.myProblem != null || motto.trim() === ""}
            onClick={() => void sign()}
          >
            {declaration ? "Assinar a declaração" : "Abrir a declaração"}
          </button>
          {view.myProblem && <span className="muted small"> Não dá: {view.myProblem}.</span>}
        </div>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
