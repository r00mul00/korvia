import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { listProjects } from "../api/endpoints";
import { ApiError } from "../api/client";

export function ProjectsPage() {
  const projects = useQuery({ queryKey: ["projects"], queryFn: listProjects });

  if (projects.isPending) {
    return <p className="page-status">Carregando projetos…</p>;
  }
  if (projects.isError) {
    const message = projects.error instanceof ApiError ? projects.error.message : "Erro ao carregar projetos.";
    return <p role="alert" className="form-error">{message}</p>;
  }

  const items = projects.data.content;
  return (
    <section>
      <h1>Projetos</h1>
      {items.length === 0 ? (
        <p className="page-status">Você ainda não participa de nenhum projeto.</p>
      ) : (
        <ul className="project-list">
          {items.map((project) => (
            <li key={project.id}>
              <Link to={`/projetos/${project.id}`} className="project-card">
                <strong>{project.name}</strong>
                {project.description && <span>{project.description}</span>}
                <span className="hint">Responsável: {project.ownerName}</span>
                {project.status === "ARCHIVED" && <span className="badge">Arquivado</span>}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
