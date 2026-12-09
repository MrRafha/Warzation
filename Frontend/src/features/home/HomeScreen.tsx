import { useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { getFactory } from "../economy/economyApi";
import { money, number } from "../economy/format";
import type { FactoryView } from "../economy/types";
import type { PlayerView } from "../world/types";
import { ago, useHome } from "./HomeSections";
import { ErrorState } from "../states/States";
import { getNews, type HomeView, type NewsItem, type NewsKind } from "./homeApi";
import "../../styles/home.css";

/**
 * Início (design/telas/escuro/Main.html e InicioPC.html): cartão do jogador,
 * emprego, posição no país, situação mundial em blocos coloridos e notícias.
 * No celular é uma coluna; no PC, duas.
 */

const NEWS_LABEL: Record<NewsKind, string> = {
  GUERRA: "Guerra declarada",
  FIM_DE_GUERRA: "Guerra encerrada",
  INDEPENDENCIA: "Independência",
  TERRITORIO: "Província entregue",
  ELEICAO: "Eleição",
  GOVERNO: "Forma de governo",
  PARTIDO: "Partido fundado",
};

const NEWS_TONE: Record<NewsKind, string> = {
  GUERRA: "atk",
  FIM_DE_GUERRA: "def",
  INDEPENDENCIA: "notice",
  TERRITORIO: "notice",
  ELEICAO: "",
  GOVERNO: "",
  PARTIDO: "brand",
};

export const FACTORY_LABEL: Record<string, string> = {
  COURO: "couro",
  OURO: "ouro",
  PETROLEO: "petróleo",
  TRM: "TRM",
  DIAMANTE: "diamante",
};

function factoryName(type: string): string {
  return `Fábrica de ${FACTORY_LABEL[type] ?? type.toLowerCase()}`;
}

function Bar({ value, max, label }: { value: number; max: number; label: string }) {
  const percent = max > 0 ? Math.min(100, Math.max(0, (value / max) * 100)) : 0;
  return (
    <div
      className="home-bar"
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={max}
      aria-valuenow={value}
    >
      <div style={{ width: `${percent}%` }} />
    </div>
  );
}

/** Celular (Main.html): nome, nível e XP numa linha; saldo e diamantes em chips; posição no país à direita. */
function PlayerCardCompact({
  me,
  home,
  onCountry,
  onMoney,
}: {
  me: PlayerView;
  home: HomeView | null;
  onCountry: () => void;
  onMoney: () => void;
}) {
  return (
    <section className="card home-player compact" aria-label="Seu jogador">
      <div className="home-player-head">
        <h2>{me.name}</h2>
        <span className="lbl brand">Nv {me.level}</span>
        <span className="fig sm mut">
          {number.format(me.xp)}/{number.format(me.xpToNextLevel)}
        </span>
      </div>
      <Bar value={me.xp} max={me.xpToNextLevel} label="XP" />
      <div className="home-player-row">
        <button type="button" className="home-chips" onClick={onMoney} aria-label={`Saldo ${money.format(me.money)} e ${number.format(me.diamonds)} diamantes: abrir o histórico`}>
          <span className="home-chip">
            <span className="dot money" />
            <span className="fig">{money.format(me.money)}</span>
          </span>
          <span className="home-chip">
            <span className="dot diamond" />
            <span className="fig">{number.format(me.diamonds)}</span>
          </span>
        </button>
        <button type="button" className="home-rank-mini sm mut" onClick={onCountry} aria-label={`Cidadania ${me.citizenship.name}`}>
          {home && (
            <>
              Nº <span className="fig ink">{number.format(home.rank.position)}</span>/{number.format(home.rank.of)} ·{" "}
            </>
          )}
          <strong className="ink">{me.citizenship.name} ›</strong>
        </button>
      </div>
    </section>
  );
}

/** Nome, nível, XP, saldo, diamantes e cidadania. */
function PlayerCard({ me, onCountry, onMoney }: { me: PlayerView; onCountry: () => void; onMoney: () => void }) {
  return (
    <section className="card home-player" aria-label="Seu jogador">
      <div className="home-player-head">
        <h2>{me.name}</h2>
        <span className="lbl brand">Nível {me.level}</span>
      </div>
      <div className="home-xp">
        <Bar value={me.xp} max={me.xpToNextLevel} label="XP" />
        <p className="sm mut">
          <span>XP</span>
          <span className="fig">
            {number.format(me.xp)} / {number.format(me.xpToNextLevel)}
          </span>
        </p>
      </div>
      <div className="home-player-figs">
        <button type="button" onClick={onMoney} aria-label={`Saldo ${money.format(me.money)}: abrir o histórico`}>
          <span className="mut">Saldo</span>
          <span className="fig big">{money.format(me.money)}</span>
        </button>
        <button type="button" onClick={onMoney} aria-label={`${number.format(me.diamonds)} diamantes: abrir o histórico`}>
          <span className="mut">Diamantes</span>
          <span className="fig big">{number.format(me.diamonds)}</span>
        </button>
        <button type="button" onClick={onCountry} aria-label={`Cidadania ${me.citizenship.name}`}>
          <span className="mut">Cidadania</span>
          <span className="home-country">{me.citizenship.name} ›</span>
        </button>
      </div>
    </section>
  );
}

/** Emprego atual: fábrica, província, dona e salário; ou o convite para procurar. */
function JobCard({
  api,
  worldId,
  me,
  onWork,
  compact,
}: {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  onWork: () => void;
  compact: boolean;
}) {
  const [factory, setFactory] = useState<FactoryView | null>(null);
  const factoryId = me.job?.factoryId ?? null;
  useEffect(() => {
    setFactory(null);
    if (!factoryId) {
      return;
    }
    getFactory(api, worldId, factoryId).then(
      (view) => setFactory(view && typeof view === "object" && "level" in view ? view : null),
      () => setFactory(null),
    );
  }, [api, worldId, factoryId]);

  if (!me.job) {
    return (
      <section className="card home-job" aria-label="Emprego">
        <p className="lbl">Emprego</p>
        <p className="home-job-name">Sem emprego</p>
        <p className="sm mut">Procure uma fábrica em {me.location.name} para ganhar dinheiro e XP.</p>
        <button type="button" className="btn" onClick={onWork}>
          Procurar trabalho
        </button>
      </section>
    );
  }
  const wage = factory?.wage;
  const wageText = wage ? (wage.mode === "PERCENT" ? `${number.format(wage.value)}%` : money.format(wage.value)) : null;
  if (compact) {
    return (
      <section className="card home-job compact" aria-label="Emprego">
        <div>
          <p className="lbl">Emprego</p>
          <p className="home-job-name">
            {FACTORY_LABEL[me.job.type] ?? me.job.type}
            {factory && ` Nv ${factory.level}`} · {me.job.province.name}
          </p>
          {wageText && (
            <p className="sm mut">
              <span className="fig ink">{wageText}</span> por turno
            </p>
          )}
        </div>
        <button type="button" className="btn" onClick={onWork}>
          Ir trabalhar
        </button>
      </section>
    );
  }
  return (
    <section className="card home-job" aria-label="Emprego">
      <p className="lbl">Emprego</p>
      <div className="home-job-row">
        <div>
          <p className="home-job-name">
            {factoryName(me.job.type)}
            {factory && ` · Nv ${factory.level}`}
          </p>
          <p className="sm mut">
            {me.job.province.name}
            {factory && (factory.state ? " · do Estado" : ` · dona: ${factory.owner?.name ?? ""}`)}
          </p>
        </div>
        {wage && (
          <div className="home-job-wage">
            <p className="fig">{wageText}</p>
            <p className="sm mut">por turno</p>
          </div>
        )}
      </div>
      <button type="button" className="btn" onClick={onWork}>
        Ir trabalhar
      </button>
    </section>
  );
}

function RankCard({ home, onCountry }: { home: HomeView; onCountry: () => void }) {
  const { rank } = home;
  return (
    <button type="button" className="card home-rank" aria-label={`Nº ${rank.position} entre ${rank.of} jogadores de ${rank.countryName}`} onClick={onCountry}>
      <span className="home-rank-n">Nº {number.format(rank.position)}</span>
      <span className="sm mut">
        entre <span className="fig ink">{number.format(rank.of)}</span> {rank.of === 1 ? "jogador" : "jogadores"} de{" "}
        <strong className="ink">{rank.countryName} ›</strong>
      </span>
    </button>
  );
}

/** Desenhos de fundo dos blocos (design/telas: espadas, província, bandeira…). */
const TILE_ART: Record<string, ReactNode> = {
  war: <path d="M8 8l28 28M40 8L12 36M30 38l8-8M10 30l8 8M36 34l5 5M12 34l-5 5" />,
  province: (
    <>
      <path d="M6 30l10-14 12 4 12-8 4 20-14 10-18-4z" />
      <path d="M24 10c-4 0-7 3-7 7 0 5 7 12 7 12s7-7 7-12c0-4-3-7-7-7z" className="fill" />
    </>
  ),
  country: (
    <>
      <path d="M10 44V6" />
      <path d="M10 8c8-4 14 4 22 0s8 0 8 0v18s-2-4-8 0-14-4-22 0z" className="fill" />
    </>
  ),
  party: (
    <>
      <circle cx="24" cy="20" r="10" />
      <path d="M18 28l-4 14 10-5 10 5-4-14" />
    </>
  ),
  players: (
    <>
      <circle cx="17" cy="16" r="6" />
      <circle cx="33" cy="18" r="5" />
      <path d="M5 40c2-9 7-13 12-13s10 4 12 13M28 30c4 0 9 3 11 10" />
    </>
  ),
  factory: <path d="M4 42V22l10 6v-6l10 6v-6l10 6V8h8v34z" />,
  active: <path d="M2 26h10l5-12 8 24 6-16 4 4h11" />,
};

function Tile({ kind, value, label, big }: { kind: string; value: number; label: string; big?: boolean }) {
  return (
    <li className={`home-tile tile-${kind}${big ? " big" : ""}`}>
      <svg viewBox="0 0 48 48" aria-hidden="true" focusable="false">
        {TILE_ART[kind]}
      </svg>
      <span className="fig">{number.format(value)}</span>
      <span className="home-tile-label">{label}</span>
    </li>
  );
}

function WorldTiles({ home }: { home: HomeView }) {
  const { stats } = home;
  return (
    <section className="home-world" aria-labelledby="home-world-title">
      <h3 id="home-world-title" className="lbl">
        Situação mundial
      </h3>
      <ul className="home-tiles three" aria-label="Números do mundo">
        <Tile kind="war" value={stats.wars} label={stats.wars === 1 ? "guerra aberta" : "guerras abertas"} big />
        <Tile kind="province" value={stats.provinces} label="províncias" big />
        <Tile kind="country" value={stats.countries} label="países" big />
      </ul>
      <ul className="home-tiles four" aria-label="Mais números do mundo">
        <Tile kind="party" value={stats.parties} label="partidos" />
        <Tile kind="players" value={stats.players} label="jogadores" />
        <Tile kind="factory" value={stats.factories} label="fábricas" />
        <Tile kind="active" value={stats.activeToday} label="ativos hoje" />
      </ul>
    </section>
  );
}

function WorldNews({ api, worldId, home, compact }: { api: ApiClient; worldId: string; home: HomeView; compact: boolean }) {
  const [news, setNews] = useState<NewsItem[]>(home.news);
  const [more, setMore] = useState(home.news.length >= 10);
  const [busy, setBusy] = useState(false);

  async function loadMore() {
    setBusy(true);
    try {
      const found = await getNews(api, worldId, 50);
      if (Array.isArray(found)) {
        setNews(found);
      }
      setMore(false);
    } catch {
      // Fica o botão para tentar de novo.
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className={compact ? "home-news compact" : "home-news"} aria-labelledby="home-news-title">
      {!compact && (
        <h3 id="home-news-title" className="lbl">
          Últimas notícias mundiais
        </h3>
      )}
      <div className="card">
        {compact && (
          <div className="home-news-head">
            <h3 id="home-news-title" className="lbl">
              Notícias
            </h3>
            {more && (
              <button type="button" className="home-more" disabled={busy} onClick={() => void loadMore()}>
                Mais notícias
              </button>
            )}
          </div>
        )}
        {news.length === 0 ? (
          <p className="home-news-empty mut">Nada aconteceu no mundo ainda.</p>
        ) : (
          <ul aria-label="Notícias mundiais">
            {news.map((item) => (
              <li key={item.seq}>
                <span className={`lbl ${NEWS_TONE[item.kind]}`}>{NEWS_LABEL[item.kind]}</span>
                <span className="home-news-text">{item.text}</span>
                <span className="sm mut home-news-when">{ago(item.at)}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
      {more && !compact && (
        <button type="button" className="home-more" disabled={busy} onClick={() => void loadMore()}>
          Mais notícias
        </button>
      )}
    </section>
  );
}

export function HomeScreen({
  api,
  worldId,
  me,
  onCountry,
  onMoney,
  onWork,
  extra,
  chatPreview,
  wide = false,
}: {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  onCountry: () => void;
  onMoney: () => void;
  onWork: () => void;
  /** Cartões de fluxo que aparecem só às vezes (fundação de país). */
  extra?: ReactNode;
  /** Prévia do chat do país, só no celular (no PC o chat fica na lateral). */
  chatPreview?: ReactNode;
  /** PC: duas colunas como InicioPC.html; celular: coluna compacta como Main.html. */
  wide?: boolean;
}) {
  const { home, failed, retry } = useHome(api, worldId);
  const homeError = failed && !home ? <ErrorState message="Não deu para carregar as notícias." onRetry={retry} /> : null;
  if (!wide) {
    return (
      <section className="home" aria-label="Início">
        <PlayerCardCompact me={me} home={home} onCountry={onCountry} onMoney={onMoney} />
        <JobCard api={api} worldId={worldId} me={me} onWork={onWork} compact />
        {extra}
        {home && <WorldTiles home={home} />}
        {chatPreview}
        {homeError}
        {home && <WorldNews api={api} worldId={worldId} home={home} compact />}
      </section>
    );
  }
  return (
    <section className="home" aria-label="Início">
      <div className="home-col">
        <PlayerCard me={me} onCountry={onCountry} onMoney={onMoney} />
        <JobCard api={api} worldId={worldId} me={me} onWork={onWork} compact={false} />
        {extra}
        {home && <RankCard home={home} onCountry={onCountry} />}
      </div>
      <div className="home-col">
        {home && <WorldTiles home={home} />}
        {chatPreview}
        {homeError}
        {home && <WorldNews api={api} worldId={worldId} home={home} compact={false} />}
      </div>
    </section>
  );
}
