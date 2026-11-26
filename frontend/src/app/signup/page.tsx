"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import * as z from "zod";
import { ArrowRight, CheckCircle2 } from "lucide-react";
import apiClient from "@/lib/api-client";
import AuthShell from "@/components/auth/AuthShell";
import PasswordField from "@/components/auth/PasswordField";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";

const passwordPattern = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d]).{12,64}$/;
const signupSchema = z
  .object({
    fullName: z.string().trim().min(2, "Enter your full name").max(150),
    username: z.string().trim().min(3).max(50).regex(/^[a-zA-Z0-9._-]+$/, "Use letters, numbers, dots, underscores or hyphens"),
    email: z.string().trim().email("Enter a valid email address").max(150),
    phone: z.string().max(30).optional(),
    password: z.string().regex(passwordPattern, "Use 12+ characters with uppercase, lowercase, a number, and a symbol"),
    confirmPassword: z.string().min(1, "Confirm your password"),
    termsAccepted: z.boolean(),
  })
  .refine((value) => value.password === value.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords do not match",
  })
  .refine((value) => value.termsAccepted, {
    path: ["termsAccepted"],
    message: "You must accept the terms to continue",
  });

type SignupValues = z.infer<typeof signupSchema>;

export default function SignupPage() {
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [success, setSuccess] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<SignupValues>({
    resolver: zodResolver(signupSchema),
    defaultValues: { fullName: "", username: "", email: "", phone: "", password: "", confirmPassword: "", termsAccepted: false },
  });

  const onSubmit = async (values: SignupValues) => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      await apiClient.post("/auth/signup", values);
      setSuccess(true);
    } catch (error: any) {
      setErrorMessage(typeof error?.message === "string" ? error.message : "Unable to create your account. Please try again.");
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthShell
      eyebrow="Candidate registration"
      title="Make your next interview easier to navigate."
      description="Create a candidate account to keep your interview details and communication in one secure place."
    >
      <Card className="border-slate-200 shadow-xl dark:border-slate-800">
        <CardHeader>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-600">Candidate account</p>
          <CardTitle className="text-2xl">Create your account</CardTitle>
          <CardDescription>Public registration is for candidates only.</CardDescription>
        </CardHeader>
        {success ? (
          <CardContent className="space-y-4 pb-6">
            <div className="flex items-start gap-3 rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-200">
              <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" />
              <p className="text-sm">Your candidate account was created. You can now sign in.</p>
            </div>
            <Link href="/login" className="inline-flex items-center gap-2 text-sm font-semibold text-blue-600 hover:underline">
              Continue to sign in <ArrowRight className="h-4 w-4" />
            </Link>
          </CardContent>
        ) : (
          <form onSubmit={handleSubmit(onSubmit)} noValidate>
            <CardContent className="grid gap-4 sm:grid-cols-2">
              {errorMessage && (
                <div role="alert" className="sm:col-span-2 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/40 dark:text-rose-300">
                  {errorMessage}
                </div>
              )}
              <div className="space-y-2">
                <label htmlFor="fullName" className="text-sm font-medium">Full name</label>
                <Input id="fullName" autoComplete="name" {...register("fullName")} aria-invalid={Boolean(errors.fullName)} />
                {errors.fullName && <p className="text-xs text-rose-600">{errors.fullName.message}</p>}
              </div>
              <div className="space-y-2">
                <label htmlFor="username" className="text-sm font-medium">Username</label>
                <Input id="username" autoComplete="username" {...register("username")} aria-invalid={Boolean(errors.username)} />
                {errors.username && <p className="text-xs text-rose-600">{errors.username.message}</p>}
              </div>
              <div className="space-y-2 sm:col-span-2">
                <label htmlFor="email" className="text-sm font-medium">Email address</label>
                <Input id="email" type="email" autoComplete="email" {...register("email")} aria-invalid={Boolean(errors.email)} />
                {errors.email && <p className="text-xs text-rose-600">{errors.email.message}</p>}
              </div>
              <div className="space-y-2 sm:col-span-2">
                <label htmlFor="phone" className="text-sm font-medium">Phone number <span className="font-normal text-slate-500">(optional)</span></label>
                <Input id="phone" type="tel" autoComplete="tel" {...register("phone")} />
              </div>
              <div className="space-y-2">
                <label htmlFor="password" className="text-sm font-medium">Password</label>
                <PasswordField id="password" autoComplete="new-password" {...register("password")} aria-invalid={Boolean(errors.password)} />
                {errors.password && <p className="text-xs text-rose-600">{errors.password.message}</p>}
              </div>
              <div className="space-y-2">
                <label htmlFor="confirmPassword" className="text-sm font-medium">Confirm password</label>
                <PasswordField id="confirmPassword" autoComplete="new-password" {...register("confirmPassword")} aria-invalid={Boolean(errors.confirmPassword)} />
                {errors.confirmPassword && <p className="text-xs text-rose-600">{errors.confirmPassword.message}</p>}
              </div>
              <div className="space-y-2 sm:col-span-2">
                <label className="flex items-start gap-2 text-sm text-slate-600 dark:text-slate-300">
                  <input type="checkbox" className="mt-0.5 h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500" {...register("termsAccepted")} />
                  <span>I agree to the Terms and Conditions and acknowledge the privacy notice.</span>
                </label>
                {errors.termsAccepted && <p className="text-xs text-rose-600">{errors.termsAccepted.message}</p>}
              </div>
            </CardContent>
            <CardFooter className="flex flex-col gap-4">
              <Button type="submit" className="h-11 w-full" disabled={isLoading}>
                {isLoading ? "Creating account..." : "Create candidate account"}
                {!isLoading && <ArrowRight className="ml-2 h-4 w-4" />}
              </Button>
              <p className="text-center text-sm text-slate-500">
                Already registered? <Link href="/login" className="font-semibold text-blue-600 hover:underline">Sign in</Link>
              </p>
            </CardFooter>
          </form>
        )}
      </Card>
    </AuthShell>
  );
}
