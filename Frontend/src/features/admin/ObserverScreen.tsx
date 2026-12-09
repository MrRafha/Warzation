import { useCallback, useMemo, useState } from "react";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { loadScenarioFromApi } from "../map/scenario";
import { WorldScreen } from "../world/WorldScreen";
import "../../styles/admin-observer.css";

/**
 * Modo observador (design/telas/escuro/AdminObservador): o admin vê o mundo
 * como um jogador, sem perfil próprio, para checar denúncias e tirar prints
 * antes de banir. As leituras vão com o token de admin; toda ação de jogo é
 * bloqueada aqui mesmo, antes de sair do navegador.
 */
export function observerApi(api: ApiClient, adminToken: string): ApiClient {
  return {
    get: (path, options) =>
      api.get(path, { ...options, headers: { ...options?.headers, "X-Admin-Token": adminToken } }),
    post: () => Promise.reject(new ApiError("http", "Ação desativada no modo observador.", 403)),
  };
}

/** Tira um print da aba com a captura de tela do próprio navegador e baixa como PNG. */
async function captureTab(): Promise<string | null> {
  const media = navigator.mediaDevices as MediaDevices & {
    getDisplayMedia?: (options: unknown) => Promise<MediaStream>;
  };
  if (!media?.getDisplayMedia) {
    return "Este navegador não permite capturar a tela.";
  }
  let stream: MediaStream | null = null;
  try {
    stream = await media.getDisplayMedia({ video: { displaySurface: "browser" }, preferCurrentTab: true, audio: false });
    const video = document.createElement("video");
    video.srcObject = stream;
    video.muted = true;
    await video.play();
    await new Promise((resolve) => setTimeout(resolve, 300));
    const canvas = document.createElement("canvas");
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    canvas.getContext("2d")?.drawImage(video, 0, 0);
    const link = document.createElement("a");
    link.download = `warzation-observador-${new Date().toISOString().replace(/[:.]/g, "-")}.png`;
    link.href = canvas.toDataURL("image/png");
    link.click();
    return null;
  } catch {
    return "Captura cancelada.";
  } finally {
    stream?.getTracks().forEach((track) => track.stop());
  }
}

export function ObserverScreen({
  api,
  adminToken,
  worldId,
  worldName,
  onBack,
}: {
  api: ApiClient;
  adminToken: string;
  worldId: string;
  worldName: string;
  onBack: () => void;
}) {
  const observer = useMemo(() => observerApi(api, adminToken), [api, adminToken]);
  const loadScenario = useCallback(() => loadScenarioFromApi(observer), [observer]);
  const [note, setNote] = useState<string | null>(null);

  return (
    <div className="observer">
      <div className="observer-bar" role="status">
        <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" focusable="false">
          <path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z" fill="none" stroke="currentColor" strokeWidth="1.8" />
          <circle cx="12" cy="12" r="3" fill="none" stroke="currentColor" strokeWidth="1.8" />
        </svg>
        <span>
          <b>Modo observador</b> · {worldName} · conta admin, sem perfil no mundo · você vê tudo o que um jogador vê;
          ações de jogo desativadas
        </span>
        {note && <span className="observer-note">{note}</span>}
        <button type="button" className="btn2" onClick={() => void captureTab().then(setNote)}>
          Capturar tela
        </button>
        <button type="button" className="btn" onClick={onBack}>
          Voltar ao painel
        </button>
      </div>
      <main className="app-shell world-open observer-world">
        <WorldScreen
          api={observer}
          worldId={worldId}
          loadScenario={loadScenario}
          onBack={onBack}
          onLeft={onBack}
          realtime={null}
        />
      </main>
    </div>
  );
}
