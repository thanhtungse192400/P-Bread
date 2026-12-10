import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { orderApi } from './api';
import type { OrderPaymentStatus, PaymentType } from '../../lib/commonTypes';
import type { CreateOrderPayload } from './types';

export function useOrdersQuery(params: {
  channelId?: string;
  paymentStatus?: OrderPaymentStatus;
  paymentType?: PaymentType;
  keyword?: string;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['orders', params],
    queryFn: () => orderApi.listOrders(params),
  });
}

export function useOrderDetailQuery(orderId: string | null) {
  return useQuery({
    queryKey: ['orders', 'detail', orderId],
    queryFn: () => orderApi.getOrder(orderId!),
    enabled: Boolean(orderId),
  });
}

export function usePaymentStatusPolling(attemptId: string | null, activePolling: boolean) {
  return useQuery({
    queryKey: ['payment-status', attemptId],
    queryFn: () => orderApi.checkPaymentStatus(attemptId!, false),
    enabled: Boolean(attemptId),
    refetchInterval: (query) => {
      if (!activePolling) return false;
      const status = query.state.data?.status;
      return status === 'AWAITING_PAYMENT' || status === 'INITIATED' ? 3000 : false;
    },
  });
}

export function useActiveQrDisplayQuery() {
  return useQuery({
    queryKey: ['payment-active-qr-display'],
    queryFn: orderApi.getActiveQrForDisplay,
    refetchInterval: 2500,
  });
}

export function useCreateOrderMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ payload, idempotencyKey }: { payload: CreateOrderPayload; idempotencyKey: string }) =>
      orderApi.createOrder(payload, idempotencyKey),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['orders'] });
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useInitiatePaymentMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      orderId,
      idempotencyKey,
      paymentType,
    }: {
      orderId: string;
      idempotencyKey: string;
      paymentType?: PaymentType;
    }) => orderApi.initiatePayment(orderId, idempotencyKey, paymentType),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['orders'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useForceRefreshPaymentMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (attemptId: string) => orderApi.checkPaymentStatus(attemptId, true),
    onSuccess: (updated) => {
      qc.setQueryData(['payment-status', updated.id], updated);
      if (updated.status === 'PAID' || updated.status === 'OVERPAID') {
        void qc.invalidateQueries({ queryKey: ['orders'] });
        void qc.invalidateQueries({ queryKey: ['funds'] });
        void qc.invalidateQueries({ queryKey: ['ledger'] });
        void qc.invalidateQueries({ queryKey: ['products'] });
        void qc.invalidateQueries({ queryKey: ['dashboard'] });
      }
    },
  });
}

export function useCancelOrderMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ orderId, reason }: { orderId: string; reason: string }) =>
      orderApi.cancelOrder(orderId, reason),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['orders'] });
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}
