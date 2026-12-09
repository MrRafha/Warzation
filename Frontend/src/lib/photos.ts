import { useSyncExternalStore } from "react";
import { readConfig } from "./config";

/** Maior arquivo que o jogador escolhe (o navegador reduz antes de enviar). */
export const MAX_PHOTO_FILE = 5 * 1024 * 1024;
/** Maior arquivo de ícone de fábrica. */
export const MAX_ICON_FILE = 2 * 1024 * 1024;
/** Lado da foto guardada, em pixels. */
const PHOTO_SIDE = 256;

const config = readConfig();
const base = config.ok ? config.config.apiBaseUrl : "";

/** Versões trocadas nesta aba: a foto nova aparece sem esperar o cache. */
const versions = new Map<string, number>();
const listeners = new Set<() => void>();
let tick = 0;

/** Ícone da fábrica; a versão muda quando o dono troca a imagem. */
export function factoryIconUrl(factoryId: string, version: number): string {
  return `${base}/api/v1/factory-icons/${encodeURIComponent(factoryId)}?v=${version}`;
}

export function photoUrl(accountId: string, version?: number): string {
  const url = `${base}/api/v1/photos/${encodeURIComponent(accountId)}`;
  return version ? `${url}?v=${version}` : url;
}

/** Avisa os avatares que a foto desta conta mudou. */
export function bumpPhoto(accountId: string) {
  versions.set(accountId, Date.now());
  tick += 1;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function usePhotoVersion(accountId: string): number | undefined {
  useSyncExternalStore(subscribe, () => tick, () => tick);
  return versions.get(accountId);
}

/** Confere o arquivo escolhido; devolve o problema ou nulo. */
export function photoProblem(file: File, maxBytes = MAX_PHOTO_FILE): string | null {
  if (!/^image\/(jpeg|png|webp)$/.test(file.type)) {
    return "Use uma imagem JPG, PNG ou WEBP.";
  }
  if (file.size > maxBytes) {
    return `A imagem passa de ${Math.round(maxBytes / 1024 / 1024)} MB.`;
  }
  return null;
}

/**
 * Recorta no centro e reduz para 256×256 em JPEG: a foto guardada fica com
 * poucas dezenas de KB, seja qual for o arquivo original.
 */
export async function shrinkPhoto(file: File, sideOut = PHOTO_SIDE): Promise<string> {
  const source = await loadImage(file);
  const side = Math.min(source.width, source.height);
  const canvas = document.createElement("canvas");
  canvas.width = sideOut;
  canvas.height = sideOut;
  const context = canvas.getContext("2d");
  if (!context) {
    throw new Error("O navegador não conseguiu preparar a foto.");
  }
  context.drawImage(
    source,
    (source.width - side) / 2,
    (source.height - side) / 2,
    side,
    side,
    0,
    0,
    sideOut,
    sideOut,
  );
  return canvas.toDataURL("image/jpeg", 0.85);
}

function loadImage(file: File): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const image = new Image();
    image.onload = () => {
      URL.revokeObjectURL(url);
      resolve(image);
    };
    image.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error("Não deu para abrir essa imagem."));
    };
    image.src = url;
  });
}
