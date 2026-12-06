/** Formato de Backend/data/scenarios/<id>/scenario.json (versão 2). */

export type Abundance = "BAIXA" | "MEDIA" | "ALTA";
export type Resource = "PEDRA" | "METAL" | "PETROLEO";

export type Deposit = {
  resource: Resource;
  abundance: Abundance;
};

export type Province = {
  id: string;
  name: string;
  state: string;
  mainCity: { name: string; lon: number; lat: number };
  terrain: string;
  coastal: boolean;
  deposits: Deposit[];
};

export type ScenarioData = {
  formatVersion: number;
  id: string;
  name: string;
  provisional: boolean;
  geometryFile: string;
  /** Cada estado vira um país no mundo; a capital é onde o jogador começa. */
  states: Array<{ id: string; name: string; capital: string }>;
  terrains: Array<{ id: string; name: string; description: string }>;
  provinces: Province[];
  connections: Array<[string, string]>;
};

export type Ring = Array<[number, number]>;
export type PolygonCoords = Ring[];

export type ProvinceGeometry =
  | { type: "Polygon"; coordinates: PolygonCoords }
  | { type: "MultiPolygon"; coordinates: PolygonCoords[] };

export type GeometryCollection = {
  type: "FeatureCollection";
  features: Array<{ type: "Feature"; properties: { id: string }; geometry: ProvinceGeometry }>;
};

/** Cenário pronto para a interface: dados, geometrias e consultas já indexadas. */
export type Scenario = {
  data: ScenarioData;
  geometries: Map<string, ProvinceGeometry>;
  provinces: Map<string, Province>;
  neighbours: Map<string, string[]>;
  stateNames: Map<string, string>;
  terrainNames: Map<string, string>;
  capitals: Set<string>;
};

/** Resposta de GET /api/v1/scenarios/{id}. */
export type ScenarioResponse = {
  scenario: ScenarioData;
  geometry: GeometryCollection;
};

/** Dados do mundo desenhados sobre o mapa. Sem overlay, o mapa mostra só o cenário. */
export type ProvinceDetails = {
  owner: { label: string; color: string } | null;
  /** Linhas extras do painel (ex.: "Você está aqui"). */
  facts: Array<{ label: string; value: string }>;
};

export type MapOverlay = {
  details: Map<string, ProvinceDetails>;
  legend: Array<{ label: string; color: string }>;
  /** Província destacada no mapa (onde o jogador está). */
  markedId?: string | null;
};
