import { describe, expect, it } from "vitest";
import type { TaskComment } from "../api/types";
import { canDeleteComment, canEditComment, isValidCommentBody } from "./commentRules";

const comment: TaskComment = {
  id: "c1",
  taskId: "t1",
  authorId: "autor",
  authorName: "Ana",
  body: "Oi",
  edited: false,
  createdAt: "2026-12-20T10:00:00Z",
  editedAt: null,
};

describe("permissões de comentário na interface", () => {
  it("só o autor pode editar e excluir", () => {
    expect(canEditComment(comment, "autor", false)).toBe(true);
    expect(canDeleteComment(comment, "autor", false)).toBe(true);
    expect(canEditComment(comment, "outro", false)).toBe(false);
    expect(canDeleteComment(comment, "outro", false)).toBe(false);
  });

  it("em modo somente leitura (projeto ou tarefa arquivados), ninguém edita nem exclui", () => {
    expect(canEditComment(comment, "autor", true)).toBe(false);
    expect(canDeleteComment(comment, "autor", true)).toBe(false);
  });
});

describe("texto do comentário", () => {
  it("rejeita vazio e só espaços", () => {
    expect(isValidCommentBody("")).toBe(false);
    expect(isValidCommentBody("   \n  ")).toBe(false);
  });

  it("aceita texto com espaços nas bordas e até 2000 caracteres", () => {
    expect(isValidCommentBody("  ok  ")).toBe(true);
    expect(isValidCommentBody("a".repeat(2000))).toBe(true);
    expect(isValidCommentBody("a".repeat(2001))).toBe(false);
  });
});
