import type { ReactNode } from "react";

interface AppShellProps {
  children: ReactNode;
}

export function AppShell({ children }: AppShellProps) {
  return (
    <div className="vtg-shell">
      <header className="vtg-header">
        <span className="vtg-brand">VeriText Guard</span>
        <span className="vtg-badge">Environment Foundation</span>
      </header>
      <main className="vtg-main">{children}</main>
    </div>
  );
}
