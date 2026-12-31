package com.korvia.backend.comment;

public class CommentNotFoundException extends RuntimeException {

    public CommentNotFoundException() {
        super("Comentário não encontrado.");
    }
}
