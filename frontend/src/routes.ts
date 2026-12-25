import type { RoleName } from "./types/auth";

export type MatchedRoute =
  | { name: "landing"; pathname: string }
  | { name: "login"; pathname: string }
  | { name: "register"; pathname: string }
  | { name: "studentDashboard"; pathname: string; allowedRoles: RoleName[] }
  | { name: "facultyDashboard"; pathname: string; allowedRoles: RoleName[] }
  | { name: "upload"; pathname: string; allowedRoles: RoleName[] }
  | { name: "history"; pathname: string; allowedRoles: RoleName[] }
  | {
      name: "jobStatus";
      pathname: string;
      jobId: string;
      allowedRoles: RoleName[];
    }
  | {
      name: "report";
      pathname: string;
      reportId: string;
      allowedRoles: RoleName[];
    }
  | { name: "adminDashboard"; pathname: string; allowedRoles: RoleName[] }
  | { name: "adminUsers"; pathname: string; allowedRoles: RoleName[] }
  | { name: "adminAuditLogs"; pathname: string; allowedRoles: RoleName[] }
  | { name: "adminJobs"; pathname: string; allowedRoles: RoleName[] }
  | { name: "adminCorpus"; pathname: string; allowedRoles: RoleName[] }
  | { name: "adminConfig"; pathname: string; allowedRoles: RoleName[] }
  | { name: "notFound"; pathname: string };

const CONTENT_USER_ROLES: RoleName[] = ["ROLE_STUDENT", "ROLE_FACULTY"];

export function getDefaultHomeForRole(role: RoleName): string {
  switch (role) {
    case "ROLE_STUDENT":
      return "/student";
    case "ROLE_FACULTY":
      return "/faculty";
    case "ROLE_ADMIN":
      return "/admin";
  }
}

export function normalizePathname(rawPath: string): string {
  const withoutQuery = rawPath.split("?")[0].split("#")[0] || "/";
  if (withoutQuery.length > 1 && withoutQuery.endsWith("/")) {
    return withoutQuery.slice(0, -1);
  }
  return withoutQuery;
}

export function matchRoute(rawPath: string): MatchedRoute {
  const pathname = normalizePathname(rawPath);

  switch (pathname) {
    case "/":
      return { name: "landing", pathname };
    case "/login":
      return { name: "login", pathname };
    case "/register":
      return { name: "register", pathname };
    case "/student":
      return {
        name: "studentDashboard",
        pathname,
        allowedRoles: ["ROLE_STUDENT"]
      };
    case "/faculty":
      return {
        name: "facultyDashboard",
        pathname,
        allowedRoles: ["ROLE_FACULTY"]
      };
    case "/upload":
      return {
        name: "upload",
        pathname,
        allowedRoles: CONTENT_USER_ROLES
      };
    case "/history":
      return {
        name: "history",
        pathname,
        allowedRoles: CONTENT_USER_ROLES
      };
    case "/admin":
      return {
        name: "adminDashboard",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    case "/admin/users":
      return {
        name: "adminUsers",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    case "/admin/audit-logs":
      return {
        name: "adminAuditLogs",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    case "/admin/jobs":
      return {
        name: "adminJobs",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    case "/admin/corpus":
      return {
        name: "adminCorpus",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    case "/admin/config":
      return {
        name: "adminConfig",
        pathname,
        allowedRoles: ["ROLE_ADMIN"]
      };
    default: {
      const jobMatch = /^\/jobs\/([^/]+)$/.exec(pathname);
      if (jobMatch?.[1]) {
        return {
          name: "jobStatus",
          pathname,
          jobId: decodeURIComponent(jobMatch[1]),
          allowedRoles: CONTENT_USER_ROLES
        };
      }
      const reportMatch = /^\/reports\/([^/]+)$/.exec(pathname);
      if (reportMatch?.[1]) {
        return {
          name: "report",
          pathname,
          reportId: decodeURIComponent(reportMatch[1]),
          allowedRoles: CONTENT_USER_ROLES
        };
      }
      return { name: "notFound", pathname };
    }
  }
}
