import { getAccessToken, setAccessToken } from "./tokenStore";
import type { ApiErrorBody, TokenResponse } from "./types";

/** Erro de API com a mensagem já pronta para exibir ao usuário. */
export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

const BASE = "/api";

// Uma única renovação em andamento: várias requisições 401 ao mesmo tempo
// disparam um só POST /api/auth/refresh, e as demais esperam o mesmo resultado.
let refreshing: Promise<boolean> | null = null;

/**
 * Troca o cookie de refresh por um novo access token.
 * Retorna false se não há sessão válida (cookie ausente, expirado ou revogado).
 */
export function refreshSession(): Promise<boolean> {
  if (!refreshing) {
    refreshing = fetch(`${BASE}/auth/refresh`, { method: "POST", credentials: "include" })
      .then(async (response) => {
        if (!response.ok) {
          setAccessToken(null);
          return false;
        }
        const body = (await response.json()) as TokenResponse;
        setAccessToken(body.accessToken);
        return true;
      })
      .catch(() => {
        setAccessToken(null);
        return false;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

async function toApiError(response: Response): Promise<ApiError> {
  let body: Partial<ApiErrorBody> = {};
  try {
    body = (await response.json()) as Partial<ApiErrorBody>;
  } catch {
    // corpo vazio ou não-JSON: usa a mensagem genérica abaixo
  }
  const fallback = response.status >= 500
    ? "Erro inesperado no servidor. Tente novamente."
    : "Não foi possível concluir a operação.";
  return new ApiError(response.status, body.message ?? fallback, body.fieldErrors ?? {});
}

interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  /** Não tenta renovar a sessão (usado nas próprias rotas de autenticação). */
  skipRefresh?: boolean;
}

/**
 * Chamada padrão à API.
 * Envia o access token; se receber 401, renova a sessão uma vez e repete a chamada.
 */
export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const send = (): Promise<Response> => {
    const headers: Record<string, string> = {};
    const token = getAccessToken();
    if (token) headers["Authorization"] = `Bearer ${token}`;
    if (options.body !== undefined) headers["Content-Type"] = "application/json";
    return fetch(`${BASE}${path}`, {
      method: options.method ?? "GET",
      headers,
      credentials: "include",
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  };

  let response = await send();
  if (response.status === 401 && !options.skipRefresh) {
    const renewed = await refreshSession();
    if (renewed) {
      response = await send();
    }
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
