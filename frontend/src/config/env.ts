declare const __VTG_API_BASE_URL__: string | undefined;

export const API_BASE_URL: string =
  typeof __VTG_API_BASE_URL__ !== "undefined"
    ? __VTG_API_BASE_URL__
    : "http://localhost:8080/api/v1";
