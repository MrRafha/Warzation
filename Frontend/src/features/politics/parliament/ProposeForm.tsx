import { useState, type ReactNode } from "react";
import type { ApiClient } from "../../../lib/apiClient";
import { ErrorLine, useCommand } from "../../economy/useCommand";
import { factoryLabel } from "../../economy/format";
import { billKindLabel, TAX_RESOURCES } from "../labels";
import { proposeBill } from "../politicsApi";
import type { BillCommandResult, BillKind, BillsView, PoliticsRules, PoliticsView, Proposal } from "../types";
import { Deadline } from "../ui";
import { resourceText } from "./BillItem";

const KINDS: BillKind[] = ["LEI_GENERICA", "IMPOSTO", "ORCAMENTO", "TAMANHO_PARLAMENTO", "NOME_DO_ESTADO"];

/** Tipos com um projeto por vez em votação (LawService.singleTopic). */
const SINGLE_TOPIC: BillKind[] = ["IMPOSTO", "TAMANHO_PARLAMENTO", "NOME_DO_ESTADO"];

/** Intervalo do deputado entre projetos (LawService: 24 horas). */
const DEPUTY_INTERVAL_MS = 24 * 3_600_000;

const kindHelp: Record<BillKind, string> = {
  LEI_GENERICA: "Texto livre, sem efeito automático no jogo.",
  IMPOSTO: "Taxa de 0 a 100% sobre um recurso ou sobre todos; aprovada, vale na hora.",
  ORCAMENTO: "Gasto simbólico: não tira dinheiro do tesouro.",
  TAMANHO_PARLAMENTO: "Muda o número de cadeiras a partir da próxima eleição.",
  NOME_DO_ESTADO: "Troca o nome oficial do Estado; não pode repetir o de outro país. Não pode ser vetada.",
};

type Props = {
  api: ApiClient;
  worldId: string;
  myAccountId: string;
  rules: PoliticsRules | null;
  politics: PoliticsView;
  bills: BillsView | null;
  onResult: (result: BillCommandResult) => void;
};

/** Formulário de projeto de lei; campos trocam conforme o tipo. */
export function ProposeForm({ api, worldId, myAccountId, rules, politics, bills, onResult }: Props) {
  const { busy, error, run } = useCommand();
  const [kind, setKind] = useState<BillKind>("LEI_GENERICA");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [resource, setResource] = useState<string>("TODOS");
  const [percent, setPercent] = useState("");
  const [size, setSize] = useState<number | null>(null);
  const [name, setName] = useState("");

  const legislator = bills?.legislator ?? false;
  const inCabinet =
    politics.head?.accountId === myAccountId ||
    Object.values(politics.cabinet).some((minister) => minister?.accountId === myAccountId);
  const limitText =
    "Deputado propõe 1 projeto a cada 24 h; chefe de Estado e ministros não têm esse limite. Cada um tem um projeto em votação por vez, e imposto, tamanho do parlamento e nome do Estado aceitam um projeto de cada tipo em votação.";

  if (!bills) {
    return null;
  }
  if (!legislator) {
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
  } else if (!title.trim()) {
    blocked = "Escreva o título.";
  } else if (!description.trim()) {
    blocked = "Escreva o texto da lei.";
  } else if (kind === "IMPOSTO" && !percentOk) {
    blocked = "A taxa vai de 0 a 100%, sem casas decimais.";
  } else if (kind === "TAMANHO_PARLAMENTO" && size == null) {
    blocked = "Escolha o novo tamanho.";
  } else if (kind === "NOME_DO_ESTADO" && !nameOk) {
    blocked = rules ? `O nome tem de ${rules.stateNameMin} a ${rules.stateNameMax} caracteres.` : "Escreva o novo nome.";
  }

  const submit = async () => {
    const proposal: Proposal = { kind, title: title.trim(), description: description.trim() };
    if (kind === "IMPOSTO") {
      proposal.resource = resource;
      proposal.percent = percentValue;
    } else if (kind === "TAMANHO_PARLAMENTO" && size != null) {
      proposal.size = size;
    } else if (kind === "NOME_DO_ESTADO") {
      proposal.name = trimmedName;
    }
    const result = await run(() => proposeBill(api, worldId, politics.countryId, proposal));
    if (result) {
      setTitle("");
      setDescription("");
      setPercent("");
      setSize(null);
      setName("");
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
            O projeto entra em votação{rules ? ` por ${rules.billVotingHours} h` : ""} assim que você envia.
          </p>
        </div>
        <p className="pol-help pol-parl-limit">{limitText}</p>
      </div>

      <fieldset className="pol-choices pol-parl-kinds">
        <legend className="pol-small pol-muted">Tipo de lei</legend>
        <div className="pol-parl-kind-row">
          {KINDS.map((item) => (
            <label key={item} className="pol-choice">
              <input type="radio" name="parl-tipo" value={item} checked={kind === item} onChange={() => setKind(item)} />
              {billKindLabel[item]}
            </label>
          ))}
        </div>
        <p className="pol-help">{kindHelp[kind]}</p>
      </fieldset>

      <div className="pol-field">
        <label htmlFor="parl-titulo">Título</label>
        <input id="parl-titulo" aria-describedby={titleMax ? "parl-titulo-ajuda" : undefined} type="text" value={title} maxLength={titleMax} onChange={(event) => setTitle(event.target.value)} />
        {titleMax ? <span id="parl-titulo-ajuda" className="pol-help">Até {titleMax} caracteres</span> : null}
      </div>
      <div className="pol-field">
        <label htmlFor="parl-texto">Texto da lei</label>
        <textarea id="parl-texto" aria-describedby={descriptionMax ? "parl-texto-ajuda" : undefined} rows={4} value={description} maxLength={descriptionMax} onChange={(event) => setDescription(event.target.value)} />
        {descriptionMax ? <span id="parl-texto-ajuda" className="pol-help">Até {descriptionMax} caracteres</span> : null}
      </div>

      {kind === "IMPOSTO" ? (
        <div className="pol-parl-grid-2">
          <div className="pol-field">
            <label htmlFor="parl-recurso">Recurso</label>
            <select id="parl-recurso" aria-describedby={currentTax != null ? "parl-recurso-ajuda" : undefined} value={resource} onChange={(event) => setResource(event.target.value)}>
              {TAX_RESOURCES.map((item) => (
                <option key={item} value={item}>
                  {item === "TODOS" ? "Todos os recursos" : (factoryLabel[item] ?? item)}
                </option>
              ))}
            </select>
            {currentTax != null ? <span id="parl-recurso-ajuda" className="pol-help">Hoje: {currentTax}%</span> : null}
          </div>
          <div className="pol-field">
            <label htmlFor="parl-taxa">Taxa em %</label>
            <input id="parl-taxa" aria-describedby="parl-taxa-ajuda"
              type="number"
              inputMode="numeric"
              min={0}
              max={100}
              step={1}
              value={percent}
              onChange={(event) => setPercent(event.target.value)}
            />
            <span id="parl-taxa-ajuda" className="pol-help">De 0 a 100%</span>
          </div>
          {percentOk ? (
            <p className="pol-parl-preview">
              Na votação aparece como <strong>Imposto de {percentValue}% sobre {resourceText(resource)}</strong>. Se o
              Ministro da Economia votar, o voto dele decide na hora.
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
          <input id="parl-nome" aria-describedby="parl-nome-ajuda" type="text" value={name} maxLength={rules?.stateNameMax} onChange={(event) => setName(event.target.value)} />
          <span id="parl-nome-ajuda" className="pol-help">
            {rules ? `De ${rules.stateNameMin} a ${rules.stateNameMax} caracteres. ` : ""}Nome atual: {politics.countryName}
          </span>
        </div>
      ) : null}

      <div className="pol-actions">
        <button type="button" className="pol-button primary" disabled={busy || blocked != null} onClick={() => void submit()}>
          Propor lei
        </button>
        {blocked ? (
          <span className="pol-help">{blocked}</span>
        ) : (
          <span className="pol-help">
            {inCabinet ? "No gabinete, você não tem limite diário." : "Depois de enviar, o próximo projeto libera em 24 h."}
          </span>
        )}
      </div>
      <ErrorLine message={error} />
    </section>
  );
}
