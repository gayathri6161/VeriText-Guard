import { API_BASE_URL } from "../config/env";
import type { HealthResponse } from "../types/health";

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
