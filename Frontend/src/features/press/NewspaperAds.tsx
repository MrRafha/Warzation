import { useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money } from "../economy/format";
import { advertise, AD_LINK_NAMES, type NewspaperResult, type NewspaperView } from "./pressApi";

type Props = {
  api: ApiClient;
  worldId: string;
  view: NewspaperView;
  busy: boolean;
  apply: (action: () => Promise<NewspaperResult>) => Promise<NewspaperResult | null>;
};

/** Anúncios ativos do jornal e a compra de um anúncio novo (Docs/01, seção 10). */
export function NewspaperAds({ api, worldId, view, busy, apply }: Props) {
  const [buying, setBuying] = useState(false);
  const [text, setText] = useState("");
  const [link, setLink] = useState(0);
  const [hours, setHours] = useState(view.adHours[0] ?? 24);
  const now = useNow(30_000);
  const price = view.adPrice * Math.max(1, Math.floor(hours / 24));
  const target = view.adLinks[link];

  return (
    <div aria-label="Anúncios">
      {view.ads.length > 0 && (
        <ul className="rows" aria-label="Anúncios ativos">
          {view.ads.map((ad) => {
            const left = secondsUntil(ad.endsAt, now);
            return (
              <li key={ad.id} className="small">
                <strong>Anúncio:</strong> {ad.text}{" "}
                <span className="muted">
                  ({AD_LINK_NAMES[ad.linkType]}: {ad.linkName ?? ad.linkId} · por {ad.buyerName ?? ad.buyerId}
                  {left != null && left > 0 && ` · mais ${formatDuration(left)}`})
                </span>
              </li>
            );
          })}
        </ul>
      )}
      {view.open &&
        (view.adProblem ? (
          <p className="muted small">Anunciar: {view.adProblem}.</p>
        ) : (
          <button type="button" className="link-button" onClick={() => setBuying(!buying)}>
            {buying ? "Fechar" : `Anunciar aqui (${money.format(view.adPrice)} por 24 horas)`}
          </button>
        ))}
      {buying && !view.adProblem && (
        <div className="card" aria-label="Novo anúncio">
          <div className="pol-field">
            <label htmlFor="anuncio-texto">Texto do anúncio</label>
            <input id="anuncio-texto" maxLength={200} value={text} onChange={(event) => setText(event.target.value)} />
          </div>
          <div className="pol-field">
            <label htmlFor="anuncio-destino">Leva para</label>
            <select id="anuncio-destino" value={link} onChange={(event) => setLink(Number(event.target.value))}>
              {view.adLinks.map((item, index) => (
                <option key={`${item.type}-${item.id}`} value={index}>
                  {AD_LINK_NAMES[item.type]}: {item.name ?? item.id}
                </option>
              ))}
            </select>
          </div>
          <div className="pol-field">
            <label htmlFor="anuncio-duracao">Duração</label>
            <select id="anuncio-duracao" value={hours} onChange={(event) => setHours(Number(event.target.value))}>
              {view.adHours.map((item) => (
                <option key={item} value={item}>
                  {item % 24 === 0 && item > 24 ? `${item / 24} dias` : `${item} horas`}
                </option>
              ))}
            </select>
          </div>
          <p className="muted small">Custa {money.format(price)}, vai para o caixa do jornal e não se cancela.</p>
          <button
            type="button"
            className="pol-button"
            disabled={busy || text.trim() === "" || !target}
            onClick={() =>
              void apply(() => advertise(api, worldId, view.newspaper.id, text, target!.type, target!.id, hours)).then(
                (result) => {
                  if (result) {
                    setText("");
                    setBuying(false);
                  }
                },
              )
            }
          >
            Comprar anúncio
          </button>
        </div>
      )}
    </div>
  );
}
