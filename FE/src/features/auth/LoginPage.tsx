import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useNavigate } from 'react-router-dom';
import { Croissant, Lock, User } from 'lucide-react';
import { useLoginMutation } from './hooks';
import { extractErrorMessage } from '../../lib/http';
import './LoginPage.css';

const loginSchema = z.object({
  username: z.string().trim().min(3, 'Tên đăng nhập tối thiểu 3 ký tự'),
  password: z.string().min(6, 'Mật khẩu tối thiểu 6 ký tự'),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export function LoginPage() {
  const navigate = useNavigate();
  const loginMutation = useLoginMutation();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  const onSubmit = (values: LoginFormValues) => {
    setServerError(null);
    loginMutation.mutate(values, {
      onSuccess: (res) => {
        if (res.user.role !== 'ADMIN') {
          setServerError('Tài khoản này thuộc role USER (người chuyển khoản), chỉ ADMIN được vào trang quản trị.');
          return;
        }
        navigate('/pos', { replace: true });
      },
      onError: (err) => setServerError(extractErrorMessage(err)),
    });
  };

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-header">
          <div className="login-logo">
            <Croissant aria-hidden="true" />
          </div>
          <div>
            <h1 className="login-title">P-Bread Admin</h1>
            <p className="login-subtitle">Quản lý bán bánh mì, VietQR PayOS &amp; 3 Quỹ</p>
          </div>
        </div>

        {serverError && (
          <div role="alert" className="login-alert">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="login-form" noValidate>
          <div>
            <label htmlFor="username" className="login-label">
              Tên đăng nhập Admin
            </label>
            <div className="login-input-wrap">
              <User className="login-input-icon" aria-hidden="true" />
              <input
                id="username"
                type="text"
                autoComplete="username"
                {...register('username')}
                className="login-input"
                placeholder="Nhập username trong .env"
              />
            </div>
            {errors.username && (
              <p className="login-error">{errors.username.message}</p>
            )}
          </div>

          <div>
            <label htmlFor="password" className="login-label">
              Mật khẩu
            </label>
            <div className="login-input-wrap">
              <Lock className="login-input-icon" aria-hidden="true" />
              <input
                id="password"
                type="password"
                autoComplete="current-password"
                {...register('password')}
                className="login-input"
                placeholder="••••••••"
              />
            </div>
            {errors.password && (
              <p className="login-error">{errors.password.message}</p>
            )}
          </div>

          <button
            type="submit"
            disabled={loginMutation.isPending}
            className="login-submit"
          >
            {loginMutation.isPending ? 'Đang xác thực...' : 'Đăng nhập Quản trị'}
          </button>
        </form>
      </div>
    </div>
  );
}
