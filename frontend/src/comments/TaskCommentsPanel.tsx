import { useEffect, useRef, useState, type FormEvent, type MouseEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createComment, deleteComment, editComment, listComments } from "../api/endpoints";
import { ApiError } from "../api/client";
import type { Task, TaskComment } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { canDeleteComment, canEditComment, formatCommentDate, isValidCommentBody } from "./commentRules";

/** Chave do React Query dos comentários de uma tarefa. */
export const commentKeys = {
  task: (taskId: string) => ["comments", taskId] as const,
};

interface TaskCommentsPanelProps {
  task: Task;
  /** Projeto ou tarefa arquivados: a leitura continua, mas nada pode ser criado, editado ou excluído. */
  readOnly: boolean;
  onClose: () => void;
}

function messageOf(error: unknown): string {
  return error instanceof ApiError ? error.message : "Não foi possível concluir a operação.";
}

/** Painel modal com os comentários de uma tarefa. */
export function TaskCommentsPanel({ task, readOnly, onClose }: TaskCommentsPanelProps) {
  const { state } = useAuth();
  const currentUserId = state.status === "authenticated" ? state.user.id : "";
  const queryClient = useQueryClient();
  const headingRef = useRef<HTMLHeadingElement>(null);

  const [draft, setDraft] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editDraft, setEditDraft] = useState("");
  const [confirmingDeleteId, setConfirmingDeleteId] = useState<string | null>(null);

  const comments = useQuery({
    queryKey: commentKeys.task(task.id),
    queryFn: () => listComments(task.id),
  });

  // Ao abrir, o foco vai para o título do painel (uma vez, sem roubar o foco depois).
  useEffect(() => {
    headingRef.current?.focus();
  }, []);

  // Esc fecha o painel.
  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") onClose();
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [onClose]);

  function refresh() {
    return queryClient.invalidateQueries({ queryKey: commentKeys.task(task.id) });
  }

  const create = useMutation({
    mutationFn: (body: string) => createComment(task.id, body),
    onSuccess: () => {
      setDraft("");
      void refresh();
    },
  });

  const edit = useMutation({
    mutationFn: ({ commentId, body }: { commentId: string; body: string }) => editComment(commentId, body),
    onSuccess: () => {
      setEditingId(null);
      void refresh();
    },
  });

  const remove = useMutation({
    mutationFn: (commentId: string) => deleteComment(commentId),
    onSuccess: () => {
      setConfirmingDeleteId(null);
      void refresh();
    },
  });

  const items = comments.data?.content ?? [];
  const canWrite = !readOnly;

  function submitNew(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canWrite || create.isPending || !isValidCommentBody(draft)) return;
    create.mutate(draft);
  }

  function submitEdit(event: FormEvent<HTMLFormElement>, commentId: string) {
    event.preventDefault();
    if (edit.isPending || !isValidCommentBody(editDraft)) return;
    edit.mutate({ commentId, body: editDraft });
  }

  function startEdit(comment: TaskComment) {
    edit.reset();
    setConfirmingDeleteId(null);
    setEditingId(comment.id);
    setEditDraft(comment.body);
  }

  // Clique no fundo escuro fecha o painel; cliques dentro do painel não.
  function handleBackdropClick(event: MouseEvent<HTMLDivElement>) {
    if (event.target === event.currentTarget) onClose();
  }

  return (
    <div className="comments-backdrop" onClick={handleBackdropClick}>
      <aside role="dialog" aria-modal="true" aria-labelledby="comments-title" className="comments-panel">
        <header className="comments-header">
          <h2 id="comments-title" ref={headingRef} tabIndex={-1}>
            Comentários: {task.title}
          </h2>
          <button type="button" className="ghost" onClick={onClose}>
            Fechar
          </button>
        </header>

        {readOnly && <p className="badge">Somente leitura: o projeto ou a tarefa está arquivado.</p>}

        {comments.isPending && <p className="hint">Carregando comentários…</p>}
        {comments.isError && (
          <p role="alert" className="form-error">
            {messageOf(comments.error)}
          </p>
        )}
        {comments.isSuccess && items.length === 0 && <p className="hint">Nenhum comentário ainda.</p>}

        <ul className="comment-list">
          {items.map((comment) => {
            const isEditing = editingId === comment.id;
            const isConfirming = confirmingDeleteId === comment.id;
            const editable = canEditComment(comment, currentUserId, readOnly);
            const deletable = canDeleteComment(comment, currentUserId, readOnly);

            return (
              <li key={comment.id} className="comment">
                <p className="comment-meta">
                  <strong>{comment.authorName}</strong>{" "}
                  <time dateTime={comment.createdAt}>{formatCommentDate(comment.createdAt)}</time>
                  {comment.edited && <span className="badge">editado</span>}
                </p>

                {isEditing ? (
                  <form onSubmit={(event) => submitEdit(event, comment.id)} className="comment-form">
                    <label>
                      <span className="sr-only">Editar comentário</span>
                      <textarea
                        value={editDraft}
                        maxLength={2000}
                        rows={3}
                        onChange={(event) => setEditDraft(event.target.value)}
                      />
                    </label>
                    {edit.isError && (
                      <p role="alert" className="form-error">
                        {messageOf(edit.error)}
                      </p>
                    )}
                    <div className="comment-actions">
                      <button type="submit" disabled={edit.isPending || !isValidCommentBody(editDraft)}>
                        {edit.isPending ? "Salvando…" : "Salvar"}
                      </button>
                      <button type="button" className="ghost" onClick={() => setEditingId(null)}>
                        Cancelar
                      </button>
                    </div>
                  </form>
                ) : (
                  // Texto simples: React escapa o conteúdo, sem HTML nem Markdown.
                  <p className="comment-body">{comment.body}</p>
                )}

                {!isEditing && (editable || deletable) && (
                  <div className="comment-actions">
                    {editable && (
                      <button type="button" className="ghost" onClick={() => startEdit(comment)}>
                        Editar
                      </button>
                    )}
                    {deletable && !isConfirming && (
                      <button
                        type="button"
                        className="ghost"
                        onClick={() => {
                          remove.reset();
                          setConfirmingDeleteId(comment.id);
                        }}
                      >
                        Excluir
                      </button>
                    )}
                    {deletable && isConfirming && (
                      <>
                        <span className="hint">Excluir este comentário?</span>
                        <button
                          type="button"
                          className="danger"
                          disabled={remove.isPending}
                          onClick={() => remove.mutate(comment.id)}
                        >
                          {remove.isPending ? "Excluindo…" : "Confirmar exclusão"}
                        </button>
                        <button type="button" className="ghost" onClick={() => setConfirmingDeleteId(null)}>
                          Cancelar
                        </button>
                      </>
                    )}
                  </div>
                )}
              </li>
            );
          })}
        </ul>
        {remove.isError && (
          <p role="alert" className="form-error">
            {messageOf(remove.error)}
          </p>
        )}

        {canWrite && (
          <form className="comment-form comment-new" onSubmit={submitNew}>
            <label>
              <span>Novo comentário</span>
              <textarea
                value={draft}
                maxLength={2000}
                rows={3}
                onChange={(event) => setDraft(event.target.value)}
              />
            </label>
            {create.isError && (
              <p role="alert" className="form-error">
                {messageOf(create.error)}
              </p>
            )}
            <div className="comment-actions">
              <button type="submit" disabled={create.isPending || !isValidCommentBody(draft)}>
                {create.isPending ? "Enviando…" : "Comentar"}
              </button>
            </div>
          </form>
        )}
      </aside>
    </div>
  );
}
