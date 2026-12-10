import { useMutation, useQuery } from '@tanstack/react-query';
import { authApi } from './api';
import { authStorage } from '../../lib/authStorage';
import type { LoginPayload, RegisterPayload } from './types';

export function useCurrentUser() {
  return useQuery({
    queryKey: ['auth', 'me'],
    queryFn: authApi.me,
    enabled: Boolean(authStorage.getToken()),
    retry: false,
  });
}

export function useLoginMutation() {
  return useMutation({
    mutationFn: (payload: LoginPayload) => authApi.login(payload),
    onSuccess: (data) => {
      authStorage.setSession(data.accessToken, {
        id: data.user.id,
        username: data.user.username,
        fullName: data.user.fullName,
        role: data.user.role,
      });
    },
  });
}

export function useRegisterMutation() {
  return useMutation({
    mutationFn: (payload: RegisterPayload) => authApi.register(payload),
    onSuccess: (data) => {
      authStorage.setSession(data.accessToken, {
        id: data.user.id,
        username: data.user.username,
        fullName: data.user.fullName,
        role: data.user.role,
      });
    },
  });
}
