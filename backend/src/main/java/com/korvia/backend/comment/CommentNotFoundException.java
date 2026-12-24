package com.korvia.backend.comment;

/** Comentário inexistente OU de tarefa à qual o usuário não tem acesso. Ambos respondem 404. */
public class CommentNotFoundException extends RuntimeException {

    public CommentNotFoundException() {
        super("Comentário não encontrado.");
    }
}
