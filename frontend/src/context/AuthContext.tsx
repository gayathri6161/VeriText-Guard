import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode
} from "react";
import { registerUnauthorizedHandler } from "../services/apiClient";
import { fetchCurrentUser, logoutUser } from "../services/authService";
import type { UserProfile } from "../types/auth";

interface AuthContextValue {
  user: UserProfile | null;
  loading: boolean;
  sessionExpired: boolean;
  setUser: (user: UserProfile | null) => void;
  clearSessionExpired: () => void;
  refreshUser: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [sessionExpired, setSessionExpired] = useState<boolean>(false);
  const bootstrapStartedRef = useRef<boolean>(false);
  const mountedRef = useRef<boolean>(true);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  const setUser = useCallback((nextUser: UserProfile | null) => {
    if (!mountedRef.current) {
      return;
    }
    setUserState(nextUser);
    if (nextUser) {
      setSessionExpired(false);
    }
  }, []);

  const clearSessionExpired = useCallback(() => {
    if (mountedRef.current) {
      setSessionExpired(false);
    }
  }, []);

  const refreshUser = useCallback(async () => {
    if (mountedRef.current) {
      setLoading(true);
    }
    try {
      const profile = await fetchCurrentUser();
      if (mountedRef.current) {
        setUserState(profile);
        setSessionExpired(false);
      }
    } catch {
      if (mountedRef.current) {
        setUserState(null);
      }
    } finally {
      if (mountedRef.current) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (bootstrapStartedRef.current) {
      return;
    }
    bootstrapStartedRef.current = true;
    void refreshUser();
  }, [refreshUser]);

  useEffect(() => {
    registerUnauthorizedHandler(() => {
      if (mountedRef.current) {
        setUserState(null);
        setSessionExpired(true);
      }
    });
    return () => {
      registerUnauthorizedHandler(null);
    };
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutUser();
    } finally {
      if (mountedRef.current) {
        setUserState(null);
        setSessionExpired(false);
      }
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        sessionExpired,
        setUser,
        clearSessionExpired,
        refreshUser,
        logout
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
