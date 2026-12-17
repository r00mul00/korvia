import type { TaskStatus } from "../api/types";

/** Chaves do React Query para as tarefas. Um prefixo por projeto facilita invalidar tudo de uma vez. */
export const taskKeys = {
  project: (projectId: string) => ["tasks", projectId] as const,
  column: (projectId: string, status: TaskStatus) => ["tasks", projectId, status] as const,
};
