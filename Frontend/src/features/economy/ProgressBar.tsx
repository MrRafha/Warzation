type Props = { label: string; value: number; max: number; text?: string };

/** Barra de progresso padrão (XP, HP, armazém, cota). */
export function ProgressBar({ label, value, max, text }: Props) {
  return (
    <div className="progress">
      <span className="progress-label">
        {label} <strong>{text ?? `${value}/${max}`}</strong>
      </span>
      <progress aria-label={label} value={Math.min(value, max)} max={Math.max(1, max)} />
    </div>
  );
}
