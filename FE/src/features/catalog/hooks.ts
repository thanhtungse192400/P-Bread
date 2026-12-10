import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { catalogApi } from './api';
import type { CategoryType, ProductKind } from '../../lib/commonTypes';
import type {
  AdjustStockPayload,
  CreateCategoryPayload,
  CreateChannelPayload,
  CreateProductPayload,
  UpdateChannelPayload,
} from './types';

export function useCategoriesQuery(type?: CategoryType, activeOnly = true) {
  return useQuery({
    queryKey: ['categories', type ?? 'ALL', activeOnly],
    queryFn: () => catalogApi.listCategories(type, activeOnly),
  });
}

export function useProductsQuery(params: {
  productKind?: ProductKind;
  lowStockOnly?: boolean;
  keyword?: string;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['products', params],
    queryFn: () => catalogApi.listProducts(params),
  });
}

export function useChannelsQuery(activeOnly = true) {
  return useQuery({
    queryKey: ['channels', activeOnly],
    queryFn: () => catalogApi.listChannels(activeOnly),
  });
}

export function useCreateCategoryMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateCategoryPayload) => catalogApi.createCategory(payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['categories'] });
    },
  });
}

export function useCreateProductMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateProductPayload) => catalogApi.createProduct(payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useAdjustStockMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ productId, payload }: { productId: string; payload: AdjustStockPayload }) =>
      catalogApi.adjustStock(productId, payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useCreateChannelMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateChannelPayload) => catalogApi.createChannel(payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['channels'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
    },
  });
}

export function useUpdateChannelMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ channelId, payload }: { channelId: string; payload: UpdateChannelPayload }) =>
      catalogApi.updateChannel(channelId, payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['channels'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
    },
  });
}
