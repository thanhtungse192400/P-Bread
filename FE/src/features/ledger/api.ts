import { http } from '../../lib/http';
import type { ApiResponse, LedgerTxType, PageResponse, WebhookProcessStatus } from '../../lib/commonTypes';
import type {
  CreateLedgerPayload,
  FundDto,
  LedgerTxDto,
  SettleAppWalletPayload,
  WebhookLogDto,
} from './types';

export const ledgerApi = {
  async listFunds(): Promise<FundDto[]> {
    const res = await http.get<ApiResponse<FundDto[]>>('/api/v1/funds');
    return res.data.data;
  },

  async settleAppWallet(payload: SettleAppWalletPayload): Promise<LedgerTxDto> {
    const res = await http.post<ApiResponse<LedgerTxDto>>('/api/v1/funds/settle', payload);
    return res.data.data;
  },

  async listLedger(params: {
    fundId?: string;
    txType?: LedgerTxType;
    page?: number;
    size?: number;
  }): Promise<PageResponse<LedgerTxDto>> {
    const res = await http.get<ApiResponse<PageResponse<LedgerTxDto>>>('/api/v1/ledger', { params });
    return res.data.data;
  },

  async createLedger(payload: CreateLedgerPayload): Promise<LedgerTxDto> {
    const res = await http.post<ApiResponse<LedgerTxDto>>('/api/v1/ledger', payload);
    return res.data.data;
  },

  async reverseLedger(id: string, reason?: string): Promise<LedgerTxDto> {
    const res = await http.delete<ApiResponse<LedgerTxDto>>(`/api/v1/ledger/${id}`, {
      params: { reason },
    });
    return res.data.data;
  },

  async listWebhookLogs(params: {
    processStatus?: WebhookProcessStatus;
    page?: number;
    size?: number;
  }): Promise<PageResponse<WebhookLogDto>> {
    const res = await http.get<ApiResponse<PageResponse<WebhookLogDto>>>('/api/v1/webhooks/logs', {
      params,
    });
    return res.data.data;
  },
};
