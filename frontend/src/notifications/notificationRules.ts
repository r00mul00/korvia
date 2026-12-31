import type { Notification } from "../api/types";

export function describeNotification(notification: Notification): string {
  const who = notification.actorName ?? "Alguém";
  switch (notification.type) {
    case "TASK_ASSIGNED":
      return notification.actorName
        ? `${who} atribuiu uma tarefa a você`
        : "Uma tarefa foi atribuída a você";
    case "COMMENT_ADDED":
      return `${who} comentou em uma tarefa em que você está envolvido`;
    case "DUE_SOON":
      return "Uma tarefa sua vence em até 1 dia";
  }
}

export function formatUnreadBadge(count: number): string | null {
  if (count <= 0) return null;
  return count > 9 ? "9+" : String(count);
}
