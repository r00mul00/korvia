package com.korvia.backend.project;

/**
 * Projeto inexistente OU sem acesso para o usuário. Mesma resposta nos dois casos (404),
 * para não revelar a existência de projetos a quem não é membro.
 */
public class ProjectNotFoundException extends RuntimeException {

    public ProjectNotFoundException() {
        super("Projeto não encontrado.");
    }
}
