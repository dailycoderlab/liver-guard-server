import type {
  ApiErrorBody,
  HubScriptDetailResponse,
  HubScriptListResponse,
  HubScriptSummary,
  MyShareItem,
  ShareDetailResponse,
  UserProfile,
} from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    credentials: 'include',
    headers: {
      Accept: 'application/json',
      ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
      ...init?.headers,
    },
    ...init,
  });

  if (res.status === 204) {
    return undefined as T;
  }

  const text = await res.text();
  let json: unknown = null;
  if (text) {
    try {
      json = JSON.parse(text);
    } catch {
      json = null;
    }
  }

  if (!res.ok) {
    const err = (json && typeof json === 'object' ? json : {}) as ApiErrorBody;
    throw new ApiError(
      res.status,
      err.code || `HTTP_${res.status}`,
      err.message || `请求失败（HTTP ${res.status}）`,
    );
  }

  return json as T;
}

export const api = {
  getMe(): Promise<UserProfile> {
    return request<UserProfile>('/api/v1/auth/me');
  },

  logout(): Promise<void> {
    return request<void>('/api/v1/auth/logout', { method: 'POST' });
  },

  getShare(code: string): Promise<ShareDetailResponse> {
    const clean = encodeURIComponent(normalizeShareCode(code));
    return request<ShareDetailResponse>(`/api/v1/shares/${clean}?mode=preview`);
  },

  listMyShares(): Promise<MyShareItem[]> {
    return request<MyShareItem[]>('/api/v1/shares/mine');
  },

  deleteShare(code: string): Promise<void> {
    const clean = encodeURIComponent(normalizeShareCode(code));
    return request<void>(`/api/v1/shares/${clean}`, { method: 'DELETE' });
  },

  listHubScripts(params: {
    q?: string;
    tag?: string;
    sort?: 'updated' | 'downloads' | 'newest';
    page?: number;
    pageSize?: number;
  }): Promise<HubScriptListResponse> {
    const sp = new URLSearchParams();
    if (params.q?.trim()) sp.set('q', params.q.trim());
    if (params.tag?.trim()) sp.set('tag', params.tag.trim());
    if (params.sort) sp.set('sort', params.sort);
    if (params.page) sp.set('page', String(params.page));
    if (params.pageSize) sp.set('pageSize', String(params.pageSize));
    const qs = sp.toString();
    return request<HubScriptListResponse>(`/api/hub/scripts${qs ? `?${qs}` : ''}`);
  },

  getHubScript(id: string): Promise<HubScriptDetailResponse> {
    return request<HubScriptDetailResponse>(`/api/hub/scripts/${encodeURIComponent(id)}?mode=preview`);
  },

  listMyHubScripts(): Promise<HubScriptSummary[]> {
    return request<HubScriptSummary[]>('/api/hub/mine');
  },

  deleteHubScript(id: string): Promise<void> {
    return request<void>(`/api/hub/scripts/${encodeURIComponent(id)}`, { method: 'DELETE' });
  },
};

/** Normalize user input such as "LG-ABC123", full share URL, or raw code. */
export function normalizeShareCode(raw: string): string {
  const trimmed = raw.trim();
  if (!trimmed) return '';
  const urlMatch = trimmed.match(/\/s\/([A-Za-z0-9_-]+)/i);
  if (urlMatch?.[1]) {
    return urlMatch[1].replace(/^LG-/i, '');
  }
  const deepMatch = trimmed.match(/liverguard:\/\/import\/([A-Za-z0-9_-]+)/i);
  if (deepMatch?.[1]) {
    return deepMatch[1].replace(/^LG-/i, '');
  }
  return trimmed.replace(/^LG-/i, '');
}

export function buildWebLoginUrl(redirectPath = '/me'): string {
  const safe = redirectPath.startsWith('/') ? redirectPath : '/me';
  return `/api/v1/auth/web/login?redirect=${encodeURIComponent(safe)}`;
}
