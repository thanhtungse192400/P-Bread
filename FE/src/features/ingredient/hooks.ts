import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ingredientApi } from './api';
import type {
  CreateIngredientPayload,
  ImportIngredientPayload,
  RecordIngredientUsagePayload,
  StockCountIngredientPayload,
} from './types';

export function useIngredientsQuery(params: {
  categoryId?: string;
  lowStockOnly?: boolean;
  keyword?: string;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['ingredients', params],
    queryFn: () => ingredientApi.list(params),
  });
}

export function useIngredientMovementsQuery(ingredientId: string | null, page = 0) {
  return useQuery({
    queryKey: ['ingredient-movements', ingredientId, page],
    queryFn: () => ingredientApi.listMovements(ingredientId!, page, 15),
    enabled: Boolean(ingredientId),
  });
}

function invalidateIngredientAll(qc: ReturnType<typeof useQueryClient>) {
  void qc.invalidateQueries({ queryKey: ['ingredients'] });
  void qc.invalidateQueries({ queryKey: ['ingredient-movements'] });
  void qc.invalidateQueries({ queryKey: ['funds'] });
  void qc.invalidateQueries({ queryKey: ['ledger'] });
  void qc.invalidateQueries({ queryKey: ['dashboard'] });
}

export function useCreateIngredientMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateIngredientPayload) => ingredientApi.create(payload),
    onSuccess: () => invalidateIngredientAll(qc),
  });
}

export function useImportIngredientMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ ingredientId, payload }: { ingredientId: string; payload: ImportIngredientPayload }) =>
      ingredientApi.importBatch(ingredientId, payload),
    onSuccess: () => invalidateIngredientAll(qc),
  });
}

export function useStockCountIngredientMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ ingredientId, payload }: { ingredientId: string; payload: StockCountIngredientPayload }) =>
      ingredientApi.stockCount(ingredientId, payload),
    onSuccess: () => invalidateIngredientAll(qc),
  });
}

export function useRecordIngredientUsageMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ ingredientId, payload }: { ingredientId: string; payload: RecordIngredientUsagePayload }) =>
      ingredientApi.recordUsage(ingredientId, payload),
    onSuccess: () => invalidateIngredientAll(qc),
  });
}
