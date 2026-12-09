import "../../styles/tasks.css";
import { useCallback, useEffect, useState } from "react";
import type { ApiClient } from "../../lib/apiClient";
import { formatDuration, secondsUntil, useNow } from "../../lib/time";
import { money, number } from "../economy/format";
import { ErrorLine, useCommand } from "../economy/useCommand";
import type { PlayerView } from "../world/types";
import { claimTask, DAILY_NAMES, getTasks, STARTER_TEXT, XP_SOURCES, type TasksView } from "./tasksApi";

type Props = { api: ApiClient; worldId: string; onPlayer?: (player: PlayerView) => void; onChanged?: () => void };

/** Tarefas de início, missões diárias e histórico de XP (Docs/01, seção 13). */
export function TasksCard({ api, worldId, onChanged }: Props) {
  const [view, setView] = useState<TasksView | null>(null);
  const [congrats, setCongrats] = useState<string[]>([]);
  const [history, setHistory] = useState(false);
  const { busy, error, run } = useCommand();
  const now = useNow(60_000);

  const show = useCallback(
    (result: TasksView) => {
      if (!Array.isArray(result?.daily)) {
        return;
      }
      setView(result);
      if (result.starterJustDone?.length) {
        setCongrats(result.starterJustDone);
        onChanged?.();
      }
    },
    [onChanged],
  );

  useEffect(() => {
    getTasks(api, worldId).then(show, () => setView(null));
  }, [api, worldId, show]);

  if (!view) {
    return null;
  }
  const left = secondsUntil(view.resetsAt, now);

  return (
    <div className="card tasks" aria-label="Missões">
      {congrats.length > 0 && (
        <p className="sm" role="status">
          Parabéns, comandante!{" "}
          {congrats.length === 1 ? "Tarefa de início concluída" : `${congrats.length} tarefas de início concluídas`}; o
          prêmio já está na sua conta.{" "}
          <button type="button" className="link-button" onClick={() => setCongrats([])}>
            Fechar
          </button>
        </p>
      )}
      {view.starter && (
        <div className="tasks-starter" aria-label="Tarefa de início">
          <h3 className="lbl">
            Tarefa {view.starter.step}/{view.starter.total}
          </h3>
          <p className="sm">
            {STARTER_TEXT[view.starter.key]} Prêmio: {money.format(view.starter.money)} e{" "}
            {number.format(view.starter.diamonds)} diamantes.
            {view.starter.key === "EXPLORAR" && ` Telas vistas: ${view.starter.explored.length} de 3.`}
          </p>
        </div>
      )}
      <div className="tasks-head">
        <h3 className="lbl">Missões diárias</h3>
      </div>
      <p className="sm mut">
        Resgate o prêmio no mesmo dia; as missões zeram às 00:00 UTC
        {left != null && left > 0 && ` (em ${formatDuration(left)})`}.
      </p>
      <ul className="tasks-list" aria-label="Missões diárias">
        {view.daily.map((task) => (
          <li key={task.key}>
            <div className="tasks-row">
              <span>{DAILY_NAMES[task.key] ?? task.key}</span>
              <span className="fig sm mut">
                {Math.min(task.progress, task.goal)}/{task.goal}
              </span>
            </div>
            <div className="tasks-bar" aria-hidden="true">
              <div style={{ width: `${task.goal > 0 ? Math.min(100, (task.progress / task.goal) * 100) : 0}%` }} />
            </div>
            <span className="sm mut">
              {[
                task.money > 0 && money.format(task.money),
                task.xp > 0 && `${task.xp} XP`,
                `${task.diamonds} diamantes`,
              ]
                .filter(Boolean)
                .join(", ")}
              {task.minLevel > 1 && ` · nível ${task.minLevel}+`}
            </span>{" "}
            {task.claimed ? (
              <span className="sm tasks-done">resgatado</span>
            ) : task.done && !task.problem ? (
              <button
                type="button"
                className="btn tasks-claim"
                disabled={busy}
                onClick={() =>
                  void run(() => claimTask(api, worldId, task.key)).then((result) => {
                    if (result) {
                      show(result.tasks);
                      onChanged?.();
                    }
                  })
                }
              >
                Resgatar
              </button>
            ) : null}
          </li>
        ))}
      </ul>
      <p className="sm">
        XP nas últimas 24 horas: {number.format(view.xp24h)}{" "}
        {view.xpHistory.length > 0 && (
          <button type="button" className="link-button" onClick={() => setHistory(!history)}>
            {history ? "Esconder histórico" : "Ver histórico"}
          </button>
        )}
      </p>
      {history && (
        <ul className="rows" aria-label="Histórico de XP">
          {view.xpHistory.map((entry, index) => (
            <li key={`${entry.at}-${index}`} className="small muted">
              +{number.format(entry.amount)} XP de {XP_SOURCES[entry.source] ?? entry.source} às{" "}
              {new Date(entry.at).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}
            </li>
          ))}
        </ul>
      )}
      <ErrorLine message={error} />
    </div>
  );
}
