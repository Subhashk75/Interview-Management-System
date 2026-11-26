"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import * as z from "zod";
import { ArrowRight, LockKeyhole, Mail } from "lucide-react";
import apiClient from "@/lib/api-client";
import { getRoleDashboard, useAuthStore } from "@/store/auth-store";
import AuthShell from "@/components/auth/AuthShell";
import PasswordField from "@/components/auth/PasswordField";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";

const loginSchema = z.object({
  email: z.string().email("Enter a valid email address"),
  password: z.string().min(1, "Password is required"),
  rememberMe: z.boolean(),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export default function LoginPage() {
  const router = useRouter();
  const login = useAuthStore((state) => state.login);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: "", password: "", rememberMe: false },
  });

  const onSubmit = async (values: LoginFormValues) => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const response: any = await apiClient.post("/auth/login", values);
      const authenticated = response.data;
      login(authenticated.user, authenticated.accessToken);
      const user = useAuthStore.getState().user;
      if (user?.requiresPasswordChange) {
        router.replace("/change-password");
      } else if (user) {
        router.replace(getRoleDashboard(user.role));
      }
    } catch (error: any) {
      setErrorMessage(
        typeof error?.message === "string"
          ? error.message
          : "Unable to sign in. Check your email and password, then try again."
      );
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthShell
      eyebrow="Welcome back"
      title="A clear view of every conversation that shapes your team."
      description="Sign in to manage your interview workflow, collaborate with your hiring team, and keep every candidate moving forward."
    >
      <Card className="border-slate-200 shadow-xl dark:border-slate-800">
        <CardHeader className="space-y-2 pb-5">
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-600">Account access</p>
          <CardTitle className="text-2xl">Sign in</CardTitle>
          <CardDescription>Use the email address associated with your IMS account.</CardDescription>
        </CardHeader>
        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <CardContent className="space-y-5">
            {errorMessage && (
              <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/40 dark:text-rose-300">
                {errorMessage}
              </div>
            )}
            <div className="space-y-2">
              <label htmlFor="email" className="text-sm font-medium">Email address</label>
              <div className="relative">
                <Mail className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" aria-hidden="true" />
                <Input
                  id="email"
                  type="email"
                  autoComplete="email"
                  placeholder="you@company.com"
                  className="pl-10"
                  aria-invalid={Boolean(errors.email)}
                  aria-describedby={errors.email ? "email-error" : undefined}
                  {...register("email")}
                />
              </div>
              {errors.email && <p id="email-error" className="text-sm text-rose-600">{errors.email.message}</p>}
            </div>
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <label htmlFor="password" className="text-sm font-medium">Password</label>
                <Link href="/forgot-password" className="text-sm font-medium text-blue-600 hover:underline">
                  Forgot password?
                </Link>
              </div>
              <div className="relative">
                <LockKeyhole className="absolute left-3 top-1/2 z-10 h-4 w-4 -translate-y-1/2 text-slate-400" aria-hidden="true" />
                <PasswordField
                  id="password"
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  className="pl-10"
                  aria-invalid={Boolean(errors.password)}
                  aria-describedby={errors.password ? "password-error" : undefined}
                  {...register("password")}
                />
              </div>
              {errors.password && <p id="password-error" className="text-sm text-rose-600">{errors.password.message}</p>}
            </div>
            <label className="flex cursor-pointer items-center gap-2 text-sm text-slate-600 dark:text-slate-300">
              <input
                type="checkbox"
                className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                {...register("rememberMe")}
              />
              Keep me signed in on this device
            </label>
          </CardContent>
          <CardFooter className="flex flex-col gap-5">
            <Button className="h-11 w-full" type="submit" disabled={isLoading}>
              {isLoading ? "Signing in..." : "Sign in"}
              {!isLoading && <ArrowRight className="ml-2 h-4 w-4" />}
            </Button>
            <p className="text-center text-sm text-slate-500">
              New to IMS?{" "}
              <Link href="/signup" className="font-semibold text-blue-600 hover:underline">Create a candidate account</Link>
            </p>
          </CardFooter>
        </form>
      </Card>
    </AuthShell>
  );
}
