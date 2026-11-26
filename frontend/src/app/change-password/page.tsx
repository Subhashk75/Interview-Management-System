"use client";

import React, { useState } from "react";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import * as z from "zod";
import { ShieldCheck } from "lucide-react";
import apiClient from "@/lib/api-client";
import { getRoleDashboard, useAuthStore } from "@/store/auth-store";
import AuthShell from "@/components/auth/AuthShell";
import PasswordField from "@/components/auth/PasswordField";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";

const passwordPattern = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d]).{12,64}$/;
const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "Enter your current password"),
    newPassword: z.string().regex(passwordPattern, "Use 12+ characters with uppercase, lowercase, a number, and a symbol"),
    confirmPassword: z.string().min(1, "Confirm your new password"),
  })
  .refine((value) => value.newPassword === value.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords do not match",
  })
  .refine((value) => value.newPassword !== value.currentPassword, {
    path: ["newPassword"],
    message: "Choose a password different from your current password",
  });

type ChangeValues = z.infer<typeof changePasswordSchema>;

export default function ChangePasswordPage() {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const login = useAuthStore((state) => state.login);
  const logout = useAuthStore((state) => state.logout);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ChangeValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: "", newPassword: "", confirmPassword: "" },
  });

  const onSubmit = async (values: ChangeValues) => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const response: any = await apiClient.post("/auth/change-password", values);
      const authenticated = response.data;
      login(authenticated.user, authenticated.accessToken);
      const updatedUser = useAuthStore.getState().user;
      if (updatedUser) router.replace(getRoleDashboard(updatedUser.role));
    } catch (error: any) {
      setErrorMessage(typeof error?.message === "string" ? error.message : "Could not update your password. Check your current password and try again.");
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthShell
      eyebrow="Protect your account"
      title="One quick security step before you enter your workspace."
      description="Your account was created with a temporary password. Set a private password to finish signing in."
    >
      <Card className="border-slate-200 shadow-xl dark:border-slate-800">
        <CardHeader>
          <div className="mb-1 flex h-10 w-10 items-center justify-center rounded-xl bg-amber-100 text-amber-700 dark:bg-amber-950/50 dark:text-amber-300">
            <ShieldCheck className="h-5 w-5" />
          </div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-600">Required action</p>
          <CardTitle className="text-2xl">Change your password</CardTitle>
          <CardDescription>
            {user?.email ? `Signed in as ${user.email}. ` : ""}
            Choose a strong password you have not used before.
          </CardDescription>
        </CardHeader>
        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <CardContent className="space-y-4">
            {errorMessage && (
              <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/40 dark:text-rose-300">
                {errorMessage}
              </div>
            )}
            <div className="space-y-2">
              <label htmlFor="currentPassword" className="text-sm font-medium">Current password</label>
              <PasswordField id="currentPassword" autoComplete="current-password" {...register("currentPassword")} aria-invalid={Boolean(errors.currentPassword)} />
              {errors.currentPassword && <p className="text-xs text-rose-600">{errors.currentPassword.message}</p>}
            </div>
            <div className="space-y-2">
              <label htmlFor="newPassword" className="text-sm font-medium">New password</label>
              <PasswordField id="newPassword" autoComplete="new-password" {...register("newPassword")} aria-invalid={Boolean(errors.newPassword)} />
              {errors.newPassword && <p className="text-xs text-rose-600">{errors.newPassword.message}</p>}
            </div>
            <div className="space-y-2">
              <label htmlFor="confirmPassword" className="text-sm font-medium">Confirm new password</label>
              <PasswordField id="confirmPassword" autoComplete="new-password" {...register("confirmPassword")} aria-invalid={Boolean(errors.confirmPassword)} />
              {errors.confirmPassword && <p className="text-xs text-rose-600">{errors.confirmPassword.message}</p>}
            </div>
            <p className="text-xs leading-5 text-slate-500">
              Use at least 12 characters with uppercase and lowercase letters, a number, and a symbol.
            </p>
          </CardContent>
          <CardFooter className="flex flex-col gap-3">
            <Button type="submit" className="h-11 w-full" disabled={isLoading}>
              {isLoading ? "Updating password..." : "Update password"}
            </Button>
            <Button type="button" variant="ghost" onClick={async () => { await logout(); router.replace("/login"); }}>
              Sign out
            </Button>
          </CardFooter>
        </form>
      </Card>
    </AuthShell>
  );
}
