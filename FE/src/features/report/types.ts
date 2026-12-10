import type { ProductDto } from '../catalog/types';
import type { IngredientDto } from '../ingredient/types';
import type { FundDto } from '../ledger/types';

export interface ChannelRevenueSummaryDto {
  channelCode: string;
  channelName: string;
  orderCount: number;
  grossAmount: number;
  commissionFee: number;
  netAmount: number;
}

export interface DashboardReportDto {
  fromDate: string;
  toDate: string;
  timezone: string;
  paidOrderCount: number;
  grossOrderRevenue: number;
  totalPlatformCommission: number;
  netOrderRevenue: number;
  totalCashflowIncome: number;
  totalCashflowExpense: number;
  estimatedNetProfit: number;
  paymentAttentionCount: number;
  webhookAttentionCount: number;
  funds: FundDto[];
  revenueByChannel: ChannelRevenueSummaryDto[];
  lowStockProducts: ProductDto[];
  lowStockIngredients: IngredientDto[];
}

export interface ProfitBucketDto {
  label: string;
  periodStart: string;
  income: number;
  expense: number;
  profit: number;
  orderCount: number;
}

export interface ProfitAnalyticsDto {
  granularity: 'WEEK' | 'MONTH' | 'YEAR' | string;
  fromDate: string;
  toDate: string;
  timezone: string;
  totalIncome: number;
  totalExpense: number;
  netProfit: number;
  profitMarginPercent: number;
  totalCommission: number;
  totalOrders: number;
  series: ProfitBucketDto[];
}

export interface ReconciliationResultDto {
  channelCode: string;
  totalCsvRows: number;
  matchedCount: number;
  missingInSystem: string[];
  amountMismatches: Array<{
    externalOrderCode: string;
    csvGrossAmount: number;
    systemGrossAmount: number;
    csvNetAmount: number | null;
    systemNetAmount: number;
    reason: string;
  }>;
}
