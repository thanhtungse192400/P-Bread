import type { IngredientMovementType } from '../../lib/commonTypes';

export interface IngredientDto {
  id: string;
  categoryId: string;
  categoryName: string;
  name: string;
  unit: string;
  currentQty: number;
  totalImportedQty: number;
  totalUsedQty: number;
  totalSpentAmount: number;
  lastUnitCost: number;
  lowStockThreshold: number;
  lowStock: boolean;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface IngredientMovementDto {
  id: string;
  ingredientId: string;
  movementType: IngredientMovementType;
  quantityDelta: number;
  qtyAfter: number;
  totalCost: number | null;
  unitCost: number | null;
  refLedgerId: string | null;
  note: string | null;
  createdBy: string;
  createdAt: string;
}

export interface CreateIngredientPayload {
  categoryId: string;
  name: string;
  unit: string;
  lowStockThreshold: number;
  initialQuantity: number;
  totalCost: number;
  recordExpense: boolean;
  fundId?: string;
  note?: string;
}

export interface ImportIngredientPayload {
  quantity: number;
  totalCost: number;
  recordExpense: boolean;
  fundId?: string;
  note?: string;
}

export interface StockCountIngredientPayload {
  actualRemainingQty: number;
  note?: string;
}

export interface RecordIngredientUsagePayload {
  movementType: 'USAGE' | 'WASTE';
  quantity: number;
  note?: string;
}
