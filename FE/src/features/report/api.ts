import { http } from '../../lib/http';
import type { ApiResponse } from '../../lib/commonTypes';
import type { DashboardReportDto, ProfitAnalyticsDto, ReconciliationResultDto } from './types';

export const reportApi = {
  async getDashboard(from?: string, to?: string): Promise<DashboardReportDto> {
    const res = await http.get<ApiResponse<DashboardReportDto>>('/api/v1/reports/dashboard', {
      params: { from, to },
    });
    return res.data.data;
  },

  async getProfitAnalytics(
    granularity: 'WEEK' | 'MONTH' | 'YEAR',
    from?: string,
    to?: string
  ): Promise<ProfitAnalyticsDto> {
    const res = await http.get<ApiResponse<ProfitAnalyticsDto>>('/api/v1/reports/profit-analytics', {
      params: { granularity, from, to },
    });
    return res.data.data;
  },

  async reconcileCsv(channelId: string, file: File): Promise<ReconciliationResultDto> {
    const formData = new FormData();
    formData.append('file', file);
    const res = await http.post<ApiResponse<ReconciliationResultDto>>(
      '/api/v1/reconciliation/import',
      formData,
      {
        params: { channelId },
      }
    );
    return res.data.data;
  },
};
