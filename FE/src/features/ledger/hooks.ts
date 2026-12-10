import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ledgerApi } from './api';
import type { LedgerTxType, WebhookProcessStatus } from '../../lib/commonTypes';
import type { CreateLedgerPayload, SettleAppWalletPayload } from './types';

export function useFundsQuery() {
  return useQuery({
    queryKey: ['funds'],
    queryFn: ledgerApi.listFunds,
  });
}

export function useLedgerQuery(params: {
  fundId?: string;
  txType?: LedgerTxType;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['ledger', params],
    queryFn: () => ledgerApi.listLedger(params),
  });
}

export function useWebhookLogsQuery(params: {
  processStatus?: WebhookProcessStatus;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['webhook-logs', params],
    queryFn: () => ledgerApi.listWebhookLogs(params),
  });
}

export function useCreateLedgerMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateLedgerPayload) => ledgerApi.createLedger(payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['products'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useSettleAppWalletMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: SettleAppWalletPayload) => ledgerApi.settleAppWallet(payload),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}

export function useReverseLedgerMutation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason }: { id: string; reason?: string }) =>
      ledgerApi.reverseLedger(id, reason),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['ledger'] });
      void qc.invalidateQueries({ queryKey: ['funds'] });
      void qc.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
}
