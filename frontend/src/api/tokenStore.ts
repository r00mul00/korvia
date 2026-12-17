// Access token guardado SOMENTE em memória (decisão D29).
// Não vai para localStorage nem sessionStorage: nada de script de outra origem
// consegue ler o token depois de um XSS, porque ele não fica no armazenamento do navegador.
// Ao recarregar a página, o token é obtido de novo pelo refresh token (cookie HttpOnly).

let accessToken: string | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function setAccessToken(token: string | null): void {
  accessToken = token;
}
