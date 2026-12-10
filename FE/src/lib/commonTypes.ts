export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data: T;
  timestamp: string;
}

export interface ApiErrorResponse {
  success: false;
  status: number;
  errorCode: string;
  message: string;
  fieldErrors?: Record<string, string>;
  path: string;
  timestamp: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export type UserRole = 'ADMIN' | 'USER';
export type CategoryType = 'MENU_ITEM' | 'INGREDIENT' | 'EXPENSE_CATEGORY' | 'INCOME_CATEGORY';
export type ProductKind = 'MENU_ITEM' | 'INGREDIENT';
export type ProductStatus = 'ACTIVE' | 'OUT_OF_STOCK' | 'INACTIVE';
export type InventoryMovementType = 'IMPORT' | 'SALE' | 'CANCEL_RESTORE' | 'ADJUSTMENT';
export type IngredientMovementType = 'IMPORT' | 'USAGE' | 'STOCK_COUNT' | 'WASTE';
export type PaymentType = 'CASH' | 'BANK_QR' | 'APP_PREPAID' | 'APP_COD';
export type FundType = 'CASH' | 'BANK' | 'APP_WALLET';
export type LedgerTxType = 'INCOME' | 'EXPENSE' | 'TRANSFER_SETTLEMENT' | 'REFUND_REVERSAL';
export type OrderPaymentStatus = 'PENDING' | 'PAID' | 'EXPIRED' | 'OVERPAID' | 'CANCELLED';
export type PaymentAttemptStatus =
  | 'INITIATED'
  | 'AWAITING_PAYMENT'
  | 'PAID'
  | 'EXPIRED'
  | 'FAILED'
  | 'OVERPAID'
  | 'UNDERPAID'
  | 'CANCELLED';
export type ReconcileStatus =
  | 'NONE'
  | 'LATE_PAYMENT_RECEIVED'
  | 'DUPLICATE_PAYMENT'
  | 'MANUAL_REVIEW'
  | 'RESOLVED';
export type WebhookProcessStatus =
  | 'PROCESSED'
  | 'LATE_PROCESSED'
  | 'DUPLICATE_PAYMENT_FOR_ORDER'
  | 'UNMATCHED'
  | 'AMOUNT_MISMATCH'
  | 'DUPLICATE_WEBHOOK'
  | 'FAILED';
