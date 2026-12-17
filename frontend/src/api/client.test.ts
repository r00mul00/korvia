import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { apiRequest, ApiError } from "./client";
import { getAccessToken, setAccessToken } from "./tokenStore";

/** Resposta JSON simulada, no formato de uma chamada fetch. */
function jsonResponse(status: number, body: unknown): Response {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

describe("cliente de API", () => {
  let fetchMock: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    setAccessToken(null);
    fetchMock = vi.fn();
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("envia o access token no cabeçalho Authorization", async () => {
    setAccessToken("token-atual");
    fetchMock.mockResolvedValueOnce(jsonResponse(200, { ok: true }));

    await apiRequest("/users/me");

    const [, init] = fetchMock.mock.calls[0];
    expect((init as RequestInit).headers).toMatchObject({ Authorization: "Bearer token-atual" });
    expect((init as RequestInit).credentials).toBe("include");
  });

  it("em 401, renova a sessão uma vez e repete a chamada com o novo token", async () => {
    setAccessToken("token-expirado");
    fetchMock
      .mockResolvedValueOnce(jsonResponse(401, { message: "expirado" })) // chamada original
      .mockResolvedValueOnce(jsonResponse(200, { accessToken: "token-novo", tokenType: "Bearer", expiresInSeconds: 900 })) // refresh
      .mockResolvedValueOnce(jsonResponse(200, { id: "1" })); // repetição

    const result = await apiRequest<{ id: string }>("/users/me");

    expect(result).toEqual({ id: "1" });
    expect(getAccessToken()).toBe("token-novo");
    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(fetchMock.mock.calls[1][0]).toBe("/api/auth/refresh");
  });

  it("sem sessão válida, 401 vira ApiError e o token é apagado", async () => {
    setAccessToken("token-expirado");
    fetchMock
      .mockResolvedValueOnce(jsonResponse(401, { message: "expirado" }))
      .mockResolvedValueOnce(jsonResponse(401, { message: "refresh inválido" }));

    await expect(apiRequest("/users/me")).rejects.toMatchObject({ status: 401 });
    expect(getAccessToken()).toBeNull();
  });

  it("usa a mensagem do backend quando ela existe", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(409, { message: "Transição inválida." }));

    const error = await apiRequest("/tasks/1/status", { method: "PATCH", body: { status: "DONE" }, skipRefresh: true })
      .catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).message).toBe("Transição inválida.");
  });

  it("não tenta renovar quando skipRefresh está ativo (ex.: login errado)", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(401, { message: "Credenciais inválidas." }));

    await expect(apiRequest("/auth/login", { method: "POST", body: {}, skipRefresh: true })).rejects.toBeInstanceOf(ApiError);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});
