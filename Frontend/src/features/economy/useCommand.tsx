import { useCallback, useState } from "react";
import { ApiError } from "../../lib/apiClient";

/** Estado de um botão de ação: ocupado enquanto o servidor responde e a mensagem de erro dele. */
export function useCommand() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const run = useCallback(async <T,>(action: () => Promise<T>): Promise<T | null> => {
    setBusy(true);
    setError(null);
    try {
      return await action();
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Erro inesperado");
      return null;
    } finally {
      setBusy(false);
    }
  }, []);
  return { busy, error, run, setError };
}

export function ErrorLine({ message }: { message: string | null }) {
  return message ? (
    <p className="lobby-error" role="alert">
      {message}
    </p>
  ) : null;
}
