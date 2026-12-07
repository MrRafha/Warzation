import { billKindLabel, billStatusLabel } from "../labels";
import type { BillStatus, BillView } from "../types";
import { shortTime } from "../ui";
import { changeText } from "./BillItem";

const statusClass: Record<BillStatus, string> = {
  ABERTO: "pol-chip",
  APROVADO: "pol-chip accent",
  NAO_APLICADO: "pol-chip warn",
  REJEITADO: "pol-chip",
  VETADO: "pol-chip danger",
  RETIRADO: "pol-chip",
};

/** Placar final escrito; veto e retirada dizem como acabou. */
function howText(bill: BillView): string {
  const score = `${bill.yes} sim, ${bill.no} não`;
  if (bill.status === "VETADO") {
    return `Vetada pelo chefe de Estado com ${score}`;
  }
  if (bill.status === "RETIRADO") {
    return `Retirada por quem propôs com ${score}`;
  }
  return bill.eligible != null ? `${score}, de ${bill.eligible} que podiam votar` : score;
}

/** Leis decididas há pouco, da mais recente para a mais antiga. */
export function RecentBills({
  bills,
  partyOf,
  nameOf,
}: {
  bills: BillView[];
  partyOf: (accountId: string) => string | null;
  nameOf?: (accountId: string) => string | null;
}) {
  return (
    <section className="pol-section" aria-labelledby="parl-recentes">
      <h3 id="parl-recentes">Leis recentes</h3>
      {bills.length === 0 ? (
        <p className="pol-muted">Nenhuma lei foi decidida ainda.</p>
      ) : (
        <div className="pol-table-wrap">
          <table className="pol-table" aria-labelledby="parl-recentes">
            <thead>
              <tr>
                <th scope="col">Lei</th>
                <th scope="col">Resultado</th>
                <th scope="col">Placar</th>
                <th scope="col" className="num">
                  Quando
                </th>
              </tr>
            </thead>
            <tbody>
              {bills.map((bill) => {
                const party = bill.proposer ? partyOf(bill.proposer.accountId) : null;
                const change = changeText(bill, nameOf);
                return (
                  <tr key={bill.id}>
                    <td>
                      <div className="pol-parl-strong">{bill.title}</div>
                      <div className="pol-muted pol-small">
                        {billKindLabel[bill.kind]}
                        {bill.proposer ? `, de ${bill.proposer.name}${party ? ` (${party})` : ""}` : ""}
                      </div>
                      {change ? <div className="pol-ink-2 pol-small">{change}</div> : null}
                    </td>
                    <td>
                      <span className={statusClass[bill.status]}>{billStatusLabel[bill.status]}</span>
                    </td>
                    <td className="pol-ink-2">{howText(bill)}</td>
                    <td className="num pol-muted">{bill.closedAt ? shortTime(bill.closedAt) : ""}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
