import type { TaskComment } from "../api/types";

/**
 * Regras de exibição dos comentários. A decisão final é sempre do backend;
 * aqui só escondemos ações que não farão efeito.
 *
 * - Editar: somente o autor, e só com a tarefa e o projeto ativos.
 * - Excluir: o autor (o gerente também pode, mas a interface não oferece isso nesta etapa).
 */
export function canEditComment(comment: TaskComment, currentUserId: string, readOnly: boolean): boolean {
  return !readOnly && comment.authorId === currentUserId;
}

export function canDeleteComment(comment: TaskComment, currentUserId: string, readOnly: boolean): boolean {
  return canEditComment(comment, currentUserId, readOnly);
}

/**
 * Texto digitado é válido quando não está vazio depois de remover espaços.
 * O limite de 2000 vale para o texto bruto, como no backend (@Size antes do trim).
 */
export function isValidCommentBody(body: string): boolean {
  return body.trim().length > 0 && body.length <= 2000;
}

/** Data e hora no formato brasileiro, para exibir junto ao autor. */
export function formatCommentDate(isoDateTime: string): string {
  const date = new Date(isoDateTime);
  return date.toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit" });
}
