import type { UserRole } from '../../lib/commonTypes';

export interface UserDto {
  id: string;
  username: string;
  fullName: string;
  role: UserRole;
  active: boolean;
  createdAt: string;
}

export interface AuthResponseDto {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  user: UserDto;
}

export interface LoginPayload {
  username: string;
  password: string;
}

export interface RegisterPayload {
  username: string;
  password: string;
  fullName: string;
}
