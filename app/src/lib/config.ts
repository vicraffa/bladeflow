// Endereço da API, lido de EXPO_PUBLIC_API_URL no build (ver app/.env.exemplo).
export const URL_DA_API = (process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080').replace(
  /\/+$/,
  '',
)
