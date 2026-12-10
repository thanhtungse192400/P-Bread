const TOKEN_KEY = 'pbread_access_token';
const USER_KEY = 'pbread_current_user';

export interface StoredAuthUser {
  id: string;
  username: string;
  fullName: string;
  role: 'ADMIN' | 'USER';
}

export const authStorage = {
  getToken(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  },

  setSession(token: string, user: StoredAuthUser): void {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },

  getUser(): StoredAuthUser | null {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as StoredAuthUser;
    } catch {
      return null;
    }
  },

  clear(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};
