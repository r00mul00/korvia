package com.korvia.backend.task;

/** Tarefa inexistente OU de um projeto ao qual o usuário não tem acesso. Ambos respondem 404. */
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException() {
        super("Tarefa não encontrada.");
    }
}
