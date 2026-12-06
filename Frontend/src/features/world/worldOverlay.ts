import { COUNTRY_COLORS, NEUTRAL_COLOR } from "../map/labels";
import type { MapOverlay, ProvinceDetails } from "../map/types";
import type { PlayerView, WorldMapView } from "./types";

/** Cor fixa de cada país, pela ordem em que o servidor os lista. */
export function countryColors(map: WorldMapView): Map<string, string> {
  return new Map(map.countries.map((country, index) => [country.id, COUNTRY_COLORS[index % COUNTRY_COLORS.length]]));
}

/** Converte o mapa oficial do mundo no que o mapa desenha. */
export function buildWorldOverlay(map: WorldMapView, me: PlayerView | null): MapOverlay {
  const colors = countryColors(map);
  const names = new Map(map.countries.map((country) => [country.id, country.name]));
  const details = new Map<string, ProvinceDetails>();
  for (const province of map.provinces) {
    details.set(province.id, {
      owner: {
        label: names.get(province.countryId) ?? province.countryId,
        color: colors.get(province.countryId) ?? NEUTRAL_COLOR,
      },
      facts: me?.location.id === province.id ? [{ label: "Você", value: "está aqui" }] : [],
    });
  }
  return {
    details,
    legend: map.countries.map((country) => ({ label: country.name, color: colors.get(country.id) ?? NEUTRAL_COLOR })),
    markedId: me?.location.id ?? null,
  };
}
