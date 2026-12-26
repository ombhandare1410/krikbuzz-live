export const API_BASE = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '');

export function buildWsUrl(matchId: string, since?: number): string {
  const configured = (import.meta.env.VITE_WS_URL || '').replace(/\/$/, '');
  const base = configured
    ? configured
    : `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}`;
  const params = new URLSearchParams({ matchId });
  if (typeof since === 'number' && since >= 0) {
    params.set('since', String(since));
  }
  return `${base}/ws?${params.toString()}`;
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
    public readonly payload?: Record<string, unknown>
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export async function apiFetch<T>(
  path: string,
  options: RequestInit & { token?: string | null } = {}
): Promise<T> {
  const { token, headers, ...rest } = options;
  const authToken = token !== undefined ? token : localStorage.getItem('krikbuzz_token');

  const res = await fetch(`${API_BASE}${path}`, {
    ...rest,
    headers: {
      'Content-Type': 'application/json',
      ...(authToken ? { Authorization: `Bearer ${authToken}` } : {}),
      ...(headers || {}),
    },
  });

  const data = (await res.json().catch(() => ({}))) as Record<string, unknown>;
  if (!res.ok) {
    const msg =
      (typeof data.error === 'string' && data.error) ||
      (typeof data.reason === 'string' && data.reason) ||
      `Request failed with status ${res.status}`;
    throw new ApiError(res.status, msg, data);
  }
  return data as T;
}
