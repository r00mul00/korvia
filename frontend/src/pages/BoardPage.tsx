import { useRef, useState, type DragEvent } from "react";
import { useQueries, useQuery } from "@tanstack/react-query";
import { useParams } from "react-router";
import { getProject, listTasksByStatus } from "../api/endpoints";
import { ApiError } from "../api/client";
import type { Task, TaskStatus } from "../api/types";
import { canMove, COLUMNS } from "../kanban/board";
import { taskKeys } from "../kanban/queryKeys";
import { useMoveTask } from "../kanban/useMoveTask";
import { TaskCard } from "../kanban/TaskCard";
import { TaskCommentsPanel } from "../comments/TaskCommentsPanel";

export function BoardPage() {
  const { projectId = "" } = useParams();

  const project = useQuery({
    queryKey: ["project", projectId],
    queryFn: () => getProject(projectId),
    enabled: projectId !== "",
  });

  // Uma consulta por coluna, usando o filtro de status do backend.
  const columns = useQueries({
    queries: COLUMNS.map((column) => ({
      queryKey: taskKeys.column(projectId, column.status),
      queryFn: () => listTasksByStatus(projectId, column.status),
      enabled: projectId !== "",
    })),
  });

  const moveTask = useMoveTask(projectId);
  const [dropTarget, setDropTarget] = useState<TaskStatus | null>(null);
  // Durante o arrastar, o navegador não deixa ler dataTransfer no dragover.
  // Por isso a tarefa arrastada fica guardada aqui, desde o dragstart.
  const dragging = useRef<Task | null>(null);
  // Tarefa com o painel de comentários aberto (null = fechado).
  const [commentTask, setCommentTask] = useState<Task | null>(null);

  if (project.isError) {
    const message = project.error instanceof ApiError
      ? project.error.message
      : "Não foi possível carregar o projeto.";
    return <p role="alert" className="form-error">{message}</p>;
  }
  if (project.isPending) {
    return <p className="page-status">Carregando projeto…</p>;
  }

  const isArchived = project.data.status === "ARCHIVED";
  const moveError = moveTask.error instanceof ApiError ? moveTask.error.message : null;

  function move(task: Task, to: TaskStatus) {
    if (isArchived || task.status === to || !canMove(task.status, to)) return;
    if (moveError) moveTask.reset();
    moveTask.mutate({ taskId: task.id, from: task.status, to });
  }

  function acceptsDrop(task: Task | null, status: TaskStatus): boolean {
    return !isArchived && task !== null && task.status !== status && canMove(task.status, status);
  }

  function handleDragOver(event: DragEvent<HTMLElement>, status: TaskStatus) {
    if (acceptsDrop(dragging.current, status)) {
      event.preventDefault(); // sem isso o navegador não aceita o drop
      setDropTarget(status);
    }
  }

  function handleDrop(event: DragEvent<HTMLElement>, status: TaskStatus) {
    event.preventDefault();
    setDropTarget(null);
    // Captura a tarefa antes de limpar a referência: a validação precisa dela.
    const task = dragging.current;
    dragging.current = null;
    if (task && acceptsDrop(task, status)) move(task, status);
  }

  return (
    <section className="board-page">
      <header className="board-header">
        <h1>{project.data.name}</h1>
        {isArchived && <p className="badge">Projeto arquivado: somente leitura</p>}
      </header>

      {moveError && (
        <p role="alert" className="form-error board-error">
          {moveError}
        </p>
      )}
      <p aria-live="polite" className="sr-only">
        {moveTask.isPending ? "Movendo tarefa…" : ""}
      </p>

      <div className="board">
        {COLUMNS.map((column, index) => {
          const query = columns[index];
          const tasks = query.data?.content ?? [];
          return (
            <section
              key={column.status}
              className={`board-column column-${column.status.toLowerCase().replace("_", "-")}${dropTarget === column.status ? " is-drop-target" : ""}`}
              aria-labelledby={`col-${column.status}`}
              onDragOver={(event) => handleDragOver(event, column.status)}
              onDragLeave={() => setDropTarget((current) => (current === column.status ? null : current))}
              onDrop={(event) => handleDrop(event, column.status)}
            >
              <header className="column-header">
                <h2 id={`col-${column.status}`}>{column.label}</h2>
                <span className="count">{query.data?.totalElements ?? 0}</span>
              </header>

              {query.isPending && <p className="hint">Carregando…</p>}
              {query.isError && <p role="alert" className="form-error">Erro ao carregar esta coluna.</p>}
              {query.isSuccess && tasks.length === 0 && <p className="hint">Nenhuma tarefa.</p>}

              <div className="column-body">
                {tasks.map((task) => (
                  <TaskCard
                    key={task.id}
                    task={task}
                    disabled={isArchived || moveTask.isPending}
                    onDragStart={() => {
                      dragging.current = task;
                    }}
                    onDragEnd={() => {
                      dragging.current = null;
                      setDropTarget(null);
                    }}
                    onMove={(to) => move(task, to)}
                    onOpenComments={() => setCommentTask(task)}
                  />
                ))}
              </div>
            </section>
          );
        })}
      </div>

      {commentTask && (
        <TaskCommentsPanel
          task={commentTask}
          readOnly={isArchived || commentTask.archived}
          onClose={() => setCommentTask(null)}
        />
      )}
    </section>
  );
}
