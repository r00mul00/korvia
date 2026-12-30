import type { Notification } from "../api/types";

/**
 * Texto exibido para cada notificação. Fica separado da tela para ser testado sem renderizar.
 * Sem actorName (ex.: alerta de prazo), a frase não cita ninguém.
 */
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

/** Mostra "9+" acima de nove para não estourar o indicador. Zero não aparece. */
export function formatUnreadBadge(count: number): string | null {
  if (count <= 0) return null;
  return count > 9 ? "9+" : String(count);
}
