import { create } from "zustand";
import apiClient from "@/lib/api-client";
import { setAccessToken } from "@/lib/access-token";

export type UserRole =
  | "ROLE_ADMIN"
  | "ROLE_HR"
  | "ROLE_INTERVIEWER"
  | "ROLE_HIRING_MANAGER"
  | "ROLE_CANDIDATE";

export interface UserSession {
  id: string;
  email: string;
  firstName?: string;
  lastName?: string;
  fullName?: string;
  role: UserRole;
  departmentName?: string;
  requiresPasswordChange: boolean;
}

interface LoginResponse {
  accessToken: string;
  user: Record<string, unknown>;
}

const normalizeUser = (rawUser: Record<string, unknown>): UserSession => {
  const rawRole = String(rawUser.role ?? "").replace(/^ROLE_/, "");
  const roleMap: Record<string, UserRole> = {
    ADMIN: "ROLE_ADMIN",
    HR: "ROLE_HR",
    INTERVIEWER: "ROLE_INTERVIEWER",
    MANAGER: "ROLE_HIRING_MANAGER",
    HIRING_MANAGER: "ROLE_HIRING_MANAGER",
    CANDIDATE: "ROLE_CANDIDATE",
  };
  const role = roleMap[rawRole];
  if (!role) {
    throw new Error("The authenticated user has an unsupported role.");
  }

  return {
    id: String(rawUser.id ?? ""),
    email: String(rawUser.email ?? ""),
    firstName: typeof rawUser.firstName === "string" ? rawUser.firstName : undefined,
    lastName: typeof rawUser.lastName === "string" ? rawUser.lastName : undefined,
    fullName: typeof rawUser.fullName === "string" ? rawUser.fullName : undefined,
    role,
    departmentName: typeof rawUser.departmentName === "string" ? rawUser.departmentName : undefined,
    requiresPasswordChange:
      rawUser.mustChangePassword === true || rawUser.requiresPasswordChange === true,
  };
};

const roleDashboard: Record<UserRole, string> = {
  ROLE_ADMIN: "/admin/dashboard",
  ROLE_HR: "/hr/dashboard",
  ROLE_INTERVIEWER: "/interviewer/dashboard",
  ROLE_HIRING_MANAGER: "/manager/dashboard",
  ROLE_CANDIDATE: "/candidate/dashboard",
};

export const getRoleDashboard = (role: UserRole) => roleDashboard[role];

interface AuthState {
  user: UserSession | null;
  accessToken: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (user: Record<string, unknown>, token: string) => void;
  logout: () => Promise<void>;
  setPasswordChanged: () => void;
  initializeSession: () => Promise<void>;
}

let initialization: Promise<void> | null = null;

export const useAuthStore = create<AuthState>((set, get) => ({
  user: null,
  accessToken: null,
  isAuthenticated: false,
  isLoading: true,

  login: (rawUser, token) => {
    const user = normalizeUser(rawUser);
    setAccessToken(token);
    set({
      user,
      accessToken: token,
      isAuthenticated: true,
      isLoading: false,
    });
  },

  logout: async () => {
    try {
      await apiClient.post("/auth/logout");
    } catch (error) {
      console.error("Logout request failed; the refresh session may remain active until it expires.", error);
    } finally {
      setAccessToken(null);
      if (typeof window !== "undefined") {
        localStorage.removeItem("ims_access_token");
        localStorage.removeItem("ims_user_session");
      }
      set({
        user: null,
        accessToken: null,
        isAuthenticated: false,
        isLoading: false,
      });
    }
  },

  setPasswordChanged: () => {
    const currentUser = get().user;
    if (!currentUser) return;
    set({ user: { ...currentUser, requiresPasswordChange: false } });
  },

  initializeSession: () => {
    if (get().accessToken) {
      set({ isLoading: false });
      return Promise.resolve();
    }
    if (initialization) return initialization;

    initialization = (async () => {
      set({ isLoading: true });
      try {
        const response = await apiClient.post<unknown, { data: LoginResponse }>("/auth/refresh", {});
        const loginResponse = response.data;
        if (!loginResponse?.accessToken || !loginResponse.user) {
          throw new Error("The refresh response is incomplete.");
        }
        const user = normalizeUser(loginResponse.user);
        setAccessToken(loginResponse.accessToken);
        set({
          user,
          accessToken: loginResponse.accessToken,
          isAuthenticated: true,
        });
      } catch {
        setAccessToken(null);
        set({
          user: null,
          accessToken: null,
          isAuthenticated: false,
        });
      } finally {
        set({ isLoading: false });
        initialization = null;
      }
    })();

    return initialization;
  },
}));

