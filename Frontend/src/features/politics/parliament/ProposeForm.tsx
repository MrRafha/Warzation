import { useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { factoryLabel } from "../../economy/format";
import { billKindLabel, governmentLabel, isParliamentary, rulerOf, TAX_RESOURCES } from "../labels";
import { getCitizens, proposeBill } from "../politicsApi";
import type {
  BillCommandResult,
  BillKind,
  BillsView,
  Citizen,
  GovernmentForm,
  PoliticsRules,
  PoliticsView,
  Proposal,
} from "../types";
import { Deadline } from "../ui";
import { resourceText } from "./BillItem";

const BASE_KINDS: BillKind[] = [
  "LEI_GENERICA",
  "IMPOSTO",
  "ORCAMENTO",
  "TAMANHO_PARLAMENTO",
  "NOME_DO_ESTADO",
  "FORMA_DE_GOVERNO",
  "TRANSFERENCIA_DE_PROVINCIA",
  "INDEPENDENCIA_DE_PROVINCIA",
  "POLITICA_DE_FRONTEIRAS",
  "CENSURA_DE_IMPRENSA",
  "AUTORIZACAO_DE_GUERRA",
];

/** Tipos com um projeto por vez em votação (LawService.singleTopic). */
const SINGLE_TOPIC: BillKind[] = [
  "IMPOSTO",
  "TAMANHO_PARLAMENTO",
  "NOME_DO_ESTADO",
  "FORMA_DE_GOVERNO",
  "APROVACAO_DE_HERDEIRO",
  "DECLARACAO_DE_DITADURA",
];

/**
 * Formas para onde a lei pode levar a partir da atual (BillResolver.formChangeAllowed).
 * Da ditadura só se sai pela declaração de república, que vem depois.
 */
function formTargets(current: GovernmentForm): GovernmentForm[] {
  if (current === "REPUBLICA") {
    return ["REPUBLICA_PARLAMENTARISTA", "MONARQUIA_CONSTITUCIONAL"];
  }
  if (current === "REPUBLICA_PARLAMENTARISTA") {
    return ["REPUBLICA", "MONARQUIA_CONSTITUCIONAL"];
  }
  if (current === "MONARQUIA_CONSTITUCIONAL") {
    return ["REPUBLICA"];
  }
  return [];
}

const formHelp: Partial<Record<GovernmentForm, string>> = {
  REPUBLICA_PARLAMENTARISTA:
    "No parlamentarismo, governa o primeiro-ministro, líder do partido com mais cadeiras; o presidente eleito fica simbólico e devolve leis em vez de vetar.",
  MONARQUIA_CONSTITUCIONAL:
    "Na monarquia, o monarca da proposta reina por toda a vida e o primeiro-ministro governa; só há eleição parlamentar. Precisa de maioria absoluta e de 70% de sim entre os votos dados.",
  REPUBLICA: "Na república, o presidente eleito governa e veta; não há primeiro-ministro.",
};

/** Intervalo do deputado entre projetos (LawService: 24 horas). */
const DEPUTY_INTERVAL_MS = 24 * 3_600_000;

const kindHelp: Record<BillKind, string> = {
  LEI_GENERICA: "Texto livre, sem efeito automático no jogo.",
  IMPOSTO: "Taxa de 0 a 100% sobre um recurso ou sobre todos; aprovada, vale na hora.",
  ORCAMENTO: "Gasto simbólico: não tira dinheiro do tesouro.",
  TAMANHO_PARLAMENTO: "Muda o número de cadeiras a partir da próxima eleição.",
  NOME_DO_ESTADO: "Troca o nome oficial do Estado; não pode repetir o de outro país. Não pode ser vetada.",
  FORMA_DE_GOVERNO:
    "Troca a forma de governo. Maioria absoluta, sem veto nem devolução. Depois da troca, a forma fica 7 dias sem mudar de novo.",
  MOCAO_DE_CENSURA:
    "Troca o primeiro-ministro pelo cidadão escolhido; o resto do gabinete fica. Maioria absoluta, sem veto nem devolução.",
  TRANSFERENCIA_DE_PROVINCIA:
    "Entrega uma província (não a capital) a outro país, com prédios, tesouro e fábricas; o governador sai. Maioria absoluta aqui e, depois, aprovação de 1 hora no outro país, com o voto do chefe do governo de lá.",
  AUTORIZACAO_DE_GUERRA:
    "Declara guerra de conquista de uma província do país contra uma vizinha de outro. O sim ou não do chefe do governo ou do Ministro das Relações Exteriores decide na hora; sem eles, maioria simples em 24 h. Depois, 30 minutos de preparação e 24 horas de luta.",
  CENSURA_DE_IMPRENSA:
    "Liga ou desliga a censura. Com ela, os jornais com sede no país, menos o oficial, não publicam; ler, assinar e anunciar continuam. Maioria simples.",
  POLITICA_DE_FRONTEIRAS:
    "Abre as fronteiras fechadas ou fecha as abertas. Fechadas, estrangeiros só entram com visto, e cada província paga toda noite uma taxa do próprio tesouro; sem saldo, as fronteiras abrem sozinhas. Maioria simples.",
  INDEPENDENCIA_DE_PROVINCIA:
    "A província (não a capital) vira um país sem governo. Maioria de 70%, sem veto nem devolução. 72 h depois, quem estiver lá elege, entre os líderes dos partidos com sede na província, quem funda o país.",
  APROVACAO_DE_TRANSFERENCIA:
    "Abre sozinha quando outro país aprova entregar uma província a este. Maioria simples em 1 hora, e o chefe do governo precisa votar.",
  DECLARACAO_DE_DITADURA:
    "O chefe de Estado vira ditador: o parlamento é dissolvido, as outras leis em votação caem e as eleições param. Precisa de maioria absoluta e de 80% de sim, e o Estado precisa ter 14 dias.",
  DECLARACAO_DE_REPUBLICA:
    "Passa na hora: o país volta a ser república, com você na chefia até a eleição, que abre já. Os salários do Estado seguem pela metade por 7 dias.",
  APROVACAO_DE_HERDEIRO:
    "O monarca indica um herdeiro do trono; aprovado, ocupa o primeiro posto vago e deixa ministério e cadeira. Maioria absoluta; o indicado não vota.",
};

type Props = {
  api: ApiClient;
  worldId: string;
  myAccountId: string;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  bills: BillsView | null;
  onResult: (result: BillCommandResult) => void;
  /** Tipo já escolhido ao abrir (Declarar guerra abre na autorização de guerra, Docs/06, L5). */
  initialKind?: BillKind;
};

/** Formulário de projeto de lei; campos trocam conforme o tipo. */
export function ProposeForm({ api, worldId, myAccountId, rules, politics, bills, onResult, initialKind }: Props) {
  const { busy, error, run } = useCommand();
  const [chosenKind, setKind] = useState<BillKind>(initialKind ?? "LEI_GENERICA");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [resource, setResource] = useState<string>("TODOS");
  const [percent, setPercent] = useState("");
  const [size, setSize] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [target, setTarget] = useState<GovernmentForm | null>(null);
  const [nominee, setNominee] = useState("");
  const [province, setProvince] = useState("");
  const [receiver, setReceiver] = useState("");
  const [front, setFront] = useState("");
  const [warTarget, setWarTarget] = useState("");
  const fronts = bills?.war ?? [];
  const warTargets = fronts.find((item) => item.province.id === front)?.targets ?? [];
  const [citizens, setCitizens] = useState<Citizen[]>([]);

  const parliamentary = isParliamentary(politics.governmentForm);
  const kingdom = politics.governmentForm === "MONARQUIA_CONSTITUCIONAL";
  const isMonarch = kingdom && politics.head?.accountId === myAccountId;
  const isHead = politics.head?.accountId === myAccountId;
  const dictatorship = politics.governmentForm === "DITADURA";
  // Na ditadura, o ditador decide tudo e o Ministro da Economia só propõe imposto.
  const kinds: BillKind[] = dictatorship
    ? isHead
      ? [...BASE_KINDS.filter((item) => item !== "FORMA_DE_GOVERNO"), "DECLARACAO_DE_REPUBLICA"]
      : ["IMPOSTO"]
    : [
        ...BASE_KINDS,
        ...(parliamentary ? (["MOCAO_DE_CENSURA"] as BillKind[]) : []),
        ...(isMonarch ? (["APROVACAO_DE_HERDEIRO"] as BillKind[]) : []),
        ...(politics.governmentForm === "REPUBLICA" && isHead ? (["DECLARACAO_DE_DITADURA"] as BillKind[]) : []),
      ];
  const kind = kinds.includes(chosenKind) ? chosenKind : kinds[0];
  const legislator = bills?.legislator ?? false;
  const inCabinet =
    rulerOf(politics)?.accountId === myAccountId ||
    Object.values(politics.cabinet).some((minister) => minister?.accountId === myAccountId);
  const wantsCitizens =
    legislator &&
    (kind === "MOCAO_DE_CENSURA" ||
      kind === "APROVACAO_DE_HERDEIRO" ||
      (kind === "FORMA_DE_GOVERNO" && target === "MONARQUIA_CONSTITUCIONAL"));

  useEffect(() => {
    if (!wantsCitizens) {
      return;
    }
    let active = true;
    getCitizens(api, worldId, politics.countryId).then(
      (list) => active && setCitizens(list),
      () => active && setCitizens([]),
    );
    return () => {
      active = false;
    };
  }, [api, worldId, politics.countryId, wantsCitizens]);
  const limitText =
    "Deputado propõe 1 projeto a cada 24 h; chefe de Estado e ministros não têm esse limite. Cada um tem um projeto em votação por vez, e imposto, tamanho do parlamento e nome do Estado aceitam um projeto de cada tipo em votação.";

  if (!bills) {
    return null;
  }
  if (!legislator) {
    if (parliamentary && politics.head?.accountId === myAccountId) {
      return (
        <section className="pol-well pol-parl-propose" aria-labelledby="parl-propor">
          <h3 id="parl-propor">Propor lei</h3>
          <p className="pol-ink-2">
            Como presidente, você não é deputado e não propõe nem vota leis; quem governa é o primeiro-ministro. Você
            pode devolver ao parlamento, uma vez, um projeto em votação.
          </p>
        </section>
      );
    }
    if (dictatorship) {
      return (
        <section className="pol-well pol-parl-propose" aria-labelledby="parl-propor">
          <h3 id="parl-propor">Propor lei</h3>
          <p className="pol-ink-2">
            Na ditadura, o parlamento está dissolvido: só o ditador propõe e vota leis, e o Ministro da Economia, só as
            de imposto.
          </p>
        </section>
      );
    }
    return (
      <section className="pol-well pol-parl-propose" aria-labelledby="parl-propor">
        <h3 id="parl-propor">Propor lei</h3>
        <p className="pol-ink-2">
          Só deputados e o gabinete (chefe de Estado e ministros) propõem e votam leis. Deputado é quem ocupa uma
          cadeira ganha pelo partido na eleição parlamentar
          {rules ? `, sendo cidadão de nível ${rules.seatLevel} ou mais` : ""}.
        </p>
        <p className="pol-help">{limitText}</p>
      </section>
    );
  }

  const all = [...bills.open, ...bills.recent];
  const myOpen = bills.open.find((bill) => bill.proposer?.accountId === myAccountId);
  const lastMine = all
    .filter((bill) => bill.proposer?.accountId === myAccountId)
    .map((bill) => Date.parse(bill.proposedAt))
    .reduce((a, b) => Math.max(a, b), 0);
  const freeAt = lastMine + DEPUTY_INTERVAL_MS;
  const waiting = !inCabinet && lastMine > 0 && freeAt > Date.now();
  const topicOpen = SINGLE_TOPIC.includes(kind) && bills.open.some((bill) => bill.kind === kind);

  const titleMax = rules?.billTitleMax;
  const descriptionMax = rules?.billDescriptionMax;
  const percentValue = Number(percent);
  const percentOk = percent.trim() !== "" && Number.isInteger(percentValue) && percentValue >= 0 && percentValue <= 100;
  const trimmedName = name.trim();
  const nameOk =
    trimmedName.length > 0 &&
    (!rules || (trimmedName.length >= rules.stateNameMin && trimmedName.length <= rules.stateNameMax));

  const targets = formTargets(politics.governmentForm);
  const lockedUntil =
    politics.formLockedUntil && Date.parse(politics.formLockedUntil) > Date.now() ? politics.formLockedUntil : null;
  const electionVoting = politics.election?.phase === "VOTACAO";
  const heirs = [politics.monarchy?.heir1?.accountId, politics.monarchy?.heir2?.accountId];
  // Monarca: qualquer cidadão (o chefe de Estado atual também). Moção e herdeiro: sem o monarca,
  // o primeiro-ministro e os herdeiros.
  const nomineeOptions =
    kind === "FORMA_DE_GOVERNO"
      ? citizens
      : citizens.filter(
          (citizen) =>
            citizen.accountId !== politics.primeMinister?.accountId &&
            citizen.accountId !== politics.head?.accountId &&
            !heirs.includes(citizen.accountId),
        );
  const heirsFull = politics.monarchy?.heir2 != null;
  const minLevel = rules?.officeCandidateLevel ?? 0;

  let blocked: ReactNode = null;
  if (myOpen) {
    blocked = `Você já tem um projeto em votação (“${myOpen.title}”); espere ele fechar.`;
  } else if (waiting) {
    blocked = (
      <>
        Deputado propõe 1 projeto a cada 24 h. <Deadline at={new Date(freeAt).toISOString()} prefix="Libera em" />
      </>
    );
  } else if (topicOpen) {
    blocked = `Já há um projeto de ${billKindLabel[kind].toLowerCase()} em votação.`;
  } else if (kind === "FORMA_DE_GOVERNO" && lockedUntil) {
    blocked = (
      <>
        A forma de governo mudou há pouco. <Deadline at={lockedUntil} prefix="Nova troca libera em" />
      </>
    );
  } else if (kind === "FORMA_DE_GOVERNO" && targets.length === 0) {
    blocked = `${governmentLabel[politics.governmentForm]} ainda não troca de forma por lei.`;
  } else if ((kind === "FORMA_DE_GOVERNO" || kind === "MOCAO_DE_CENSURA") && electionVoting) {
    blocked = "Há eleição em votação; espere o resultado para propor.";
  } else if (!title.trim()) {
    blocked = "Escreva o título.";
  } else if (!description.trim()) {
    blocked = "Escreva o texto da lei.";
  } else if (kind === "IMPOSTO" && !percentOk) {
    blocked = "A taxa vai de 0 a 100%, sem casas decimais.";
  } else if (kind === "TAMANHO_PARLAMENTO" && size == null) {
    blocked = "Escolha o novo tamanho.";
  } else if (kind === "NOME_DO_ESTADO" && !nameOk) {
    blocked = rules
      ? `O nome tem de ${rules.stateNameMin} a ${rules.stateNameMax} caracteres.`
      : "Escreva o novo nome.";
  } else if (kind === "APROVACAO_DE_HERDEIRO" && heirsFull) {
    blocked = "Os dois postos de herdeiro estão ocupados.";
  } else if (kind === "FORMA_DE_GOVERNO" && !(target && targets.includes(target))) {
    blocked = "Escolha a nova forma de governo.";
  } else if (kind === "FORMA_DE_GOVERNO" && target === "MONARQUIA_CONSTITUCIONAL" && !nominee) {
    blocked = "Escolha o candidato a monarca.";
  } else if (kind === "TRANSFERENCIA_DE_PROVINCIA" && (bills.transfer?.provinces.length ?? 0) === 0) {
    blocked = "O país não tem província para entregar: a capital fica, e ele precisa de mais uma.";
  } else if (kind === "TRANSFERENCIA_DE_PROVINCIA" && !province) {
    blocked = "Escolha a província.";
  } else if (kind === "TRANSFERENCIA_DE_PROVINCIA" && !receiver) {
    blocked = "Escolha o país que recebe.";
  } else if (kind === "AUTORIZACAO_DE_GUERRA" && fronts.length === 0) {
    blocked = "Nenhuma província do país faz fronteira com alvo possível agora.";
  } else if (kind === "AUTORIZACAO_DE_GUERRA" && !front) {
    blocked = "Escolha a província que ataca.";
  } else if (kind === "AUTORIZACAO_DE_GUERRA" && !warTarget) {
    blocked = "Escolha o alvo.";
  } else if (kind === "INDEPENDENCIA_DE_PROVINCIA" && (bills.transfer?.provinces.length ?? 0) === 0) {
    blocked = "O país não tem província que possa ficar independente: a capital fica, e ele precisa de mais uma.";
  } else if (kind === "INDEPENDENCIA_DE_PROVINCIA" && !province) {
    blocked = "Escolha a província.";
  } else if (kind === "MOCAO_DE_CENSURA" && !nominee) {
    blocked = "Escolha o novo primeiro-ministro.";
  } else if (kind === "APROVACAO_DE_HERDEIRO" && !nominee) {
    blocked = "Escolha o herdeiro.";
  }

  const submit = async () => {
    const proposal: Proposal = {
      kind,
      title: title.trim(),
      description: description.trim(),
    };
    if (kind === "IMPOSTO") {
      proposal.resource = resource;
      proposal.percent = percentValue;
    } else if (kind === "TAMANHO_PARLAMENTO" && size != null) {
      proposal.size = size;
    } else if (kind === "NOME_DO_ESTADO") {
      proposal.name = trimmedName;
    } else if (kind === "FORMA_DE_GOVERNO" && target) {
      proposal.form = target;
      if (target === "MONARQUIA_CONSTITUCIONAL") {
        proposal.accountId = nominee;
      }
    } else if (kind === "MOCAO_DE_CENSURA" || kind === "APROVACAO_DE_HERDEIRO") {
      proposal.accountId = nominee;
    } else if (kind === "TRANSFERENCIA_DE_PROVINCIA") {
      proposal.provinceId = province;
      proposal.countryId = receiver;
    } else if (kind === "INDEPENDENCIA_DE_PROVINCIA") {
      proposal.provinceId = province;
    } else if (kind === "POLITICA_DE_FRONTEIRAS") {
      proposal.closed = !politics.bordersClosed;
    } else if (kind === "CENSURA_DE_IMPRENSA") {
      proposal.closed = !politics.pressCensored;
    } else if (kind === "AUTORIZACAO_DE_GUERRA") {
      proposal.provinceId = front;
      proposal.targetProvinceId = warTarget;
    }
    const result = await run(() => proposeBill(api, worldId, politics.countryId, proposal));
    if (result) {
      setTitle("");
      setDescription("");
      setPercent("");
      setSize(null);
      setName("");
      setTarget(null);
      setNominee("");
      onResult(result);
    }
  };

  const currentTax = resource === "TODOS" ? null : politics.taxes[resource];

  return (
    <section className="pol-well pol-parl-propose" aria-labelledby="parl-propor">
      <div className="pol-parl-propose-head">
        <div>
          <h3 id="parl-propor">Propor lei</h3>
          <p className="pol-ink-2 pol-small">
            O projeto entra em votação
            {rules ? ` por ${rules.billVotingHours} h` : ""} assim que você envia.
          </p>
        </div>
        <p className="pol-help pol-parl-limit">{limitText}</p>
      </div>

      <fieldset className="pol-choices pol-parl-kinds">
        <legend className="pol-small pol-muted">Tipo de lei</legend>
        <div className="pol-parl-kind-row">
          {kinds.map((item) => (
            <label key={item} className="pol-choice">
              <input
                type="radio"
                name="parl-tipo"
                value={item}
                checked={kind === item}
                onChange={() => {
                  setKind(item);
                  setNominee("");
                }}
              />
              {billKindLabel[item]}
            </label>
          ))}
        </div>
        <p className="pol-help">{kindHelp[kind]}</p>
      </fieldset>

      <div className="pol-field">
        <label htmlFor="parl-titulo">Título</label>
        <input
          id="parl-titulo"
          aria-describedby={titleMax ? "parl-titulo-ajuda" : undefined}
          type="text"
          value={title}
          maxLength={titleMax}
          onChange={(event) => setTitle(event.target.value)}
        />
        {titleMax ? (
          <span id="parl-titulo-ajuda" className="pol-help">
            Até {titleMax} caracteres
          </span>
        ) : null}
      </div>
      <div className="pol-field">
        <label htmlFor="parl-texto">Texto da lei</label>
        <textarea
          id="parl-texto"
          aria-describedby={descriptionMax ? "parl-texto-ajuda" : undefined}
          rows={4}
          value={description}
          maxLength={descriptionMax}
          onChange={(event) => setDescription(event.target.value)}
        />
        {descriptionMax ? (
          <span id="parl-texto-ajuda" className="pol-help">
            Até {descriptionMax} caracteres
          </span>
        ) : null}
      </div>

      {kind === "IMPOSTO" ? (
        <div className="pol-parl-grid-2">
          <div className="pol-field">
            <label htmlFor="parl-recurso">Recurso</label>
            <select
              id="parl-recurso"
              aria-describedby={currentTax != null ? "parl-recurso-ajuda" : undefined}
              value={resource}
              onChange={(event) => setResource(event.target.value)}
            >
              {TAX_RESOURCES.map((item) => (
                <option key={item} value={item}>
                  {item === "TODOS" ? "Todos os recursos" : (factoryLabel[item] ?? item)}
                </option>
              ))}
            </select>
            {currentTax != null ? (
              <span id="parl-recurso-ajuda" className="pol-help">
                Hoje: {currentTax}%
              </span>
            ) : null}
          </div>
          <div className="pol-field">
            <label htmlFor="parl-taxa">Taxa em %</label>
            <input
              id="parl-taxa"
              aria-describedby="parl-taxa-ajuda"
              type="number"
              inputMode="numeric"
              min={0}
              max={100}
              step={1}
              value={percent}
              onChange={(event) => setPercent(event.target.value)}
            />
            <span id="parl-taxa-ajuda" className="pol-help">
              De 0 a 100%
            </span>
          </div>
          {percentOk ? (
            <p className="pol-parl-preview">
              Na votação aparece como{" "}
              <strong>
                Imposto de {percentValue}% sobre {resourceText(resource)}
              </strong>
              . Se o Ministro da Economia votar, o voto dele decide na hora.
            </p>
          ) : null}
        </div>
      ) : null}

      {kind === "TAMANHO_PARLAMENTO" ? (
        <fieldset className="pol-choices">
          <legend className="pol-small pol-muted">Novo tamanho</legend>
          <div className="pol-parl-sizes">
            {(rules?.parliamentSizes ?? []).map((item) => (
              <label key={item} className="pol-choice">
                <input
                  type="radio"
                  name="parl-tamanho"
                  value={item}
                  checked={size === item}
                  disabled={item === politics.parliamentSize}
                  onChange={() => setSize(item)}
                />
                <span>
                  <strong>{item}</strong>
                  {item === politics.parliamentSize ? <span className="pol-muted pol-small"> atual</span> : null}
                </span>
              </label>
            ))}
          </div>
          <p className="pol-help">
            Próxima eleição com {politics.parliamentSize} cadeiras. A mudança vale a partir da eleição seguinte à
            aprovação.
          </p>
        </fieldset>
      ) : null}

      {kind === "NOME_DO_ESTADO" ? (
        <div className="pol-field pol-parl-name">
          <label htmlFor="parl-nome">Novo nome do Estado</label>
          <input
            id="parl-nome"
            aria-describedby="parl-nome-ajuda"
            type="text"
            value={name}
            maxLength={rules?.stateNameMax}
            onChange={(event) => setName(event.target.value)}
          />
          <span id="parl-nome-ajuda" className="pol-help">
            {rules ? `De ${rules.stateNameMin} a ${rules.stateNameMax} caracteres. ` : ""}
            Nome atual: {politics.countryName}
          </span>
        </div>
      ) : null}

      {kind === "FORMA_DE_GOVERNO" && targets.length > 0 ? (
        <fieldset className="pol-choices">
          <legend className="pol-small pol-muted">Nova forma de governo</legend>
          {targets.map((item) => (
            <label key={item} className="pol-choice">
              <input
                type="radio"
                name="parl-forma"
                value={item}
                checked={target === item}
                onChange={() => {
                  setTarget(item);
                  setNominee("");
                }}
              />
              {governmentLabel[item]}
            </label>
          ))}
          <p className="pol-help">
            {target ? `${formHelp[target] ?? ""} ` : ""}
            Forma atual: {governmentLabel[politics.governmentForm]}. A ditadura vem da declaração de ditadura, numa
            próxima etapa.
          </p>
        </fieldset>
      ) : null}

      {kind === "TRANSFERENCIA_DE_PROVINCIA" && bills.transfer ? (
        <>
          <div className="pol-field">
            <label htmlFor="parl-provincia">Província</label>
            <select id="parl-provincia" value={province} onChange={(event) => setProvince(event.target.value)}>
              <option value="">Escolha uma província</option>
              {bills.transfer.provinces.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-field">
            <label htmlFor="parl-recebe">País que recebe</label>
            <select id="parl-recebe" value={receiver} onChange={(event) => setReceiver(event.target.value)}>
              <option value="">Escolha um país</option>
              {bills.transfer.countries.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name}
                </option>
              ))}
            </select>
            <span className="pol-help">
              A capital não se transfere, e uma província só tem uma transferência em andamento por vez.
              {rules
                ? ` Nas ${rules.provinceTransferLockHours} h depois de trocar a forma de governo, não há transferência.`
                : ""}
            </span>
          </div>
        </>
      ) : null}

      {kind === "AUTORIZACAO_DE_GUERRA" && fronts.length > 0 ? (
        <>
          <div className="pol-field">
            <label htmlFor="parl-ataca">Província que ataca</label>
            <select
              id="parl-ataca"
              value={front}
              onChange={(event) => {
                setFront(event.target.value);
                setWarTarget("");
              }}
            >
              <option value="">Escolha uma província</option>
              {fronts.map((item) => (
                <option key={item.province.id} value={item.province.id}>
                  {item.province.name}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-field">
            <label htmlFor="parl-alvo">Alvo</label>
            <select
              id="parl-alvo"
              value={warTarget}
              disabled={!front}
              onChange={(event) => setWarTarget(event.target.value)}
            >
              <option value="">{front ? "Escolha o alvo" : "Escolha antes a província que ataca"}</option>
              {warTargets.map((item) => (
                <option key={item.provinceId} value={item.provinceId}>
                  {item.provinceName} ({item.countryName})
                </option>
              ))}
            </select>
            <span className="pol-help">
              Só vizinhas de outros países; não contra província independente nem em paz.
            </span>
          </div>
        </>
      ) : null}

      {kind === "CENSURA_DE_IMPRENSA" ? (
        <p className="pol-help">
          {politics.pressCensored
            ? "A censura está ativa; este projeto a acaba."
            : "A imprensa está livre; este projeto liga a censura."}
        </p>
      ) : null}

      {kind === "POLITICA_DE_FRONTEIRAS" ? (
        <p className="pol-help">
          {politics.bordersClosed
            ? "As fronteiras estão fechadas; este projeto as abre."
            : "As fronteiras estão abertas; este projeto as fecha."}
        </p>
      ) : null}

      {kind === "INDEPENDENCIA_DE_PROVINCIA" && bills.transfer ? (
        <div className="pol-field">
          <label htmlFor="parl-independente">Província</label>
          <select id="parl-independente" value={province} onChange={(event) => setProvince(event.target.value)}>
            <option value="">Escolha uma província</option>
            {bills.transfer.provinces.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
              </option>
            ))}
          </select>
          <span className="pol-help">
            A capital não fica independente. A província leva prédios e tesouro; o governador sai.
          </span>
        </div>
      ) : null}

      {kind === "MOCAO_DE_CENSURA" ||
      kind === "APROVACAO_DE_HERDEIRO" ||
      (kind === "FORMA_DE_GOVERNO" && target === "MONARQUIA_CONSTITUCIONAL") ? (
        <div className="pol-field">
          <label htmlFor="parl-indicado">
            {kind === "MOCAO_DE_CENSURA"
              ? "Novo primeiro-ministro"
              : kind === "APROVACAO_DE_HERDEIRO"
                ? "Herdeiro indicado"
                : "Candidato a monarca"}
          </label>
          <select
            id="parl-indicado"
            aria-describedby="parl-indicado-ajuda"
            value={nominee}
            onChange={(event) => setNominee(event.target.value)}
          >
            <option value="">Escolha um cidadão</option>
            {nomineeOptions.map((citizen) => {
              const low = citizen.level < minLevel;
              return (
                <option key={citizen.accountId} value={citizen.accountId} disabled={low}>
                  {citizen.name}, nível {citizen.level}
                  {low ? ` (precisa de nível ${minLevel})` : ""}
                </option>
              );
            })}
          </select>
          <span id="parl-indicado-ajuda" className="pol-help">
            {kind === "MOCAO_DE_CENSURA" ? `Hoje: ${politics.primeMinister?.name ?? "cargo vago"}. ` : ""}
            {kind === "APROVACAO_DE_HERDEIRO"
              ? `1º herdeiro: ${politics.monarchy?.heir1?.name ?? "nenhum"}; o indicado ocupa o primeiro posto vago. `
              : ""}
            {rules
              ? `O indicado precisa ser cidadão ativo de nível ${rules.officeCandidateLevel} ou mais, com conta de ${rules.officeCandidateAccountDays} dias ou mais, e não pode ter cargo de chefia em outro país.`
              : ""}
          </span>
        </div>
      ) : null}

      <div className="pol-actions">
        <button
          type="button"
          className="pol-button primary"
          disabled={busy || blocked != null}
          onClick={() => void submit()}
        >
          Propor lei
        </button>
        {blocked ? (
          <span className="pol-help">{blocked}</span>
        ) : (
          <span className="pol-help">
            {inCabinet
              ? "No gabinete, você não tem limite diário."
              : "Depois de enviar, o próximo projeto libera em 24 h."}
          </span>
        )}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
