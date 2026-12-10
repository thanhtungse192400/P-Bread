import type { FundType, LedgerTxType, WebhookProcessStatus } from '../../lib/commonTypes';

export interface FundDto {
  id: string;
  code: string;
  name: string;
  fundType: FundType;
  channelId: string | null;
  channelName: string | null;
  balance: number;
  active: boolean;
  updatedAt: string;
}

export interface LedgerTxDto {
  id: string;
  txCode: string;
  txType: LedgerTxType;
  fundId: string;
  fundCode: string;
  fundName: string;
  targetFundId: string | null;
  targetFundCode: string | null;
  orderId: string | null;
  paymentAttemptId: string | null;
  categoryId: string | null;
  categoryName: string | null;
  amount: number;
  balanceAfter: number;
  externalRefId: string | null;
  description: string;
  occurredAt: string;
  createdBy: string;
  deleted: boolean;
  createdAt: string;
}

export interface CreateLedgerPayload {
  txType: 'INCOME' | 'EXPENSE';
  fundId: string;
  categoryId?: string;
  amount: number;
  description: string;
  importItems?: Array<{
    productId: string;
    quantity: number;
    unitCost?: number;
  }>;
}

export interface SettleAppWalletPayload {
  sourceFundId: string;
  targetBankFundId?: string;
  amount: number;
  externalRefId?: string;
  description?: string;
}

export interface WebhookLogDto {
  id: string;
  provider: string;
  providerTxId: string;
  transferAmount: number;
  transferContent: string;
  matchedPaymentAttemptId: string | null;
  matchedOrderId: string | null;
  processStatus: WebhookProcessStatus;
  receivedAt: string;
}
