import { http } from '../../lib/http';
import type { ApiResponse, CategoryType, PageResponse, ProductKind } from '../../lib/commonTypes';
import type {
  AdjustStockPayload,
  CategoryDto,
  CreateCategoryPayload,
  CreateChannelPayload,
  CreateProductPayload,
  ProductDto,
  SalesChannelDto,
  UpdateChannelPayload,
} from './types';

export const catalogApi = {
  async listCategories(type?: CategoryType, activeOnly?: boolean): Promise<CategoryDto[]> {
    const res = await http.get<ApiResponse<CategoryDto[]>>('/api/v1/categories', {
      params: { type, activeOnly },
    });
    return res.data.data;
  },

  async createCategory(payload: CreateCategoryPayload): Promise<CategoryDto> {
    const res = await http.post<ApiResponse<CategoryDto>>('/api/v1/categories', payload);
    return res.data.data;
  },

  async listProducts(params: {
    productKind?: ProductKind;
    lowStockOnly?: boolean;
    keyword?: string;
    page?: number;
    size?: number;
  }): Promise<PageResponse<ProductDto>> {
    const res = await http.get<ApiResponse<PageResponse<ProductDto>>>('/api/v1/products', { params });
    return res.data.data;
  },

  async createProduct(payload: CreateProductPayload): Promise<ProductDto> {
    const res = await http.post<ApiResponse<ProductDto>>('/api/v1/products', payload);
    return res.data.data;
  },

  async adjustStock(productId: string, payload: AdjustStockPayload): Promise<ProductDto> {
    const res = await http.post<ApiResponse<ProductDto>>(
      `/api/v1/products/${productId}/adjust-stock`,
      payload
    );
    return res.data.data;
  },

  async listChannels(activeOnly?: boolean): Promise<SalesChannelDto[]> {
    const res = await http.get<ApiResponse<SalesChannelDto[]>>('/api/v1/channels', {
      params: { activeOnly },
    });
    return res.data.data;
  },

  async createChannel(payload: CreateChannelPayload): Promise<SalesChannelDto> {
    const res = await http.post<ApiResponse<SalesChannelDto>>('/api/v1/channels', payload);
    return res.data.data;
  },

  async updateChannel(channelId: string, payload: UpdateChannelPayload): Promise<SalesChannelDto> {
    const res = await http.put<ApiResponse<SalesChannelDto>>(`/api/v1/channels/${channelId}`, payload);
    return res.data.data;
  },
};
