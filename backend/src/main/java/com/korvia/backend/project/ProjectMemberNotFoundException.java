package com.korvia.backend.project;

public class ProjectMemberNotFoundException extends RuntimeException {

    public ProjectMemberNotFoundException() {
        super("Este usuário não é membro do projeto.");
    }
}
