import { describe, expect, it } from "vitest";
import type { Notification } from "../api/types";
import { describeNotification, formatUnreadBadge } from "./notificationRules";

const base: Notification = {
  id: "n1",
  type: "TASK_ASSIGNED",
  taskId: "t1",
  actorId: "a1",
  actorName: "Ana",
  read: false,
  createdAt: "2026-12-30T10:00:00Z",
  readAt: null,
};

describe("describeNotification", () => {
  it("cita quem atribuiu", () => {
    expect(describeNotification(base)).toBe("Ana atribuiu uma tarefa a você");
  });

  it("não cita ninguém quando não há autor (alerta de prazo)", () => {
    const due: Notification = { ...base, type: "DUE_SOON", actorId: null, actorName: null };
    expect(describeNotification(due)).toBe("Uma tarefa sua vence em até 1 dia");
  });

  it("atribuição automática sem autor usa frase neutra", () => {
    const orphan: Notification = { ...base, actorId: null, actorName: null };
    expect(describeNotification(orphan)).toBe("Uma tarefa foi atribuída a você");
  });

  it("comentário cita o autor", () => {
    expect(describeNotification({ ...base, type: "COMMENT_ADDED" })).toBe("Ana comentou em uma tarefa em que você está envolvido");
  });
});

describe("formatUnreadBadge", () => {
  it("esconde quando não há não lidas", () => {
    expect(formatUnreadBadge(0)).toBeNull();
  });

  it("mostra o número até nove e 9+ acima disso", () => {
    expect(formatUnreadBadge(3)).toBe("3");
    expect(formatUnreadBadge(9)).toBe("9");
    expect(formatUnreadBadge(10)).toBe("9+");
  });
});
