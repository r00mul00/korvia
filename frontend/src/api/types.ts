export type TaskStatus = "BACKLOG" | "TODO" | "IN_PROGRESS" | "IN_REVIEW" | "DONE";
export type TaskPriority = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
export type UserRole = "ADMIN" | "USER";

export interface User {
  id: string;
  email: string;
  fullName: string;
  role: UserRole;
  active: boolean;
}

export interface Project {
  id: string;
  name: string;
  description: string | null;
  status: "ACTIVE" | "ARCHIVED";
  startDate: string | null;
  dueDate: string | null;
  ownerId: string;
  ownerName: string;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface Task {
  id: string;
  projectId: string;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  dueDate: string | null;
  overdue: boolean;
  completedAt: string | null;
  creatorId: string;
  assigneeId: string | null;
  assigneeName: string | null;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

export interface ApiErrorBody {
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}

export interface TaskComment {
  id: string;
  taskId: string;
  authorId: string;
  authorName: string;
  body: string;
  edited: boolean;
  createdAt: string;
  editedAt: string | null;
}

export type NotificationType = "TASK_ASSIGNED" | "COMMENT_ADDED" | "DUE_SOON";

export interface Notification {
  id: string;
  type: NotificationType;
  taskId: string;
  actorId: string | null;
  actorName: string | null;
  read: boolean;
  createdAt: string;
  readAt: string | null;
}

export interface UnreadCount {
  count: number;
}
