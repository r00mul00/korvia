import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { fetchMe, login as apiLogin, logout as apiLogout } from "../api/endpoints";
import { refreshSession } from "../api/client";
import { setAccessToken } from "../api/tokenStore";
import type { User } from "../api/types";

type AuthState =
  | { status: "loading" }
  | { status: "anonymous" }
  | { status: "authenticated"; user: User };

interface AuthContextValue {
  state: AuthState;
  signIn: (email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>({ status: "loading" });

  // Ao abrir a página, tenta recuperar a sessão pelo cookie de refresh.
  // Sem cookie válido, o usuário vai para a tela de login.
  useEffect(() => {
    let active = true;
    (async () => {
      const renewed = await refreshSession();
      if (!renewed) {
        if (active) setState({ status: "anonymous" });
        return;
      }
      const user = await fetchMe();
      if (active) setState({ status: "authenticated", user });
    })().catch(() => {
      if (active) setState({ status: "anonymous" });
    });
    return () => {
      active = false;
    };
  }, []);

  const signIn = useCallback(async (email: string, password: string) => {
    await apiLogin(email, password);
    const user = await fetchMe();
    setState({ status: "authenticated", user });
  }, []);

  const signOut = useCallback(async () => {
    try {
      await apiLogout();
    } finally {
      // Mesmo se a chamada falhar, o estado local sai da sessão.
      setAccessToken(null);
      setState({ status: "anonymous" });
    }
  }, []);

  const value = useMemo(() => ({ state, signIn, signOut }), [state, signIn, signOut]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth deve ser usado dentro de AuthProvider.");
  }
  return context;
}
