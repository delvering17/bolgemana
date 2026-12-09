export function withToken(path: string, token: string): string {
  return `${path}?${new URLSearchParams({ token })}`
}
