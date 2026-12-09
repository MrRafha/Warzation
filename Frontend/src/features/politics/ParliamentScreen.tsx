import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { ErrorState } from "../states/States";
import { ApiError, type ApiClient } from "../../lib/apiClient";
import { useDeadline } from "../../lib/time";
import type { PlayerView } from "../world/types";
import { cabinetLabel, isParliamentary, partyColors, rulerOf } from "./labels";
import { BillItem } from "./parliament/BillItem";
import { Deputies } from "./parliament/Deputies";
import { Hemicycle } from "./parliament/Hemicycle";
import { ProposeForm } from "./parliament/ProposeForm";
import { RecentBills } from "./parliament/RecentBills";
import { getBills, getPolitics } from "./politicsApi";
import type {
  BillCommandResult,
  BillKind,
  BillsView,
  BillView,
  CabinetRole,
  ElectionView,
  PoliticsRules,
  PoliticsView,
} from "./types";
import { Deadline, shortTime, useIsDesktop } from "./ui";
import "../../styles/politics-parliament.css";

type Props = {
  api: ApiClient;
  worldId: string;
  me: PlayerView;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  onPolitics: (politics: PoliticsView) => void;
  /** Abre direto em "propor", com este tipo de lei escolhido (Docs/06, L5). */
  proposeKind?: BillKind;
};

/** Leis cujo efeito muda a política do país quando aprovadas. */
const EFFECT_KINDS: BillKind[] = ["IMPOSTO", "TAMANHO_PARLAMENTO", "NOME_DO_ESTADO"];

const TABS = [
  { id: "votacao", label: "Votação" },
  { id: "propor", label: "Propor" },
  { id: "historico", label: "Histórico" },
  { id: "deputados", label: "Deputados" },
] as const;
type Tab = (typeof TABS)[number]["id"];

/** Quando é a próxima eleição, em texto curto com o prazo. */
function ElectionWhen({ election }: { election: ElectionView | null }) {
  if (!election || election.phase === "ENCERRADA") {
    return <>Sem data marcada</>;
  }
  if (election.phase === "CANDIDATURA") {
    return (
      <>
        Candidaturas abertas; a votação abre em {shortTime(election.votingStartsAt)}{" "}
        <Deadline at={election.votingStartsAt} prefix="em" doneLabel="agora" />
      </>
    );
  }
  return (
    <>
      Votação aberta até {shortTime(election.votingEndsAt)} <Deadline at={election.votingEndsAt} prefix="fecha em" />
    </>
  );
}

/**
 * Parlamento do país (Docs/01, seção 8.5): composição em hemiciclo,
 * deputados, projetos em votação, propor lei e as leis recentes.
 */
export function ParliamentScreen({ api, worldId, me, rules, politics, onPolitics, proposeKind }: Props) {
  const wide = useIsDesktop();
  const [tab, setTab] = useState<Tab>(proposeKind ? "propor" : "votacao");
  const proposeRef = useRef<HTMLDivElement>(null);
  // No desktop a proposta fica na coluna da direita: rola até ela.
  useEffect(() => {
    if (proposeKind && typeof proposeRef.current?.scrollIntoView === "function") {
      proposeRef.current.scrollIntoView({ block: "start" });
    }
  }, [proposeKind]);
  const [bills, setBills] = useState<BillsView | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const billsRef = useRef<BillsView | null>(null);
  useEffect(() => {
    billsRef.current = bills;
  }, [bills]);
  const countryId = politics.countryId;

  const reloadPolitics = useCallback(async () => {
    try {
      onPolitics(await getPolitics(api, worldId, countryId));
    } catch {
      // A política segue a anterior; a próxima abertura da aba recarrega.
    }
  }, [api, worldId, countryId, onPolitics]);

  const loadBills = useCallback(async () => {
    try {
      const next = await getBills(api, worldId, countryId);
      setLoadError(null);
      // Lei de efeito que fechou aprovada desde a última leitura muda a política.
      const closedWithEffect = billsRef.current?.open.some((bill) =>
        next.recent.some(
          (done) => done.id === bill.id && done.status === "APROVADO" && EFFECT_KINDS.includes(done.kind),
        ),
      );
      setBills(next);
      if (closedWithEffect) {
        void reloadPolitics();
      }
    } catch (caught) {
      setLoadError(caught instanceof ApiError ? caught.message : "Erro ao carregar as leis");
    }
  }, [api, worldId, countryId, reloadPolitics]);

  useEffect(() => {
    void loadBills();
  }, [loadBills]);

  const firstEnd = bills?.open.reduce<string | null>(
    (soonest, bill) => (soonest == null || Date.parse(bill.endsAt) < Date.parse(soonest) ? bill.endsAt : soonest),
    null,
  );
  useDeadline(firstEnd, loadBills);

  const onBillResult = useCallback(
    (result: BillCommandResult, bill?: BillView) => {
      setBills(result.bills);
      // O voto do Ministro da Economia decide a lei de imposto na hora.
      if (
        bill?.kind === "IMPOSTO" &&
        result.bills.recent.some((done) => done.id === bill.id && done.status === "APROVADO")
      ) {
        void reloadPolitics();
      }
    },
    [reloadPolitics],
  );

  const parliament = politics.parliament && politics.parliament.seats > 0 ? politics.parliament : null;
  const benches = parliament?.parties ?? [];
  const colors = useMemo(
    () =>
      partyColors(
        benches.map((bench) => bench.partyId),
        me.party?.id,
      ),
    [benches, me.party?.id],
  );
  const myBench = benches.find((bench) => bench.deputies.some((person) => person.accountId === me.accountId)) ?? null;
  const partyOfAccount = useMemo(() => {
    const map = new Map<string, string>();
    benches.forEach((bench) => bench.deputies.forEach((person) => map.set(person.accountId, bench.partyName)));
    return map;
  }, [benches]);
  const partyOf = useCallback((accountId: string) => partyOfAccount.get(accountId) ?? null, [partyOfAccount]);

  // Quem vota leis: deputados e gabinete (quem governa e ministros), cada um uma vez. No
  // parlamentarismo, o presidente simbólico não vota; quem governa é o primeiro-ministro.
  const legislators = new Set<string>();
  benches.forEach((bench) => bench.deputies.forEach((person) => legislators.add(person.accountId)));
  const ruler = rulerOf(politics);
  if (ruler) {
    legislators.add(ruler.accountId);
  }
  Object.values(politics.cabinet).forEach((person) => person && legislators.add(person.accountId));
  const deputyCount = benches.reduce((sum, bench) => sum + bench.deputies.length, 0);

  const isHead = politics.head?.accountId === me.accountId;
  const myMinistry = (Object.entries(politics.cabinet) as Array<[CabinetRole, { accountId: string } | undefined]>).find(
    ([, person]) => person?.accountId === me.accountId,
  )?.[0];
  const roles: string[] = [];
  if (myBench) {
    roles.push(`deputado pelo ${myBench.partyName}`);
  }
  const parliamentary = isParliamentary(politics.governmentForm);
  if (isHead) {
    roles.push(parliamentary ? "presidente" : "chefe de Estado");
  }
  if (politics.primeMinister?.accountId === me.accountId) {
    roles.push("primeiro-ministro");
  }
  if (myMinistry) {
    roles.push(`ministro de ${cabinetLabel[myMinistry]}`);
  }
  const economyMinister = politics.cabinet.ECONOMIA ?? null;
  // Nomes conhecidos na tela, para dizer quem a moção de censura põe no governo.
  const knownNames = new Map<string, string>();
  [politics.head, politics.primeMinister, ...Object.values(politics.cabinet)].forEach(
    (person) => person && knownNames.set(person.accountId, person.name),
  );
  benches.forEach((bench) => bench.deputies.forEach((person) => knownNames.set(person.accountId, person.name)));
  [...(bills?.open ?? []), ...(bills?.recent ?? [])].forEach((bill) =>
    [bill.proposer, ...bill.yesVoters, ...bill.noVoters].forEach(
      (person) => person && knownNames.set(person.accountId, person.name),
    ),
  );
  const nameOf = (accountId: string) => knownNames.get(accountId) ?? null;
  const vacantTotal = benches.reduce((sum, bench) => sum + bench.vacant, 0);
  const previousVotes =
    politics.previous?.parliamentary.filter((c) => c.valid).reduce((sum, c) => sum + c.votes, 0) ?? 0;

  const header = (
    <div className="pol-parl-header">
      <div>
        <h2>Parlamento</h2>
        {roles.length > 0 ? (
          <p className="pol-parl-role">
            Você é {roles.length > 1 ? `${roles.slice(0, -1).join(", ")} e ${roles[roles.length - 1]}` : roles[0]}
          </p>
        ) : null}
      </div>
      <dl className="pol-parl-facts">
        {parliament && politics.previous ? (
          <>
            <dt>Eleito</dt>
            <dd>
              Em {shortTime(politics.previous.votingEndsAt)}, com {previousVotes} votos em partidos
            </dd>
          </>
        ) : null}
        <dt>Próxima eleição</dt>
        <dd>
          <ElectionWhen election={politics.election} />
        </dd>
        {parliament && politics.parliamentSize !== parliament.seats ? (
          <>
            <dt>Novo tamanho</dt>
            <dd>{politics.parliamentSize} cadeiras a partir da próxima eleição</dd>
          </>
        ) : null}
        <dt>Votam as leis</dt>
        <dd>{parliament ? `Os ${deputyCount} deputados e o gabinete` : "O gabinete, até haver deputados"}</dd>
      </dl>
    </div>
  );

  const composition = parliament ? (
    <>
      <Hemicycle
        benches={benches.map((bench) => ({
          partyId: bench.partyId,
          label: bench.partyName,
          seats: bench.seats,
          filled: bench.deputies.length,
        }))}
        colors={colors}
        mySeatPartyId={myBench?.partyId ?? null}
      />
      <section className="pol-section" aria-labelledby="parl-composicao">
        <h3 id="parl-composicao">{parliament.seats} cadeiras por partido</h3>
        <div className="pol-table-wrap">
          <table className="pol-table" aria-labelledby="parl-composicao">
            <thead>
              <tr>
                <th scope="col">Partido</th>
                <th scope="col" className="num">
                  Cadeiras
                </th>
                <th scope="col" className="num">
                  Ocupadas
                </th>
                <th scope="col" className="num">
                  Vagas
                </th>
              </tr>
            </thead>
            <tbody>
              {benches.map((bench) => (
                <tr key={bench.partyId}>
                  <th scope="row" className="pol-parl-party-cell">
                    <span className="pol-swatch" style={{ background: colors.get(bench.partyId) }} aria-hidden="true" />
                    {bench.partyName}
                  </th>
                  <td className="num pol-parl-seats">{bench.seats}</td>
                  <td className="num pol-ink-2">{bench.deputies.length}</td>
                  <td className="num pol-ink-2">{bench.vacant}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {vacantTotal > 0 ? (
          <p className="pol-help">
            Cadeira vaga é do partido que a ganhou, mas ele não tem membro apto para ocupá-la
            {rules ? ` (cidadão do país, ativo, de nível ${rules.seatLevel} ou mais)` : ""}. Ela fica com o próximo
            membro do partido que se qualificar.
          </p>
        ) : null}
      </section>
    </>
  ) : politics.governmentForm === "DITADURA" ? (
    <div className="pol-well">
      <p>O parlamento está dissolvido: na ditadura não há deputados nem eleições.</p>
      <p className="pol-ink-2">
        As leis do ditador passam na hora; o Ministro da Economia propõe imposto. A declaração de república reabre a
        eleição.
      </p>
    </div>
  ) : (
    <div className="pol-well">
      <p>O parlamento ainda não foi eleito: as cadeiras são distribuídas na primeira eleição parlamentar.</p>
      <p className="pol-ink-2">
        Próxima eleição: <ElectionWhen election={politics.election} />. Ela elege {politics.parliamentSize} cadeiras.
      </p>
    </div>
  );

  const deputies = parliament ? (
    <Deputies
      benches={benches}
      colors={colors}
      myAccountId={me.accountId}
      myPartyId={me.party?.id ?? null}
      politics={politics}
    />
  ) : null;

  const voting = (
    <section className="pol-section pol-parl-voting" aria-labelledby="parl-votacao">
      <div className="pol-section-head pol-parl-voting-head">
        <h3 id="parl-votacao">Em votação</h3>
        <span className="pol-help">
          {rules ? `Cada projeto fica ${rules.billVotingHours} h aberto. ` : ""}
          Aprova com mais sim que não.
        </span>
      </div>
      {bills && !bills.legislator ? (
        <p className="pol-ink-2 pol-small">
          Você acompanha as votações, mas só deputados e o gabinete (chefe de Estado e ministros) votam.
        </p>
      ) : null}
      {loadError ? (
        <ErrorState message={loadError} onRetry={() => void loadBills()} />
      ) : !bills ? (
        <p className="pol-muted">Carregando as leis...</p>
      ) : bills.open.length === 0 ? (
        <p className="pol-muted">Nenhum projeto em votação agora.</p>
      ) : (
        <div className="pol-parl-bills">
          {bills.open.map((bill) => (
            <BillItem
              key={bill.id}
              bill={bill}
              eligible={bill.eligible ?? (legislators.size > 0 ? legislators.size : null)}
              partyOf={partyOf}
              myAccountId={me.accountId}
              legislator={bills.legislator}
              canVeto={bills.canVeto}
              canReturn={bills.canReturn}
              nameOf={nameOf}
              economyMinister={economyMinister}
              api={api}
              worldId={worldId}
              countryId={countryId}
              onResult={onBillResult}
            />
          ))}
        </div>
      )}
    </section>
  );

  const propose = (
    <div ref={proposeRef}>
      <ProposeForm
        api={api}
        worldId={worldId}
        myAccountId={me.accountId}
        rules={rules}
        politics={politics}
        bills={bills}
        onResult={(result) => onBillResult(result)}
        initialKind={proposeKind}
      />
    </div>
  );

  const recent = bills ? <RecentBills bills={bills.recent} partyOf={partyOf} nameOf={nameOf} /> : null;

  if (wide) {
    return (
      <div className="pol-layout pol-wide-left pol-parl">
        <div className="pol-column pol-parl-left">
          {header}
          {composition}
          {deputies}
        </div>
        <div className="pol-column pol-parl-right">
          {voting}
          {propose}
          {recent}
        </div>
      </div>
    );
  }

  const visibleTabs = TABS.filter((item) => item.id !== "deputados" || parliament);
  const current = visibleTabs.some((item) => item.id === tab) ? tab : "votacao";
  return (
    <div className="pol-column pol-parl">
      {header}
      {composition}
      <div className="pol-tabs-row">
        <div role="tablist" aria-label="Seções do parlamento" className="pol-tabs pol-parl-tabs">
          {visibleTabs.map((item) => (
            <button
              key={item.id}
              type="button"
              role="tab"
              id={`parl-aba-${item.id}`}
              aria-selected={current === item.id}
              aria-controls="parl-painel"
              onClick={() => setTab(item.id)}
            >
              {item.label}
              {item.id === "votacao" && bills && bills.open.length > 0 ? (
                <span className="pol-chip">{bills.open.length}</span>
              ) : null}
            </button>
          ))}
        </div>
      </div>
      <div id="parl-painel" role="tabpanel" aria-labelledby={`parl-aba-${current}`} className="pol-column">
        {current === "votacao" ? voting : null}
        {current === "propor" ? propose : null}
        {current === "historico" ? recent : null}
        {current === "deputados" ? deputies : null}
      </div>
    </div>
  );
}
