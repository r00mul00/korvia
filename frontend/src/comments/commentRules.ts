import type { TaskComment } from "../api/types";

export function canEditComment(comment: TaskComment, currentUserId: string, readOnly: boolean): boolean {
  return !readOnly && comment.authorId === currentUserId;
}

export function canDeleteComment(comment: TaskComment, currentUserId: string, readOnly: boolean): boolean {
  return canEditComment(comment, currentUserId, readOnly);
}

export function isValidCommentBody(body: string): boolean {
  return body.trim().length > 0 && body.length <= 2000;
}

export function formatCommentDate(isoDateTime: string): string {
  const date = new Date(isoDateTime);
  return date.toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit" });
}
