import { http } from '../../lib/http';
import type { ApiResponse, PageResponse } from '../../lib/commonTypes';
import type {
  CreateIngredientPayload,
  ImportIngredientPayload,
  IngredientDto,
  IngredientMovementDto,
  RecordIngredientUsagePayload,
  StockCountIngredientPayload,
} from './types';

export const ingredientApi = {
  async list(params: {
    categoryId?: string;
    lowStockOnly?: boolean;
    keyword?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<IngredientDto>> {
    const res = await http.get<ApiResponse<PageResponse<IngredientDto>>>('/api/v1/ingredients', { params });
    return res.data.data;
  },

  async listMovements(ingredientId: string, page = 0, size = 15): Promise<PageResponse<IngredientMovementDto>> {
    const res = await http.get<ApiResponse<PageResponse<IngredientMovementDto>>>(
      `/api/v1/ingredients/${ingredientId}/movements`,
      { params: { page, size } }
    );
    return res.data.data;
  },

  async create(payload: CreateIngredientPayload): Promise<IngredientDto> {
    const res = await http.post<ApiResponse<IngredientDto>>('/api/v1/ingredients', payload);
    return res.data.data;
  },

  async importBatch(ingredientId: string, payload: ImportIngredientPayload): Promise<IngredientDto> {
    const res = await http.post<ApiResponse<IngredientDto>>(
      `/api/v1/ingredients/${ingredientId}/import`,
      payload
    );
    return res.data.data;
  },

  async stockCount(ingredientId: string, payload: StockCountIngredientPayload): Promise<IngredientDto> {
    const res = await http.post<ApiResponse<IngredientDto>>(
      `/api/v1/ingredients/${ingredientId}/stock-count`,
      payload
    );
    return res.data.data;
  },

  async recordUsage(ingredientId: string, payload: RecordIngredientUsagePayload): Promise<IngredientDto> {
    const res = await http.post<ApiResponse<IngredientDto>>(
      `/api/v1/ingredients/${ingredientId}/usage`,
      payload
    );
    return res.data.data;
  },
};
