import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { useAuth } from "../auth/AuthContext";
import { ApiError } from "../api/client";
import { Brand } from "../components/Brand";

export function LoginPage() {
  const { signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? "/";

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await signIn(email, password);
      navigate(from, { replace: true });
    } catch (err) {
      // 401 do login: o backend responde a mesma mensagem para e-mail inexistente e senha errada.
      setError(err instanceof ApiError ? err.message : "Não foi possível entrar. Tente novamente.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <Brand />
        <h1>Entrar</h1>
        <form onSubmit={handleSubmit} noValidate>
          <label>
            E-mail
            <input type="email" autoComplete="email" value={email} required
              onChange={(event) => setEmail(event.target.value)} />
          </label>
          <label>
            Senha
            <input type="password" autoComplete="current-password" value={password} required
              onChange={(event) => setPassword(event.target.value)} />
          </label>
          {error && <p role="alert" className="form-error">{error}</p>}
          <button type="submit" disabled={submitting}>
            {submitting ? "Entrando…" : "Entrar"}
          </button>
        </form>
        <p className="auth-switch">
          Não tem conta? <Link to="/cadastro">Criar conta</Link>
        </p>
      </section>
    </main>
  );
}
