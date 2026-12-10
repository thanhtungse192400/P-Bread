import { http } from '../../lib/http';
import type { ApiResponse } from '../../lib/commonTypes';
import type { AuthResponseDto, LoginPayload, RegisterPayload, UserDto } from './types';

export const authApi = {
  async login(payload: LoginPayload): Promise<AuthResponseDto> {
    const res = await http.post<ApiResponse<AuthResponseDto>>('/api/v1/auth/login', payload);
    return res.data.data;
  },

  async register(payload: RegisterPayload): Promise<AuthResponseDto> {
    const res = await http.post<ApiResponse<AuthResponseDto>>('/api/v1/auth/register', payload);
    return res.data.data;
  },

  async me(): Promise<UserDto> {
    const res = await http.get<ApiResponse<UserDto>>('/api/v1/auth/me');
    return res.data.data;
  },
};
