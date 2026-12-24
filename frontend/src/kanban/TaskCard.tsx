import type { DragEvent } from "react";
import { allowedTargets, STATUS_LABEL } from "./board";
import type { Task, TaskPriority, TaskStatus } from "../api/types";

const PRIORITY_LABEL: Record<TaskPriority, string> = {
  LOW: "Baixa",
  MEDIUM: "Média",
  HIGH: "Alta",
  CRITICAL: "Crítica",
};

interface TaskCardProps {
  task: Task;
  onMove: (to: TaskStatus) => void;
  onOpenComments: () => void;
  onDragStart: () => void;
  onDragEnd: () => void;
  disabled: boolean;
}

export function TaskCard({ task, onMove, onOpenComments, onDragStart, onDragEnd, disabled }: TaskCardProps) {
  const targets = allowedTargets(task.status);

  function handleDragStart(event: DragEvent<HTMLElement>) {
    // O Firefox só inicia o arrastar se houver algum dado no dataTransfer.
    event.dataTransfer.setData("text/plain", task.id);
    event.dataTransfer.effectAllowed = "move";
    onDragStart();
  }

  return (
    <article
      className={`task-card priority-${task.priority.toLowerCase()}`}
      draggable={!disabled}
      onDragStart={handleDragStart}
      onDragEnd={onDragEnd}
      aria-label={task.title}
    >
      <h3 className="task-title">{task.title}</h3>
      <div className="task-meta">
        <span className="badge">{PRIORITY_LABEL[task.priority]}</span>
        {task.dueDate && (
          <span className={task.overdue ? "due overdue" : "due"}>
            Prazo {formatDate(task.dueDate)}
            {task.overdue && <span className="sr-visible"> (atrasada)</span>}
          </span>
        )}
      </div>
      {task.assigneeName && <p className="task-assignee">{task.assigneeName}</p>}

      {/* Alternativa ao arrastar: o mesmo movimento pelo teclado e por leitores de tela. */}
      <label className="task-move">
        <span className="sr-only">Mover "{task.title}" para</span>
        <select
          value=""
          disabled={disabled || targets.length === 0}
          onChange={(event) => {
            if (event.target.value) onMove(event.target.value as TaskStatus);
          }}
        >
          <option value="">Mover para…</option>
          {targets.map((status) => (
            <option key={status} value={status}>
              {STATUS_LABEL[status]}
            </option>
          ))}
        </select>
      </label>

      <button type="button" className="ghost task-comments-button" onClick={onOpenComments}>
        Comentários
      </button>
    </article>
  );
}

function formatDate(isoDate: string): string {
  const [year, month, day] = isoDate.split("-");
  return `${day}/${month}/${year}`;
}
