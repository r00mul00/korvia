import type { TaskStatus } from "../api/types";

export const taskKeys = {
  project: (projectId: string) => ["tasks", projectId] as const,
  column: (projectId: string, status: TaskStatus) => ["tasks", projectId, status] as const,
};
