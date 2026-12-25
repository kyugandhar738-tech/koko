import type {
  AuthSession,
  Category,
  OwnerItem,
  OwnerItemsOverview,
  PublicMenu,
  RestaurantProfile,
} from '../types';

const TOKEN_STORAGE_KEY = 'livemenu_token';

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function setStoredToken(token: string | null): void {
  if (token) {
    localStorage.setItem(TOKEN_STORAGE_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}

async function request<T>(path: string, options: RequestInit = {}, auth = true): Promise<T> {
  const headers = new Headers(options.headers);
  if (auth) {
    const token = getStoredToken();
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
  }
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(path, { ...options, headers });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const data = await res.json();
      if (data?.error) message = data.error;
    } catch {
      // ignore non-JSON error
    }
    if (res.status === 401 && auth) {
      setStoredToken(null);
    }
    throw new ApiError(res.status, message);
  }
  if (res.status === 204) {
    return undefined as T;
  }
  return res.json() as Promise<T>;
}

export const api = {
  // Auth
  register: (email: string, password: string, restaurantName: string, inviteCode: string) =>
    request<AuthSession>(
      '/api/auth/register',
      { method: 'POST', body: JSON.stringify({ email, password, restaurantName, inviteCode }) },
      false
    ),
  login: (email: string, password: string) =>
    request<AuthSession>(
      '/api/auth/login',
      { method: 'POST', body: JSON.stringify({ email, password }) },
      false
    ),
  forgotPassword: (email: string) =>
    request<{ message: string }>(
      '/api/auth/forgot-password',
      { method: 'POST', body: JSON.stringify({ email }) },
      false
    ),
  resetPassword: (token: string, password: string, confirmPassword: string) =>
    request<{ message: string }>(
      '/api/auth/reset-password',
      { method: 'POST', body: JSON.stringify({ token, password, confirmPassword }) },
      false
    ),
  me: () => request<{ ownerId: string; email: string; restaurantId: string; slug: string }>('/api/auth/me'),

  // Restaurant & QR
  getRestaurant: () => request<RestaurantProfile>('/api/owner/restaurant'),
  updateRestaurant: (data: {
    name: string;
    address: string | null;
    phone: string | null;
    openingHours: string | null;
    timezone: string;
    dayResetTime: string;
  }) => request<RestaurantProfile>('/api/owner/restaurant', { method: 'PUT', body: JSON.stringify(data) }),
  uploadLogo: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<RestaurantProfile>('/api/owner/restaurant/logo', { method: 'POST', body: form });
  },
  downloadQrBlob: async (): Promise<Blob> => {
    const token = getStoredToken();
    const res = await fetch('/api/owner/restaurant/qr', {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) throw new ApiError(res.status, 'Failed to download QR code');
    return res.blob();
  },

  // Categories
  createCategory: (name: string) =>
    request<Category>('/api/owner/categories', { method: 'POST', body: JSON.stringify({ name }) }),
  renameCategory: (id: string, name: string) =>
    request<Category>(`/api/owner/categories/${id}`, { method: 'PUT', body: JSON.stringify({ name }) }),
  reorderCategories: (orderedIds: string[]) =>
    request<Category[]>('/api/owner/categories/reorder', {
      method: 'PUT',
      body: JSON.stringify({ orderedIds }),
    }),
  deleteCategory: (id: string) => request<void>(`/api/owner/categories/${id}`, { method: 'DELETE' }),

  // Items & Today
  getOwnerItems: () => request<OwnerItemsOverview>('/api/owner/items'),
  createItem: (data: {
    categoryId: string;
    name: string;
    description: string | null;
    priceInr: number;
    veg: boolean;
  }) => request<OwnerItem>('/api/owner/items', { method: 'POST', body: JSON.stringify(data) }),
  updateItem: (
    id: string,
    data: {
      categoryId: string;
      name: string;
      description: string | null;
      priceInr: number;
      veg: boolean;
    }
  ) => request<OwnerItem>(`/api/owner/items/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
  deleteItem: (id: string) => request<void>(`/api/owner/items/${id}`, { method: 'DELETE' }),
  reorderItems: (categoryId: string, orderedIds: string[]) =>
    request<OwnerItem[]>('/api/owner/items/reorder', {
      method: 'PUT',
      body: JSON.stringify({ categoryId, orderedIds }),
    }),
  uploadItemPhoto: (id: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<OwnerItem>(`/api/owner/items/${id}/photo`, { method: 'POST', body: form });
  },
  dropItem: (id: string) => request<OwnerItem>(`/api/owner/items/${id}/drop`, { method: 'POST' }),
  restoreItem: (id: string) => request<OwnerItem>(`/api/owner/items/${id}/restore`, { method: 'POST' }),

  // Public
  getPublicMenu: (slug: string) => request<PublicMenu>(`/api/public/menus/${encodeURIComponent(slug)}`, {}, false),
};
