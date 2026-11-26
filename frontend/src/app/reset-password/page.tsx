"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import * as z from "zod";
import { ArrowLeft, CheckCircle2 } from "lucide-react";
import apiClient from "@/lib/api-client";
import AuthShell from "@/components/auth/AuthShell";
import PasswordField from "@/components/auth/PasswordField";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";

const passwordPattern = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d]).{12,64}$/;
const resetSchema = z
  .object({
    newPassword: z.string().regex(passwordPattern, "Use 12+ characters with uppercase, lowercase, a number, and a symbol"),
    confirmPassword: z.string().min(1, "Confirm your new password"),
  })
  .refine((value) => value.newPassword === value.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords do not match",
  });

type ResetValues = z.infer<typeof resetSchema>;

export default function ResetPasswordPage() {
  const [token, setToken] = useState("");
  const [success, setSuccess] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ResetValues>({
    resolver: zodResolver(resetSchema),
    defaultValues: { newPassword: "", confirmPassword: "" },
  });

  useEffect(() => {
    setToken(new URLSearchParams(window.location.search).get("token") ?? "");
  }, []);

  const onSubmit = async (values: ResetValues) => {
    if (!token) {
      setErrorMessage("This reset link is missing its token. Request a new link.");
      return;
    }
    setIsLoading(true);
    setErrorMessage(null);
    try {
      await apiClient.post("/auth/reset-password", { ...values, token });
      setSuccess(true);
    } catch (error: any) {
      setErrorMessage(typeof error?.message === "string" ? error.message : "This reset link is invalid or expired. Request a new link.");
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthShell
      eyebrow="Secure account recovery"
      title="Choose a new password and continue with confidence."
      description="Reset links are one-time use and expire after 15 minutes. If this link has expired, request a fresh one."
    >
      <Card className="border-slate-200 shadow-xl dark:border-slate-800">
        <CardHeader>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-600">New credentials</p>
          <CardTitle className="text-2xl">Reset password</CardTitle>
          <CardDescription>Create a strong password that you have not used before.</CardDescription>
        </CardHeader>
        {success ? (
          <CardContent className="space-y-4 pb-6">
            <div role="status" className="flex items-start gap-3 rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-200">
              <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" />
              <p>Your password has been updated. Sign in with the new password.</p>
            </div>
            <Link href="/login" className="inline-flex items-center gap-2 text-sm font-semibold text-blue-600 hover:underline">
              Continue to sign in
            </Link>
          </CardContent>
        ) : (
          <form onSubmit={handleSubmit(onSubmit)} noValidate>
            <CardContent className="space-y-4">
              {errorMessage && <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/40 dark:text-rose-300">{errorMessage}</div>}
              {!token && <p className="text-sm text-amber-700">Waiting for the reset token. If this message remains, request a new link.</p>}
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
            </CardContent>
            <CardFooter className="flex flex-col gap-4">
              <Button type="submit" className="h-11 w-full" disabled={isLoading || !token}>
                {isLoading ? "Updating password..." : "Reset password"}
              </Button>
              <Link href="/login" className="inline-flex items-center gap-2 text-sm font-medium text-slate-600 hover:text-blue-600">
                <ArrowLeft className="h-4 w-4" /> Back to sign in
              </Link>
            </CardFooter>
          </form>
        )}
      </Card>
    </AuthShell>
  );
}
