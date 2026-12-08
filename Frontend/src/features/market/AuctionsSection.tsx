import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import {
  bidDiamondLot,
  bidFactory,
  getAuctions,
  listFactory,
  type AuctionResult,
  type AuctionsView,
  type FactoryLot,
} from "./auctionApi";

type Props = { api: ApiClient; worldId: string };

/** Leilão de diamantes da hora e leilão de fábricas (Docs/01, seção 5.5). */
export function AuctionsSection({ api, worldId }: Props) {
  const [view, setView] = useState<AuctionsView | null>(null);
  const [lotBid, setLotBid] = useState("");
  const [bids, setBids] = useState<Record<string, string>>({});
  const [chosen, setChosen] = useState("");
  const [confirming, setConfirming] = useState(false);
  const { busy, error, run } = useCommand();
  const now = useNow(1_000);

  const load = useCallback(async () => {
    const result = await run(() => getAuctions(api, worldId));
    if (result) {
      setView(result);
    }
  }, [api, worldId, run]);

  useEffect(() => {
    void load();
  }, [load]);

  const apply = async (action: () => Promise<AuctionResult>) => {
    const result = await run(action);
    if (result) {
      setView(result.auctions);
    }
    return result;
  };

  if (!view) {
    return <ErrorLine message={error} />;
  }

  const lot = view.lot;
  const lotLeft = secondsUntil(lot.endsAt, now);
  const factory = view.listable.find((item) => item.factoryId === chosen) ?? null;

  const auctionRow = (item: FactoryLot) => {
    const left = item.endsAt ? secondsUntil(item.endsAt, now) : null;
    return (
      <li key={item.id} className="small">
        <strong>{item.factoryName ?? item.factoryId}</strong> de {item.sellerName ?? item.sellerId} · cofre{" "}
        {money.format(item.cash)}
        {item.status === "ABERTO" ? (
          <>
            {" "}
            ·{" "}
            {item.topBid > 0
              ? `lance de ${number.format(item.topBid)} diamantes (${item.topName ?? item.topId})`
              : "sem lance"}
            {left != null && left > 0 && <span className="muted"> · fecha em {formatDuration(left)}</span>}
            {item.mine && <span> · o maior lance é seu</span>}
            {!view.factoryBidProblem && !item.mine && (
              <span className="pol-field">
                <label htmlFor={`lance-${item.id}`}>Lance em diamantes</label>
                <input
                  id={`lance-${item.id}`}
                  inputMode="numeric"
                  placeholder={String(item.nextBid)}
                  value={bids[item.id] ?? ""}
                  onChange={(event) => setBids({ ...bids, [item.id]: event.target.value })}
                />
                <button
                  type="button"
                  className="pol-button"
                  disabled={busy || !(Number(bids[item.id] ?? item.nextBid) > 0)}
                  onClick={() =>
                    void apply(() => bidFactory(api, worldId, item.id, Number(bids[item.id] || item.nextBid)))
                  }
                >
                  Dar lance
                </button>
              </span>
            )}
          </>
        ) : (
          <span className="muted"> · na fila, lance mínimo {number.format(item.minBid)} diamantes</span>
        )}
      </li>
    );
  };

  return (
    <div aria-label="Leilões">
      <h3>Leilão de diamantes</h3>
      <p className="small">
        Lote de {number.format(lot.diamonds)} diamantes desta hora
        {lotLeft != null && lotLeft > 0 && `, fecha em ${formatDuration(lotLeft)}`}.{" "}
        {lot.topBid > 0
          ? `Maior lance: ${money.format(lot.topBid)} (${lot.mine ? "seu" : (lot.topName ?? lot.topId)}).`
          : "Ainda sem lance."}
      </p>
      {view.last && (
        <p className="muted small">
          Último lote: {view.last.winnerName ?? view.last.winnerId} levou por {money.format(view.last.price)}.
        </p>
      )}
      {view.lotProblem ? (
        <p className="muted small">Lance: {view.lotProblem}.</p>
      ) : (
        <div className="pol-field">
          <label htmlFor="lance-diamantes">Lance em reais</label>
          <input
            id="lance-diamantes"
            inputMode="numeric"
            placeholder={String(lot.nextBid)}
            value={lotBid}
            onChange={(event) => setLotBid(event.target.value)}
          />
          <button
            type="button"
            className="pol-button"
            disabled={busy}
            onClick={() =>
              void apply(() => bidDiamondLot(api, worldId, Number(lotBid || lot.nextBid))).then(() => setLotBid(""))
            }
          >
            Dar lance ({money.format(Number(lotBid || lot.nextBid))})
          </button>
          <span className="pol-help">
            O dinheiro do lance fica preso; se alguém der mais, ele volta na hora. O lance vencedor sai do jogo.
          </span>
        </div>
      )}

      <h3>Leilão de fábricas</h3>
      <p className="muted small">
        Todo dia às 15:00 UTC, as {view.perDay} primeiras da fila vão a leilão por 24 horas. Lances em diamantes, de
        nível {view.factoryBidLevel}+, ao menos {view.raisePercent}% acima do atual; um lance nos últimos{" "}
        {view.extendMinutes} minutos estende o leilão em {view.extendMinutes}. O vendedor recebe o lance menos{" "}
        {view.feePercent}%, e a fábrica vai com o cofre e os trabalhadores. Sem lance, ela volta ao dono.
      </p>
      {view.factoryBidProblem && <p className="muted small">Lance: {view.factoryBidProblem}.</p>}
      {view.open.length > 0 ? (
        <ul className="rows" aria-label="Fábricas em leilão">
          {view.open.map(auctionRow)}
        </ul>
      ) : (
        <p className="muted small">Nenhuma fábrica em leilão agora.</p>
      )}
      {view.queue.length > 0 && (
        <>
          <h4>Fila</h4>
          <ul className="rows" aria-label="Fila do leilão">
            {view.queue.map(auctionRow)}
          </ul>
        </>
      )}

      {view.listable.length > 0 && (
        <div className="card" aria-label="Anunciar fábrica">
          <div className="pol-field">
            <label htmlFor="leilao-fabrica">Anunciar uma fábrica (nível {view.factoryMinLevel}+)</label>
            <select
              id="leilao-fabrica"
              value={chosen}
              onChange={(event) => {
                setChosen(event.target.value);
                setConfirming(false);
              }}
            >
              <option value="">Escolha uma fábrica</option>
              {view.listable.map((item) => (
                <option key={item.factoryId} value={item.factoryId}>
                  {item.name}
                </option>
              ))}
            </select>
          </div>
          {factory &&
            (confirming ? (
              <>
                <p className="small">
                  Anunciar é <strong>irreversível</strong>: a fábrica entra na fila e não sai mais, nem o leilão se
                  cancela. Se ninguém der lance, ela volta para você; se vender, só volta a leilão depois de{" "}
                  {view.resaleDays} dias.
                </p>
                <button
                  type="button"
                  className="pol-button"
                  disabled={busy}
                  onClick={() =>
                    void apply(() => listFactory(api, worldId, factory.factoryId)).then((result) => {
                      if (result) {
                        setChosen("");
                        setConfirming(false);
                      }
                    })
                  }
                >
                  Anunciar sem volta
                </button>{" "}
                <button type="button" className="link-button" onClick={() => setConfirming(false)}>
                  Não anunciar
                </button>
              </>
            ) : (
              <button type="button" className="pol-button" onClick={() => setConfirming(true)}>
                Anunciar no leilão
              </button>
            ))}
        </div>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
