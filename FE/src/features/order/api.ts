import { http } from '../../lib/http';
import type { ApiResponse, OrderPaymentStatus, PageResponse, PaymentType } from '../../lib/commonTypes';
import type { CreateOrderPayload, OrderDto, PaymentAttemptDto } from './types';

export const orderApi = {
  async listOrders(params: {
    channelId?: string;
    paymentStatus?: OrderPaymentStatus;
    paymentType?: PaymentType;
    keyword?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<OrderDto>> {
    const res = await http.get<ApiResponse<PageResponse<OrderDto>>>('/api/v1/orders', { params });
    return res.data.data;
  },

  async getOrder(orderId: string): Promise<OrderDto> {
    const res = await http.get<ApiResponse<OrderDto>>(`/api/v1/orders/${orderId}`);
    return res.data.data;
  },

  async createOrder(payload: CreateOrderPayload, idempotencyKey: string): Promise<OrderDto> {
    const res = await http.post<ApiResponse<OrderDto>>('/api/v1/orders', payload, {
      headers: { 'Idempotency-Key': idempotencyKey },
    });
    return res.data.data;
  },

  async initiatePayment(
    orderId: string,
    idempotencyKey: string,
    paymentType?: PaymentType
  ): Promise<PaymentAttemptDto> {
    const res = await http.post<ApiResponse<PaymentAttemptDto>>(
      `/api/v1/orders/${orderId}/payments`,
      null,
      {
        params: { paymentType },
        headers: { 'Idempotency-Key': idempotencyKey },
      }
    );
    return res.data.data;
  },

  async checkPaymentStatus(attemptId: string, refresh = false): Promise<PaymentAttemptDto> {
    const res = await http.get<ApiResponse<PaymentAttemptDto>>(
      `/api/v1/payments/${attemptId}/status`,
      { params: { refresh } }
    );
    return res.data.data;
  },

  async getActiveQrForDisplay(): Promise<PaymentAttemptDto | null> {
    const res = await http.get<ApiResponse<PaymentAttemptDto | null>>('/api/v1/payments/active-qr');
    return res.data.data;
  },

  async cancelOrder(orderId: string, reason: string): Promise<OrderDto> {
    const res = await http.post<ApiResponse<OrderDto>>(`/api/v1/orders/${orderId}/cancel`, {
      reason,
    });
    return res.data.data;
  },
};
