import type {
  CategoryType,
  InventoryMovementType,
  PaymentType,
  ProductKind,
  ProductStatus,
} from '../../lib/commonTypes';

export interface CategoryDto {
  id: string;
  name: string;
  type: CategoryType;
  description: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProductDto {
  id: string;
  categoryId: string;
  categoryName: string;
  sku: string;
  name: string;
  productKind: ProductKind;
  unit: string;
  sellPrice: number;
  costPrice: number;
  importedQty: number;
  stockQty: number;
  soldQty: number;
  lowStockThreshold: number;
  lowStock: boolean;
  trackInventory: boolean;
  status: ProductStatus;
  createdAt: string;
  updatedAt: string;
}

export interface SalesChannelDto {
  id: string;
  code: string;
  name: string;
  defaultCommissionRate: number;
  defaultPaymentType: PaymentType;
  requireExternalOrderCode: boolean;
  active: boolean;
  walletFundId: string | null;
  walletFundCode: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCategoryPayload {
  name: string;
  type: CategoryType;
  description?: string;
}

export interface CreateProductPayload {
  categoryId: string;
  sku: string;
  name: string;
  productKind: ProductKind;
  unit: string;
  sellPrice: number;
  costPrice: number;
  initialImportedQty: number;
  lowStockThreshold: number;
  trackInventory: boolean;
}

export interface AdjustStockPayload {
  movementType: Extract<InventoryMovementType, 'IMPORT' | 'ADJUSTMENT'>;
  quantityDelta: number;
  unitCost?: number;
  note?: string;
}

export interface CreateChannelPayload {
  code: string;
  name: string;
  defaultCommissionRate?: number | null;
  defaultPaymentType: PaymentType;
  requireExternalOrderCode: boolean;
}

export interface UpdateChannelPayload {
  name: string;
  defaultCommissionRate?: number | null;
  defaultPaymentType: PaymentType;
  requireExternalOrderCode: boolean;
  active: boolean;
}
