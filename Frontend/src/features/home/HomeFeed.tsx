import type { ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { CountryRank, WorldNews, WorldStats, useHome } from "./HomeSections";

/**
 * Parte de baixo do Início, na ordem do original (Docs/06, T1): posição no
 * país, situação mundial, chat do país (children) e notícias mundiais.
 */
export function HomeFeed({
  api,
  worldId,
  onCountry,
  children,
}: {
  api: ApiClient;
  worldId: string;
  onCountry: () => void;
  children: ReactNode;
}) {
  const home = useHome(api, worldId);
  return (
    <>
      {home && <CountryRank home={home} onCountry={onCountry} />}
      {home && <WorldStats home={home} />}
      {children}
      {home && <WorldNews api={api} worldId={worldId} home={home} />}
    </>
  );
}
