import { Link, Outlet, useNavigate } from "react-router";
import { useAuth } from "../auth/AuthContext";
import { NotificationsMenu } from "../notifications/NotificationsMenu";
import { Brand } from "./Brand";

export function AppLayout() {
  const { state, signOut } = useAuth();
  const navigate = useNavigate();

  async function handleSignOut() {
    await signOut();
    navigate("/login", { replace: true });
  }

  return (
    <div className="app">
      <header className="app-header">
        <Link to="/" className="brand-link">
          <Brand />
        </Link>
        <div className="app-user">
          <NotificationsMenu />
          {state.status === "authenticated" && <span>{state.user.fullName}</span>}
          <button type="button" className="ghost" onClick={handleSignOut}>
            Sair
          </button>
        </div>
      </header>
      <main className="app-main">
        <Outlet />
      </main>
    </div>
  );
}
