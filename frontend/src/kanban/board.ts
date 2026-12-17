import type { TaskStatus } from "../api/types";

export interface Column {
  status: TaskStatus;
  label: string;
}

/** Ordem das colunas do quadro, igual ao fluxo de trabalho. */
export const COLUMNS: readonly Column[] = [
  { status: "BACKLOG", label: "Backlog" },
  { status: "TODO", label: "A fazer" },
  { status: "IN_PROGRESS", label: "Em andamento" },
  { status: "IN_REVIEW", label: "Em revisão" },
  { status: "DONE", label: "Concluída" },
];

export const STATUS_LABEL: Record<TaskStatus, string> = Object.fromEntries(
  COLUMNS.map((column) => [column.status, column.label]),
) as Record<TaskStatus, string>;

/**
 * Espelho das transições do backend (TaskStatus.java).
 * Usado só para mostrar as opções válidas. A regra de verdade é a do servidor,
 * e uma transição recusada volta com 409 e a mensagem dele.
 */
const ALLOWED_NEXT: Record<TaskStatus, readonly TaskStatus[]> = {
  BACKLOG: ["TODO"],
  TODO: ["BACKLOG", "IN_PROGRESS"],
  IN_PROGRESS: ["TODO", "IN_REVIEW"],
  IN_REVIEW: ["IN_PROGRESS", "DONE"],
  DONE: ["IN_REVIEW"],
};

export function allowedTargets(from: TaskStatus): readonly TaskStatus[] {
  return ALLOWED_NEXT[from];
}

export function canMove(from: TaskStatus, to: TaskStatus): boolean {
  return from === to || ALLOWED_NEXT[from].includes(to);
}
