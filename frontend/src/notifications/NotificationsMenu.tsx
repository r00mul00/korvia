import { useEffect, useId, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { listNotifications, markNotificationRead, unreadNotificationCount } from "../api/endpoints";
import { formatCommentDate } from "../comments/commentRules";
import { describeNotification, formatUnreadBadge } from "./notificationRules";

/** Chaves do React Query das notificações. */
export const notificationKeys = {
  unread: ["notifications", "unread"] as const,
  list: ["notifications", "list"] as const,
};

/**
 * Botão com contador de não lidas e painel com as últimas notificações.
 * O contador é atualizado a cada minuto; ao abrir o painel, a lista é recarregada.
 */
export function NotificationsMenu() {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const containerRef = useRef<HTMLDivElement>(null);
  const panelId = useId();

  const unread = useQuery({
    queryKey: notificationKeys.unread,
    queryFn: unreadNotificationCount,
    refetchInterval: 60_000,
  });

  const list = useQuery({
    queryKey: notificationKeys.list,
    queryFn: () => listNotifications(),
    enabled: open,
  });

  const markRead = useMutation({
    mutationFn: markNotificationRead,
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: notificationKeys.unread }),
        queryClient.invalidateQueries({ queryKey: notificationKeys.list }),
      ]),
  });

  // Esc fecha; clique fora também fecha.
  useEffect(() => {
    if (!open) return;
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") setOpen(false);
    }
    function onPointerDown(event: PointerEvent) {
      if (!containerRef.current?.contains(event.target as Node)) setOpen(false);
    }
    window.addEventListener("keydown", onKeyDown);
    window.addEventListener("pointerdown", onPointerDown);
    return () => {
      window.removeEventListener("keydown", onKeyDown);
      window.removeEventListener("pointerdown", onPointerDown);
    };
  }, [open]);

  const badge = formatUnreadBadge(unread.data?.count ?? 0);
  const unreadTotal = unread.data?.count ?? 0;

  return (
    <div className="notifications" ref={containerRef}>
      <button
        type="button"
        className="ghost notifications-button"
        aria-expanded={open}
        aria-controls={panelId}
        aria-label={`Notificações${unreadTotal > 0 ? `, ${unreadTotal} não lidas` : ""}`}
        onClick={() => setOpen((value) => !value)}
      >
        Notificações
        {badge && (
          <span className="notifications-badge" aria-hidden="true">
            {badge}
          </span>
        )}
      </button>

      {open && (
        <div id={panelId} className="notifications-panel" role="region" aria-label="Lista de notificações">
          {list.isPending && <p className="hint">Carregando…</p>}
          {list.isError && <p className="form-error">Não foi possível carregar as notificações.</p>}
          {list.data && list.data.content.length === 0 && (
            <p className="hint">Nenhuma notificação por enquanto.</p>
          )}
          {list.data && list.data.content.length > 0 && (
            <ul className="notification-list">
              {list.data.content.map((item) => (
                <li key={item.id} className={item.read ? "notification is-read" : "notification"}>
                  <p className="notification-text">{describeNotification(item)}</p>
                  <p className="notification-meta">
                    <span>Tarefa {item.taskId.slice(0, 8)}</span>
                    <span>{formatCommentDate(item.createdAt)}</span>
                  </p>
                  {!item.read && (
                    <button
                      type="button"
                      className="ghost notification-read"
                      disabled={markRead.isPending}
                      onClick={() => markRead.mutate(item.id)}
                    >
                      Marcar como lida
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
