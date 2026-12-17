import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { register } from "../api/endpoints";
import { ApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { Brand } from "../components/Brand";

export function RegisterPage() {
  const navigate = useNavigate();
  const { signIn } = useAuth();
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await register(email, password, fullName);
      // Após o cadastro, entra pelo contexto (não direto na API), para o estado da sessão ficar certo.
      await signIn(email, password);
      navigate("/", { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível criar a conta.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <Brand />
        <h1>Criar conta</h1>
        <form onSubmit={handleSubmit} noValidate>
          <label>
            Nome completo
            <input value={fullName} required maxLength={120} autoComplete="name"
              onChange={(event) => setFullName(event.target.value)} />
          </label>
          <label>
            E-mail
            <input type="email" value={email} required autoComplete="email"
              onChange={(event) => setEmail(event.target.value)} />
          </label>
          <label>
            Senha <span className="hint">(entre 8 e 72 caracteres)</span>
            <input type="password" value={password} required minLength={8} maxLength={72}
              autoComplete="new-password" onChange={(event) => setPassword(event.target.value)} />
          </label>
          {error && <p role="alert" className="form-error">{error}</p>}
          <button type="submit" disabled={submitting}>
            {submitting ? "Criando…" : "Criar conta"}
          </button>
        </form>
        <p className="auth-switch">
          Já tem conta? <Link to="/login">Entrar</Link>
        </p>
      </section>
    </main>
  );
}
