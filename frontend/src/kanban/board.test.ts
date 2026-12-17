import { describe, expect, it } from "vitest";
import { allowedTargets, canMove, COLUMNS, STATUS_LABEL } from "./board";
import type { TaskStatus } from "../api/types";

describe("regras de movimentação do Kanban (espelho do backend)", () => {
  it.each<[TaskStatus, TaskStatus]>([
    ["BACKLOG", "TODO"],
    ["TODO", "BACKLOG"],
    ["TODO", "IN_PROGRESS"],
    ["IN_PROGRESS", "TODO"],
    ["IN_PROGRESS", "IN_REVIEW"],
    ["IN_REVIEW", "IN_PROGRESS"],
    ["IN_REVIEW", "DONE"],
    ["DONE", "IN_REVIEW"],
  ])("permite %s -> %s", (from, to) => {
    expect(canMove(from, to)).toBe(true);
  });

  it.each<[TaskStatus, TaskStatus]>([
    ["BACKLOG", "DONE"],
    ["TODO", "DONE"],
    ["IN_PROGRESS", "DONE"],
    ["DONE", "TODO"],
  ])("bloqueia %s -> %s", (from, to) => {
    expect(canMove(from, to)).toBe(false);
  });

  it("mover para a mesma coluna não é um destino", () => {
    expect(canMove("TODO", "TODO")).toBe(true);
    expect(allowedTargets("TODO")).not.toContain("TODO");
  });

  it("colunas seguem a ordem do fluxo e têm rótulo", () => {
    expect(COLUMNS.map((column) => column.status)).toEqual([
      "BACKLOG",
      "TODO",
      "IN_PROGRESS",
      "IN_REVIEW",
      "DONE",
    ]);
    expect(STATUS_LABEL.IN_REVIEW).toBe("Em revisão");
  });
});
