import { factoryIconUrl } from "../../lib/photos";

/** Ícone da fábrica pelo recurso que produz, na cor do recurso (design/design-system/assets/Recursos). */
const PATHS: Record<string, string[]> = {
  COURO: ["M6 3c3 2 9 2 12 0l2 5-2 4 2 4-2 5c-3-2-9-2-12 0l-2-5 2-4-2-4z"],
  OURO: ["M3 19l3-8h12l3 8z", "M8 11l2-5h4l2 5"],
  PETROLEO: ["M5 7h9l5 4v10H5z", "M8 7V4h4v3", "M9 13l6 5M15 13l-6 5"],
  TRM: ["M9 3h6M10 3v6l-5 10a2 2 0 0 0 2 3h10a2 2 0 0 0 2-3l-5-10V3", "M7 15h10"],
  DIAMANTE: ["M6 4h12l4 6-10 11L2 10z", "M2 10h20"],
};

const CLASS: Record<string, string> = {
  COURO: "res-couro",
  OURO: "res-ouro",
  PETROLEO: "res-petroleo",
  TRM: "res-trm",
  DIAMANTE: "res-diamante",
};

/**
 * Com {@code custom} (ícone enviado pelo dono), mostra a imagem; sem ele, ou
 * se ela não carregar, o desenho do recurso.
 */
export function FactoryIcon({
  type,
  custom,
}: {
  type: string;
  custom?: { id: string; iconVersion: number | null };
}) {
  const paths = PATHS[type] ?? ["M4 20V10l5 3V10l5 3V6h6v14z"];
  if (custom?.iconVersion) {
    return (
      <span className={`biz-icon biz-icon-img ${CLASS[type] ?? ""}`} aria-hidden="true">
        <img src={factoryIconUrl(custom.id, custom.iconVersion)} alt="" width={36} height={36} />
      </span>
    );
  }
  return (
    <span className={`biz-icon ${CLASS[type] ?? ""}`} aria-hidden="true">
      <svg viewBox="0 0 24 24" width="22" height="22" focusable="false">
        <g fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
          {paths.map((d) => (
            <path key={d} d={d} />
          ))}
        </g>
      </svg>
    </span>
  );
}
