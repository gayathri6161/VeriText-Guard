import type { HealthResponse } from "../types/health";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api/v1";

export async function fetchApiHealth(): Promise<HealthResponse | null> {
  try {
    const response = await fetch(`${API_BASE_URL}/health`, {
      credentials: "include"
    });
    return (await response.json()) as HealthResponse;
  } catch {
    return null;
  }
}
