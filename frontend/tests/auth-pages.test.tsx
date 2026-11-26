import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

const mocks = vi.hoisted(() => ({
  post: vi.fn(),
  replace: vi.fn(),
  push: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
  authUser: null as Record<string, unknown> | null,
}));

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: mocks.replace, push: mocks.push }),
}));

vi.mock("@/lib/api-client", () => ({
  default: { post: mocks.post },
}));

vi.mock("@/store/auth-store", () => ({
  useAuthStore: Object.assign(
    (selector: (state: Record<string, unknown>) => unknown) =>
      selector({ user: mocks.authUser, login: mocks.login, logout: mocks.logout }),
    { getState: () => ({ user: mocks.authUser }) }
  ),
  getRoleDashboard: (role: string) =>
    ({
      ROLE_ADMIN: "/admin/dashboard",
      ROLE_HR: "/hr/dashboard",
      ROLE_INTERVIEWER: "/interviewer/dashboard",
      ROLE_HIRING_MANAGER: "/manager/dashboard",
      ROLE_CANDIDATE: "/candidate/dashboard",
    })[role],
}));

import LoginPage from "@/app/login/page";
import SignupPage from "@/app/signup/page";
import ForgotPasswordPage from "@/app/forgot-password/page";
import ResetPasswordPage from "@/app/reset-password/page";
import ChangePasswordPage from "@/app/change-password/page";

const normalizedRole = (role: unknown) =>
  role === "MANAGER" ? "ROLE_HIRING_MANAGER" : `ROLE_${String(role)}`;

describe("authentication pages", () => {
  beforeEach(() => {
    mocks.post.mockReset();
    mocks.replace.mockReset();
    mocks.push.mockReset();
    mocks.login.mockReset();
    mocks.logout.mockReset();
    mocks.authUser = null;
    mocks.login.mockImplementation((rawUser: Record<string, unknown>) => {
      mocks.authUser = {
        ...rawUser,
        role: normalizedRole(rawUser.role),
        requiresPasswordChange: rawUser.mustChangePassword === true,
      };
    });
    mocks.logout.mockResolvedValue(undefined);
  });

  afterEach(() => {
    cleanup();
  });

  it("submits candidate signup without accepting a role from the form", async () => {
    const user = userEvent.setup();
    mocks.post.mockResolvedValue({ data: { id: 1 } });
    render(<SignupPage />);

    await user.type(screen.getByLabelText("Full name"), "Candidate Example");
    await user.type(screen.getByLabelText("Username"), "candidate.example");
    await user.type(screen.getByLabelText("Email address"), "candidate@example.test");
    await user.type(screen.getByLabelText("Password"), "CandidateSecret123!");
    await user.type(screen.getByLabelText("Confirm password"), "CandidateSecret123!");
    await user.click(screen.getByRole("checkbox"));
    await user.click(screen.getByRole("button", { name: /create candidate account/i }));

    await waitFor(() => expect(mocks.post).toHaveBeenCalledWith("/auth/signup", expect.objectContaining({
      username: "candidate.example",
      email: "candidate@example.test",
      termsAccepted: true,
    })));
    expect(mocks.post.mock.calls[0][1]).not.toHaveProperty("role");
    expect(await screen.findByText("Your candidate account was created. You can now sign in.")).toBeInTheDocument();
  });

  it("shows a generic success message after a forgot-password request", async () => {
    const user = userEvent.setup();
    mocks.post.mockResolvedValue({ data: undefined });
    render(<ForgotPasswordPage />);

    await user.type(screen.getByLabelText("Registered email"), "unknown@example.test");
    await user.click(screen.getByRole("button", { name: /send reset link/i }));

    expect(await screen.findByText("If an account exists for that email, password reset instructions will be sent.")).toBeInTheDocument();
  });

  it("sends the URL token with a reset-password request", async () => {
    const user = userEvent.setup();
    window.history.replaceState({}, "", "/reset-password?token=one-time-token");
    mocks.post.mockResolvedValue({ data: undefined });
    render(<ResetPasswordPage />);

    await user.type(await screen.findByLabelText("New password"), "NewSecurePassword123!");
    await user.type(screen.getByLabelText("Confirm new password"), "NewSecurePassword123!");
    await user.click(screen.getByRole("button", { name: /reset password/i }));

    await waitFor(() => expect(mocks.post).toHaveBeenCalledWith("/auth/reset-password", {
      token: "one-time-token",
      newPassword: "NewSecurePassword123!",
      confirmPassword: "NewSecurePassword123!",
    }));
    expect(await screen.findByText("Your password has been updated. Sign in with the new password.")).toBeInTheDocument();
  });

  it("routes first-login users to mandatory password change", async () => {
    const user = userEvent.setup();
    mocks.post.mockResolvedValue({
      data: {
        accessToken: "access-token",
        user: { id: 7, email: "hr@example.test", role: "HR", mustChangePassword: true },
      },
    });
    render(<LoginPage />);

    await user.type(screen.getByLabelText("Email address"), "hr@example.test");
    await user.type(screen.getByLabelText("Password"), "Temporary123!");
    await user.click(screen.getByRole("button", { name: /show password/i }));
    expect(screen.getByLabelText("Password")).toHaveAttribute("type", "text");
    await user.click(screen.getByRole("button", { name: /sign in/i }));

    await waitFor(() => expect(mocks.replace).toHaveBeenCalledWith("/change-password"));
  });

  it("submits an authenticated password change and routes to the user's dashboard", async () => {
    const user = userEvent.setup();
    mocks.authUser = {
      id: "7",
      email: "hr@example.test",
      role: "ROLE_HR",
      requiresPasswordChange: true,
    };
    mocks.post.mockResolvedValue({
      data: {
        accessToken: "new-access-token",
        user: { id: 7, email: "hr@example.test", role: "HR", mustChangePassword: false },
      },
    });
    render(<ChangePasswordPage />);

    await user.type(screen.getByLabelText("Current password"), "Temporary123!");
    await user.type(screen.getByLabelText("New password"), "NewSecurePassword123!");
    await user.type(screen.getByLabelText("Confirm new password"), "NewSecurePassword123!");
    await user.click(screen.getByRole("button", { name: /update password/i }));

    await waitFor(() => expect(mocks.post).toHaveBeenCalledWith("/auth/change-password", {
      currentPassword: "Temporary123!",
      newPassword: "NewSecurePassword123!",
      confirmPassword: "NewSecurePassword123!",
    }));
    await waitFor(() => expect(mocks.replace).toHaveBeenCalledWith("/hr/dashboard"));
  });
});
