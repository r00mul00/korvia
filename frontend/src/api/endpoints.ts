import { apiRequest } from "./client";
import { setAccessToken } from "./tokenStore";
import type {
  Notification,
  Page,
  Project,
  Task,
  TaskComment,
  TaskStatus,
  TokenResponse,
  UnreadCount,
  User,
} from "./types";

// ---------- autenticação ----------

export async function login(email: string, password: string): Promise<void> {
  const body = await apiRequest<TokenResponse>("/auth/login", {
    method: "POST",
    body: { email, password },
    skipRefresh: true,
  });
  setAccessToken(body.accessToken);
}

export function register(email: string, password: string, fullName: string): Promise<User> {
  return apiRequest<User>("/auth/register", {
    method: "POST",
    body: { email, password, fullName },
    skipRefresh: true,
  });
}

export async function logout(): Promise<void> {
  await apiRequest<void>("/auth/logout", { method: "POST", skipRefresh: true });
  setAccessToken(null);
}

export function fetchMe(): Promise<User> {
  return apiRequest<User>("/users/me");
}

// ---------- projetos ----------

export function listProjects(): Promise<Page<Project>> {
  return apiRequest<Page<Project>>("/projects?size=100&sort=name,asc");
}

export function getProject(projectId: string): Promise<Project> {
  return apiRequest<Project>(`/projects/${projectId}`);
}

// ---------- tarefas ----------

/** Tarefas de uma coluna do Kanban. Cada coluna faz a própria consulta, pelo filtro do backend. */
export function listTasksByStatus(projectId: string, status: TaskStatus): Promise<Page<Task>> {
  const params = new URLSearchParams({ status, size: "200", sort: "createdAt,desc" });
  return apiRequest<Page<Task>>(`/projects/${projectId}/tasks?${params.toString()}`);
}

/** Move a tarefa. O backend valida a transição e pode responder 409. */
export function changeTaskStatus(taskId: string, status: TaskStatus): Promise<Task> {
  return apiRequest<Task>(`/tasks/${taskId}/status`, { method: "PATCH", body: { status } });
}

// ---------- comentários ----------

/** Comentários da tarefa, do mais antigo para o mais novo. */
export function listComments(taskId: string): Promise<Page<TaskComment>> {
  return apiRequest<Page<TaskComment>>(`/tasks/${taskId}/comments?size=100&sort=createdAt,asc`);
}

export function createComment(taskId: string, body: string): Promise<TaskComment> {
  return apiRequest<TaskComment>(`/tasks/${taskId}/comments`, { method: "POST", body: { body } });
}

export function editComment(commentId: string, body: string): Promise<TaskComment> {
  return apiRequest<TaskComment>(`/comments/${commentId}`, { method: "PUT", body: { body } });
}

export function deleteComment(commentId: string): Promise<void> {
  return apiRequest<void>(`/comments/${commentId}`, { method: "DELETE" });
}

// ---------- notificações ----------

/** Notificações do usuário, da mais nova para a mais antiga. */
export function listNotifications(unreadOnly = false): Promise<Page<Notification>> {
  return apiRequest<Page<Notification>>(`/notifications?unreadOnly=${unreadOnly}&size=20`);
}

export function unreadNotificationCount(): Promise<UnreadCount> {
  return apiRequest<UnreadCount>("/notifications/unread-count");
}

export function markNotificationRead(notificationId: string): Promise<Notification> {
  return apiRequest<Notification>(`/notifications/${notificationId}/read`, { method: "PATCH" });
}
