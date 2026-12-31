package com.korvia.backend.project;

public class ProjectNotFoundException extends RuntimeException {

    public ProjectNotFoundException() {
        super("Projeto não encontrado.");
    }
}
