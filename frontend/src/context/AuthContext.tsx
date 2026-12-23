
import {
  createContext,
  useContext,
  useEffect,
  useState,
} from "react";
import type { ReactNode } from "react";

export type UserRole =
  | "TENANT"
  | "LANDLORD"
  | "BROKER"
  | "ADMIN";

export type VerificationStatus =
  | "UNVERIFIED"
  | "BASIC_VERIFIED"
  | "DOCUMENT_VERIFIED"
  | "FULLY_VERIFIED"
  | "REJECTED"
  // Temporary compatibility for existing development screens.
  | "OTP_VERIFIED"
  | "PENDING";

export interface User {
  id?: string | number;
  name?: string;
  email?: string;
  phone?: string;
  role?: UserRole;
  verificationStatus?: VerificationStatus;
}

interface AuthContextType {
  user: User | null;
  token: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;

  login: (
    token: string,
    user?: User,
    refreshToken?: string
  ) => void;

  loginForDevelopment: (
    user: User
  ) => void;

  updateUser: (
    updates: Partial<User>
  ) => void;

  logout: () => void;
}

const AuthContext =
  createContext<AuthContextType | undefined>(
    undefined
  );

interface AuthProviderProps {
  children: ReactNode;
}

const TOKEN_KEY = "token";
const REFRESH_TOKEN_KEY = "refreshToken";
const USER_KEY = "user";

export function AuthProvider({
  children,
}: AuthProviderProps) {
  const [token, setToken] =
    useState<string | null>(() =>
      localStorage.getItem(TOKEN_KEY)
    );

  const [refreshToken, setRefreshToken] =
    useState<string | null>(() =>
      localStorage.getItem(REFRESH_TOKEN_KEY)
    );

  const [user, setUser] =
    useState<User | null>(() => {
      const storedUser =
        localStorage.getItem(USER_KEY);

      if (!storedUser) {
        return null;
      }

      try {
        return JSON.parse(storedUser) as User;
      } catch {
        localStorage.removeItem(USER_KEY);
        return null;
      }
    });

  const isAuthenticated = Boolean(token);

  // Persist access token.
  useEffect(() => {
    if (token) {
      localStorage.setItem(TOKEN_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_KEY);
    }
  }, [token]);

  // Persist refresh token.
  useEffect(() => {
    if (refreshToken) {
      localStorage.setItem(
        REFRESH_TOKEN_KEY,
        refreshToken
      );
    } else {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    }
  }, [refreshToken]);

  // Persist user profile.
  useEffect(() => {
    if (user) {
      localStorage.setItem(
        USER_KEY,
        JSON.stringify(user)
      );
    } else {
      localStorage.removeItem(USER_KEY);
    }
  }, [user]);

  // Real backend authentication.
  const login = (
    newToken: string,
    newUser?: User,
    newRefreshToken?: string
  ) => {
    setToken(newToken);
    setUser(newUser ?? null);
    setRefreshToken(newRefreshToken ?? null);
  };

  // Development-only authentication.
  const loginForDevelopment = (
    developmentUser: User
  ) => {
    const developmentToken =
      `dev-token-${Date.now()}`;

    setToken(developmentToken);
    setUser(developmentUser);
    setRefreshToken(null);
  };

  // Update authenticated user profile.
  const updateUser = (
    updates: Partial<User>
  ) => {
    setUser((currentUser) => {
      if (!currentUser) {
        return null;
      }

      return {
        ...currentUser,
        ...updates,
      };
    });
  };

  // Clear the complete authentication session.
  const logout = () => {
    setToken(null);
    setUser(null);
    setRefreshToken(null);

    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        refreshToken,
        isAuthenticated,
        login,
        loginForDevelopment,
        updateUser,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextType {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error(
      "useAuth must be used inside AuthProvider"
    );
  }

  return context;
}
