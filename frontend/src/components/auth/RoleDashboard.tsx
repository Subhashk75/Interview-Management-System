"use client";

import React, { useEffect } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { BriefcaseBusiness, LogOut, ShieldCheck } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { getRoleDashboard, type UserRole, useAuthStore } from "@/store/auth-store";

export default function RoleDashboard({
  role,
  title,
}: {
  role: UserRole;
  title: string;
}) {
  const router = useRouter();
  const { user, isAuthenticated, isLoading, logout } = useAuthStore();

  useEffect(() => {
    if (isLoading) return;
    if (!isAuthenticated || !user) {
      router.replace("/login");
    } else if (user.requiresPasswordChange) {
      router.replace("/change-password");
    } else if (user.role !== role) {
      router.replace(getRoleDashboard(user.role));
    }
  }, [isAuthenticated, isLoading, role, router, user]);

  if (isLoading || !isAuthenticated || !user || user.role !== role || user.requiresPasswordChange) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-slate-50 p-6 dark:bg-slate-950">
        <p role="status" className="text-sm text-slate-500">Checking your secure session...</p>
      </main>
    );
  }

  return (
    <main className="min-h-screen bg-slate-50 dark:bg-slate-950">
      <header className="border-b bg-white dark:border-slate-800 dark:bg-slate-900">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-4 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-600 font-bold text-white">IMS</div>
            <div>
              <p className="font-semibold text-slate-900 dark:text-white">Interview Management</p>
              <p className="text-xs text-slate-500">{title} workspace</p>
            </div>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden text-sm text-slate-600 dark:text-slate-300 sm:block">{user.fullName || user.email}</span>
            <Button
              variant="outline"
              size="sm"
              onClick={async () => {
                await logout();
                router.replace("/login");
              }}
            >
              <LogOut className="mr-2 h-4 w-4" /> Sign out
            </Button>
          </div>
        </div>
      </header>
      <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <div className="mb-8">
          <p className="text-sm font-semibold text-blue-600">Your workspace</p>
          <h1 className="mt-2 text-3xl font-semibold tracking-tight text-slate-900 dark:text-white">{title} dashboard</h1>
          <p className="mt-2 text-slate-500">Signed in as {user.email}</p>
        </div>
        <Card className="max-w-2xl border-slate-200 shadow-sm dark:border-slate-800">
          <CardHeader>
            <div className="mb-2 flex h-11 w-11 items-center justify-center rounded-xl bg-blue-50 text-blue-700 dark:bg-blue-950/50 dark:text-blue-300">
              {role === "ROLE_ADMIN" ? <ShieldCheck className="h-5 w-5" /> : <BriefcaseBusiness className="h-5 w-5" />}
            </div>
            <CardTitle>Welcome{user.fullName ? `, ${user.fullName}` : ""}</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-sm leading-6 text-slate-600 dark:text-slate-300">
              Your authenticated {title.toLowerCase()} workspace is ready. Access to protected operations is enforced by the backend.
            </p>
            {role === "ROLE_ADMIN" && (
              <Link href="/admin/users" className="inline-flex items-center rounded-md bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700">
                Open user management
              </Link>
            )}
          </CardContent>
        </Card>
      </div>
    </main>
  );
}
