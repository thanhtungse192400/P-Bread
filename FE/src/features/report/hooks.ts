import { useMutation, useQuery } from '@tanstack/react-query';
import { reportApi } from './api';

export function useDashboardQuery(from?: string, to?: string) {
  return useQuery({
    queryKey: ['dashboard', from ?? 'TODAY', to ?? 'TODAY'],
    queryFn: () => reportApi.getDashboard(from, to),
  });
}

export function useProfitAnalyticsQuery(
  granularity: 'WEEK' | 'MONTH' | 'YEAR',
  from?: string,
  to?: string
) {
  return useQuery({
    queryKey: ['profit-analytics', granularity, from ?? 'AUTO', to ?? 'AUTO'],
    queryFn: () => reportApi.getProfitAnalytics(granularity, from, to),
  });
}

export function useReconcileCsvMutation() {
  return useMutation({
    mutationFn: ({ channelId, file }: { channelId: string; file: File }) =>
      reportApi.reconcileCsv(channelId, file),
  });
}
