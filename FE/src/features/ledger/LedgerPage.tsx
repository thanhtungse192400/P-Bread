import { useState } from 'react';
import { ArrowRightLeft, PlusCircle, RotateCcw } from 'lucide-react';
import {
  useCreateLedgerMutation,
  useFundsQuery,
  useLedgerQuery,
  useReverseLedgerMutation,
  useSettleAppWalletMutation,
  useWebhookLogsQuery,
} from './hooks';
import { useProductsQuery } from '../catalog/hooks';
import type { LedgerTxType } from '../../lib/commonTypes';
import { formatDateTime, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './LedgerPage.css';

export function LedgerPage() {
  const fundsQuery = useFundsQuery();
  const productsQuery = useProductsQuery({ page: 0, size: 100 });

  const [view, setView] = useState<'LEDGER' | 'WEBHOOKS'>('LEDGER');
  const [fundFilter, setFundFilter] = useState('');
  const [txTypeFilter, setTxTypeFilter] = useState<LedgerTxType | ''>('');
  const [page, setPage] = useState(0);
  const [whPage, setWhPage] = useState(0);
  const [feedback, setFeedback] = useState<string | null>(null);

  // Manual Income / Expense form
  const [txType, setTxType] = useState<'INCOME' | 'EXPENSE'>('EXPENSE');
  const [fundId, setFundId] = useState('');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [importProductId, setImportProductId] = useState('');
  const [importQty, setImportQty] = useState('');

  // App wallet settlement form
  const [settleSourceId, setSettleSourceId] = useState('');
  const [settleAmount, setSettleAmount] = useState('');
  const [settleRef, setSettleRef] = useState('');

  const ledgerQuery = useLedgerQuery({
    fundId: fundFilter || undefined,
    txType: txTypeFilter || undefined,
    page,
    size: 8,
  });
  const webhooksQuery = useWebhookLogsQuery({ page: whPage, size: 8 });

  const createLedgerMut = useCreateLedgerMutation();
  const settleMut = useSettleAppWalletMutation();
  const reverseMut = useReverseLedgerMutation();

  const funds = fundsQuery.data ?? [];
  const appWallets = funds.filter((f) => f.fundType === 'APP_WALLET');

  const handleCreateLedger = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const chosenFund = fundId || funds[0]?.id;
    if (!chosenFund) return;

    const importItems =
      txType === 'EXPENSE' && importProductId && Number(importQty) > 0
        ? [{ productId: importProductId, quantity: Number(importQty) }]
        : undefined;

    createLedgerMut.mutate(
      {
        txType,
        fundId: chosenFund,
        amount: Number(amount),
        description,
        importItems,
      },
      {
        onSuccess: () => {
          setAmount('');
          setDescription('');
          setImportProductId('');
          setImportQty('');
          setFeedback('Đã ghi sổ Thu/Chi & cập nhật số dư quỹ.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleSettle = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const chosenWallet = settleSourceId || appWallets[0]?.id;
    if (!chosenWallet) return;

    settleMut.mutate(
      {
        sourceFundId: chosenWallet,
        amount: Number(settleAmount),
        externalRefId: settleRef.trim() || undefined,
      },
      {
        onSuccess: () => {
          setSettleAmount('');
          setSettleRef('');
          setFeedback('Đã tất toán từ Ví App sang Quỹ Ngân hàng (không tính trùng doanh thu).');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  return (
    <div className="ledger-page">
      <div className="ledger-header">
        <div>
          <h1 className="ledger-title">Sổ Thu/Chi &amp; Quản lý 3 Quỹ</h1>
        </div>

        <div className="ledger-tabs">
          <button
            type="button"
            onClick={() => setView('LEDGER')}
            className={`ledger-tab-btn ${view === 'LEDGER' ? 'ledger-tab-btn--active' : ''}`}
          >
            Sổ cái Thu/Chi
          </button>
          <button
            type="button"
            onClick={() => setView('WEBHOOKS')}
            className={`ledger-tab-btn ${view === 'WEBHOOKS' ? 'ledger-tab-btn--active' : ''}`}
          >
            Lịch Sử Thanh Toán Chuyển Khoản Nếu Rớt Mạng
          </button>
        </div>
      </div>

      {/* 3-Fund Balance Cards */}
      <div className="ledger-funds-grid">
        {funds.map((f) => (
          <div key={f.id} className="ledger-fund-card">
            <div className="ledger-fund-top">
              <span className="ledger-fund-type">{f.fundType}</span>
              <span className="ledger-fund-code">{f.code}</span>
            </div>
            <div className="ledger-fund-body">
              <div className="ledger-fund-name">{f.name}</div>
              <div className="ledger-fund-balance tabular-nums">{formatVnd(f.balance)}</div>
            </div>
          </div>
        ))}
      </div>

      {feedback && <div className="ledger-feedback">{feedback}</div>}

      {view === 'LEDGER' ? (
        <div className="ledger-grid">
          <div className="ledger-side-col">
            {/* Create Manual Income / Expense */}
            <form onSubmit={handleCreateLedger} className="ledger-card">
              <h2 className="ledger-card-title">
                <PlusCircle className="ledger-icon-sm" aria-hidden="true" />
                Ghi phiếu Thu / Chi mới
              </h2>

              <div className="ledger-type-grid">
                <button
                  type="button"
                  onClick={() => setTxType('EXPENSE')}
                  className={`ledger-type-btn ${
                    txType === 'EXPENSE' ? 'ledger-type-btn--expense' : ''
                  }`}
                >
                  Phiếu Chi (Tiền ra)
                </button>
                <button
                  type="button"
                  onClick={() => setTxType('INCOME')}
                  className={`ledger-type-btn ${
                    txType === 'INCOME' ? 'ledger-type-btn--income' : ''
                  }`}
                >
                  Phiếu Thu (Tiền vào)
                </button>
              </div>

              <div>
                <label className="ledger-label">Quỹ thực hiện</label>
                <select
                  value={fundId || funds[0]?.id || ''}
                  onChange={(e) => setFundId(e.target.value)}
                  className="ledger-select"
                >
                  {funds.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.name} ({formatVnd(f.balance)})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="ledger-label">Số tiền (₫)</label>
                <input
                  type="number"
                  min={1}
                  required
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="150000"
                  className="ledger-input tabular-nums"
                />
              </div>

              <div>
                <label className="ledger-label">Nội dung</label>
                <input
                  required
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Chi mua 150 vỏ bánh / 5kg thịt"
                  className="ledger-input"
                />
              </div>

              {txType === 'EXPENSE' && (
                <div className="ledger-import-box">
                  <div className="ledger-import-title">
                    Gắn kèm hàng nhập tự cộng kho (tùy chọn)
                  </div>
                  <select
                    value={importProductId}
                    onChange={(e) => setImportProductId(e.target.value)}
                    className="ledger-select-sm"
                  >
                    <option value="">-- Không gắn mặt hàng --</option>
                    {(productsQuery.data?.items ?? []).map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name} ({p.unit})
                      </option>
                    ))}
                  </select>
                  {importProductId && (
                    <input
                      type="number"
                      step="0.001"
                      min="0.001"
                      value={importQty}
                      onChange={(e) => setImportQty(e.target.value)}
                      placeholder="Số lượng nhập thêm"
                      className="ledger-input-sm tabular-nums"
                    />
                  )}
                </div>
              )}

              <button
                type="submit"
                disabled={createLedgerMut.isPending}
                className="ledger-btn-primary"
              >
                {createLedgerMut.isPending ? 'Đang ghi sổ...' : 'Lưu vào sổ quỹ'}
              </button>
            </form>

            {/* Settle App Wallet -> Bank */}
            {appWallets.length > 0 && (
              <form onSubmit={handleSettle} className="ledger-card">
                <h2 className="ledger-card-title">
                  <ArrowRightLeft className="ledger-icon-sm" aria-hidden="true" />
                  Tất toán Ví App về Ngân hàng
                </h2>
                <select
                  value={settleSourceId || appWallets[0]?.id || ''}
                  onChange={(e) => setSettleSourceId(e.target.value)}
                  className="ledger-select"
                >
                  {appWallets.map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.name} ({formatVnd(w.balance)})
                    </option>
                  ))}
                </select>
                <input
                  type="number"
                  min={1}
                  required
                  value={settleAmount}
                  onChange={(e) => setSettleAmount(e.target.value)}
                  placeholder="Số tiền sàn chuyển về NH (₫)"
                  className="ledger-input tabular-nums"
                />
                <input
                  value={settleRef}
                  onChange={(e) => setSettleRef(e.target.value)}
                  placeholder="Mã GD sao kê NH (chống trùng, tùy chọn)"
                  className="ledger-input"
                />
                <button
                  type="submit"
                  disabled={settleMut.isPending}
                  className="ledger-btn-dark"
                >
                  Xác nhận Tất toán
                </button>
              </form>
            )}
          </div>

          {/* Ledger Table */}
          <div className="ledger-card ledger-main-col">
            <div className="ledger-table-head-bar">
              <h2 className="ledger-card-title">Nhật ký Biến động Sổ cái</h2>
              <div className="ledger-filter-row">
                <select
                  value={fundFilter}
                  onChange={(e) => {
                    setFundFilter(e.target.value);
                    setPage(0);
                  }}
                  className="ledger-filter-select"
                >
                  <option value="">Tất cả quỹ</option>
                  {funds.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.name}
                    </option>
                  ))}
                </select>
                <select
                  value={txTypeFilter}
                  onChange={(e) => {
                    setTxTypeFilter(e.target.value as LedgerTxType | '');
                    setPage(0);
                  }}
                  className="ledger-filter-select"
                >
                  <option value="">Mọi loại bút toán</option>
                  <option value="INCOME">Thu (INCOME)</option>
                  <option value="EXPENSE">Chi (EXPENSE)</option>
                  <option value="TRANSFER_SETTLEMENT">Tất toán App</option>
                  <option value="REFUND_REVERSAL">Hoàn/Đảo bút toán</option>
                </select>
              </div>
            </div>

            {ledgerQuery.isLoading ? (
              <p className="ledger-empty">Đang tải sổ cái...</p>
            ) : (ledgerQuery.data?.items.length ?? 0) === 0 ? (
              <p className="ledger-empty">Chưa có giao dịch thu/chi nào.</p>
            ) : (
              <div className="ledger-table-wrap">
                <table className="ledger-table">
                  <thead>
                    <tr>
                      <th>Mã / Thời gian</th>
                      <th>Quỹ &amp; Nội dung</th>
                      <th className="ledger-right">Số tiền</th>
                      <th className="ledger-right">Dư sau GD</th>
                      <th className="ledger-right">Đảo</th>
                    </tr>
                  </thead>
                  <tbody>
                    {ledgerQuery.data?.items.map((tx) => {
                      const isPositive = tx.txType === 'INCOME';
                      const isNegative = tx.txType === 'EXPENSE' || tx.txType === 'REFUND_REVERSAL';
                      return (
                        <tr key={tx.id}>
                          <td className="ledger-nowrap">
                            <div className="ledger-tx-code">{tx.txCode}</div>
                            <div className="ledger-tx-time">{formatDateTime(tx.occurredAt)}</div>
                          </td>
                          <td>
                            <div className="ledger-tx-fund">
                              {tx.fundName}
                              {tx.targetFundCode ? ` → ${tx.targetFundCode}` : ''}
                            </div>
                            <div className="ledger-tx-desc">{tx.description}</div>
                          </td>
                          <td
                            className={`ledger-right ledger-nowrap tabular-nums ${
                              isPositive
                                ? 'ledger-amt-pos'
                                : isNegative
                                  ? 'ledger-amt-neg'
                                  : 'ledger-amt-xfer'
                            }`}
                          >
                            {isPositive ? '+' : isNegative ? '-' : '⇄'}
                            {formatVnd(tx.amount)}
                          </td>
                          <td className="ledger-right ledger-nowrap ledger-balance-after tabular-nums">
                            {formatVnd(tx.balanceAfter)}
                          </td>
                          <td className="ledger-right ledger-nowrap">
                            {!tx.orderId &&
                              (tx.txType === 'INCOME' || tx.txType === 'EXPENSE') && (
                                <button
                                  type="button"
                                  title="Đảo bút toán thủ công"
                                  disabled={reverseMut.isPending}
                                  onClick={() => {
                                    if (window.confirm(`Đảo bút toán ${tx.txCode}?`)) {
                                      reverseMut.mutate({ id: tx.id });
                                    }
                                  }}
                                  className="ledger-reverse-btn"
                                >
                                  <RotateCcw className="ledger-icon-xs" aria-hidden="true" />
                                </button>
                              )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            {ledgerQuery.data && ledgerQuery.data.totalPages > 1 && (
              <div className="ledger-pagination">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="ledger-page-btn"
                >
                  Trang trước
                </button>
                <span>
                  Trang {ledgerQuery.data.page + 1} / {ledgerQuery.data.totalPages}
                </span>
                <button
                  type="button"
                  disabled={!ledgerQuery.data.hasNext}
                  onClick={() => setPage((p) => p + 1)}
                  className="ledger-page-btn"
                >
                  Trang sau
                </button>
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="ledger-card">
          <h2 className="ledger-card-title">
            Nhật ký Webhook PayOS (Tự động bắt biến động, về trễ rớt mạng &amp; chống chuyển đúp)
          </h2>
          {(webhooksQuery.data?.items.length ?? 0) === 0 ? (
            <p className="ledger-empty">Chưa có callback Webhook nào từ PayOS.</p>
          ) : (
            <div className="ledger-table-wrap">
              <table className="ledger-table">
                <thead>
                  <tr>
                    <th>Thời gian</th>
                    <th>Mã GD Ngân hàng</th>
                    <th>Nội dung CK</th>
                    <th className="ledger-right">Số tiền</th>
                    <th>Kết quả xử lý</th>
                  </tr>
                </thead>
                <tbody>
                  {webhooksQuery.data?.items.map((w) => (
                    <tr key={w.id}>
                      <td className="ledger-tx-time ledger-nowrap">
                        {formatDateTime(w.receivedAt)}
                      </td>
                      <td className="ledger-tx-code ledger-nowrap">{w.providerTxId}</td>
                      <td>{w.transferContent}</td>
                      <td className="ledger-right ledger-nowrap tabular-nums" style={{ fontWeight: 600 }}>
                        {formatVnd(w.transferAmount)}
                      </td>
                      <td className="ledger-nowrap">
                        <span className="ledger-wh-badge">{w.processStatus}</span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {webhooksQuery.data && webhooksQuery.data.totalPages > 1 && (
            <div className="ledger-pagination">
              <button
                type="button"
                disabled={whPage === 0}
                onClick={() => setWhPage((p) => Math.max(0, p - 1))}
                className="ledger-page-btn"
              >
                Trang trước
              </button>
              <button
                type="button"
                disabled={!webhooksQuery.data.hasNext}
                onClick={() => setWhPage((p) => p + 1)}
                className="ledger-page-btn"
              >
                Trang sau
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
