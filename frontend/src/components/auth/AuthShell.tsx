import React from "react";

export default function AuthShell({
  eyebrow,
  title,
  description,
  children,
}: {
  eyebrow: string;
  title: string;
  description: string;
  children: React.ReactNode;
}) {
  return (
    <main className="min-h-screen bg-slate-50 px-4 py-10 dark:bg-slate-950 sm:px-6 lg:grid lg:grid-cols-2 lg:p-0">
      <section className="hidden bg-slate-900 px-12 py-16 text-white lg:flex lg:flex-col lg:justify-between xl:px-20">
        <div>
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-blue-600 text-lg font-bold shadow-lg">
              IMS
            </div>
            <div>
              <p className="font-semibold tracking-tight">Interview Management</p>
              <p className="text-xs text-slate-400">Secure talent workspace</p>
            </div>
          </div>
          <div className="mt-24 max-w-lg">
            <p className="text-sm font-semibold uppercase tracking-[0.2em] text-blue-300">
              {eyebrow}
            </p>
            <h1 className="mt-5 text-4xl font-semibold leading-tight tracking-tight xl:text-5xl">
              {title}
            </h1>
            <p className="mt-5 max-w-md text-base leading-7 text-slate-300">
              {description}
            </p>
          </div>
        </div>
        <p className="text-xs text-slate-500">
          Your account access is protected with secure, role-based authentication.
        </p>
      </section>

      <section className="mx-auto flex w-full max-w-xl flex-col justify-center lg:px-10 xl:px-16">
        <div className="mb-6 flex items-center gap-3 lg:hidden">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-600 font-bold text-white">
            IMS
          </div>
          <div>
            <p className="font-semibold text-slate-900 dark:text-white">Interview Management</p>
            <p className="text-xs text-slate-500">Secure talent workspace</p>
          </div>
        </div>
        {children}
      </section>
    </main>
  );
}
