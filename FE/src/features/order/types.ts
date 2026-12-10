import type {
  OrderPaymentStatus,
  PaymentAttemptStatus,
  PaymentType,
  ReconcileStatus,
  UserRole,
} from '../../lib/commonTypes';

export interface PaymentAttemptDto {
  id: string;
  orderId: string;
  orderCode: string;
  idempotencyKey: string;
  paymentReference: string;
  payosOrderCode: number | null;
  payosPaymentLinkId: string | null;
  checkoutUrl: string | null;
  qrPayload: string | null;
  paymentType: PaymentType;
  payerRole: UserRole;
  payerName: string | null;
  expectedAmount: number;
  receivedAmount: number;
  status: PaymentAttemptStatus;
  reconcileStatus: ReconcileStatus;
  expiresAt: string | null;
  serverNow: string;
  remainingSeconds: number;
  lastCheckedAt: string | null;
  checkCount: number;
  paidAt: string | null;
  createdAt: string;
}

export interface OrderItemDto {
  id: string;
  productId: string;
  productName: string;
  unit: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface OrderDto {
  id: string;
  orderCode: string;
  externalOrderCode: string | null;
  channelId: string;
  channelCode: string;
  channelName: string;
  paymentType: PaymentType;
  grossAmount: number;
  commissionRate: number;
  commissionFee: number;
  netAmount: number;
  paymentStatus: OrderPaymentStatus;
  note: string | null;
  cancelReason: string | null;
  createdBy: string;
  paidAt: string | null;
  createdAt: string;
  items: OrderItemDto[];
  latestPaymentAttempt: PaymentAttemptDto | null;
}

export interface CreateOrderPayload {
  channelId: string;
  externalOrderCode?: string;
  paymentType: PaymentType;
  overrideCommissionRate?: number;
  note?: string;
  items: Array<{
    productId: string;
    quantity: number;
    overrideUnitPrice?: number;
  }>;
}
