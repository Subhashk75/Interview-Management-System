"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import * as z from "zod";
import { ArrowLeft, CheckCircle2, Mail } from "lucide-react";
import apiClient from "@/lib/api-client";
import AuthShell from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";

const forgotSchema = z.object({ email: z.string().email("Enter a valid email address") });
type ForgotValues = z.infer<typeof forgotSchema>;

export default function ForgotPasswordPage() {
  const [submitted, setSubmitted] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ForgotValues>({ resolver: zodResolver(forgotSchema), defaultValues: { email: "" } });

  const onSubmit = async (values: ForgotValues) => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      await apiClient.post("/auth/forgot-password", values);
      setSubmitted(true);
    } catch (error: any) {
      setErrorMessage(typeof error?.message === "string" ? error.message : "We could not process the request. Please try again.");
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthShell
      eyebrow="Account recovery"
      title="Get back to your interview workspace."
      description="Request a secure, time-limited password reset link using the email address on your account."
    >
      <Card className="border-slate-200 shadow-xl dark:border-slate-800">
        <CardHeader>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-600">Password help</p>
          <CardTitle className="text-2xl">Forgot your password?</CardTitle>
          <CardDescription>Enter your registered email and we’ll send reset instructions if an account matches.</CardDescription>
        </CardHeader>
        {submitted ? (
          <CardContent className="pb-6">
            <div role="status" className="flex items-start gap-3 rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-200">
              <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" />
              <p>If an account exists for that email, password reset instructions will be sent.</p>
            </div>
          </CardContent>
        ) : (
          <form onSubmit={handleSubmit(onSubmit)} noValidate>
            <CardContent className="space-y-4">
              {errorMessage && <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{errorMessage}</div>}
              <div className="space-y-2">
                <label htmlFor="email" className="text-sm font-medium">Registered email</label>
                <div className="relative">
                  <Mail className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" aria-hidden="true" />
                  <Input id="email" type="email" autoComplete="email" className="pl-10" {...register("email")} aria-invalid={Boolean(errors.email)} />
                </div>
                {errors.email && <p className="text-sm text-rose-600">{errors.email.message}</p>}
              </div>
            </CardContent>
            <CardFooter className="flex flex-col gap-4">
              <Button type="submit" className="h-11 w-full" disabled={isLoading}>
                {isLoading ? "Sending..." : "Send reset link"}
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
