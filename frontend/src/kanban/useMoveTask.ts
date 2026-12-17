import { useMutation, useQueryClient, type QueryClient } from "@tanstack/react-query";
import { changeTaskStatus } from "../api/endpoints";
import type { Page, Task, TaskStatus } from "../api/types";
import { COLUMNS } from "./board";
import { taskKeys } from "./queryKeys";

type Snapshot = Array<[TaskStatus, Page<Task> | undefined]>;

/** Remove a tarefa da coluna de origem e a coloca no topo da coluna de destino, só na tela. */
function applyOptimisticMove(queryClient: QueryClient, projectId: string, taskId: string, to: TaskStatus): Snapshot {
  const snapshot: Snapshot = COLUMNS.map((column) => [
    column.status,
    queryClient.getQueryData<Page<Task>>(taskKeys.column(projectId, column.status)),
  ]);

  const moving = snapshot
    .flatMap(([, page]) => page?.content ?? [])
    .find((task) => task.id === taskId);
  if (!moving) return snapshot;

  for (const [status, page] of snapshot) {
    if (!page) continue;
    const wasThere = page.content.some((task) => task.id === taskId);
    if (status === moving.status && wasThere) {
      queryClient.setQueryData<Page<Task>>(taskKeys.column(projectId, status), {
        ...page,
        content: page.content.filter((task) => task.id !== taskId),
        totalElements: page.totalElements - 1,
      });
    }
    if (status === to) {
      queryClient.setQueryData<Page<Task>>(taskKeys.column(projectId, status), {
        ...page,
        content: [{ ...moving, status: to }, ...page.content.filter((task) => task.id !== taskId)],
        totalElements: page.totalElements + (wasThere ? 0 : 1),
      });
    }
  }
  return snapshot;
}

/**
 * Move uma tarefa entre colunas.
 * A tela muda na hora (otimista). Se o backend recusar, a tela volta ao estado anterior
 * e o erro (mensagem do servidor) fica disponível em mutation.error.
 * Ao final, as colunas são recarregadas para refletir o estado real do servidor.
 */
export function useMoveTask(projectId: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ taskId, to }: { taskId: string; from: TaskStatus; to: TaskStatus }) =>
      changeTaskStatus(taskId, to),

    onMutate: async ({ taskId, to }) => {
      await queryClient.cancelQueries({ queryKey: taskKeys.project(projectId) });
      return { snapshot: applyOptimisticMove(queryClient, projectId, taskId, to) };
    },

    onError: (_error, _variables, context) => {
      context?.snapshot.forEach(([status, page]) => {
        queryClient.setQueryData(taskKeys.column(projectId, status), page);
      });
    },

    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: taskKeys.project(projectId) });
    },
  });
}
