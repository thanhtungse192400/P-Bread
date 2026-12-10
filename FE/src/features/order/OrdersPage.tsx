import { useState } from 'react';
import { QrCode, Search, XCircle } from 'lucide-react';
import {
  useCancelOrderMutation,
  useInitiatePaymentMutation,
  useOrderDetailQuery,
  useOrdersQuery,
} from './hooks';
import type { PaymentAttemptDto } from './types';
import { PayosQrModal } from './PayosQrModal';
import type { OrderPaymentStatus } from '../../lib/commonTypes';
import { formatDateTime, formatQty, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './OrdersPage.css';

const STATUS_BADGE: Record<OrderPaymentStatus, string> = {
  PAID: 'orders-badge--paid',
  PENDING: 'orders-badge--pending',
  EXPIRED: 'orders-badge--expired',
  OVERPAID: 'orders-badge--overpaid',
  CANCELLED: 'orders-badge--cancelled',
};

export function OrdersPage() {
  const [statusFilter, setStatusFilter] = useState<OrderPaymentStatus | ''>('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [selectedOrderId, setSelectedOrderId] = useState<string | null>(null);
  const [qrModalAttempt, setQrModalAttempt] = useState<PaymentAttemptDto | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const ordersQuery = useOrdersQuery({
    paymentStatus: statusFilter || undefined,
    keyword: keyword.trim() || undefined,
    page,
    size: 8,
  });
  const detailQuery = useOrderDetailQuery(selectedOrderId);
  const cancelMut = useCancelOrderMutation();
  const initiatePaymentMut = useInitiatePaymentMutation();

  const handleOpenOrRetryQr = (orderId: string) => {
    setFeedback(null);
    initiatePaymentMut.mutate(
      {
        orderId,
        idempotencyKey: crypto.randomUUID(),
        paymentType: 'BANK_QR',
      },
      {
        onSuccess: (attempt) => setQrModalAttempt(attempt),
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleCancelOrder = (orderId: string, orderCode: string) => {
    const reason = window.prompt(`Nhập lý do hủy & hoàn kho/hoàn quỹ cho đơn ${orderCode}:`, 'Khách yêu cầu hủy');
    if (!reason || !reason.trim()) return;
    setFeedback(null);
    cancelMut.mutate(
      { orderId, reason: reason.trim() },
      {
        onSuccess: () => setFeedback(`Đã hủy đơn ${orderCode} và hoàn tồn/hoàn quỹ thành công.`),
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  return (
    <div className="orders-page">
      <div className="orders-header">
        <div>
          <h1 className="orders-title">Sổ Đơn hàng &amp; Lịch sử Biên lai</h1>
          <p className="orders-subtitle">
            Tra cứu biên lai, tạo lại QR cho đơn hết hạn hoặc hủy đơn hoàn kho/hoàn tiền
          </p>
        </div>

        <div className="orders-filters">
          <div className="orders-search-wrap">
            <Search className="orders-search-icon" aria-hidden="true" />
            <input
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setPage(0);
              }}
              placeholder="Tìm mã BM... / mã Shopee"
              className="orders-search-input"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as OrderPaymentStatus | '');
              setPage(0);
            }}
            className="orders-select"
          >
            <option value="">Mọi trạng thái</option>
            <option value="PAID">Đã thanh toán (PAID)</option>
            <option value="PENDING">Chờ thanh toán (PENDING)</option>
            <option value="EXPIRED">Hết hạn QR (EXPIRED)</option>
            <option value="OVERPAID">Chuyển dư (OVERPAID)</option>
            <option value="CANCELLED">Đã hủy (CANCELLED)</option>
          </select>
        </div>
      </div>

      {feedback && <div className="orders-feedback">{feedback}</div>}

      <div className="orders-grid">
        <div className="orders-list-card">
          {ordersQuery.isLoading ? (
            <p className="orders-empty">Đang tải danh sách biên lai...</p>
          ) : (ordersQuery.data?.items.length ?? 0) === 0 ? (
            <p className="orders-empty">Chưa có biên lai nào khớp bộ lọc.</p>
          ) : (
            <div className="orders-table-wrap">
              <table className="orders-table">
                <thead>
                  <tr>
                    <th>Mã đơn</th>
                    <th>Kênh / Loại TT</th>
                    <th className="orders-th-right">Thực nhận</th>
                    <th>Trạng thái</th>
                    <th className="orders-th-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {ordersQuery.data?.items.map((o) => (
                    <tr
                      key={o.id}
                      onClick={() => setSelectedOrderId(o.id)}
                      className={selectedOrderId === o.id ? 'orders-row--selected' : ''}
                    >
                      <td>
                        <div className="orders-code">{o.orderCode}</div>
                        <div className="orders-meta">
                          {o.externalOrderCode ? `App: ${o.externalOrderCode} · ` : ''}
                          {formatDateTime(o.createdAt)}
                        </div>
                      </td>
                      <td>
                        <div className="orders-channel-name">{o.channelName}</div>
                        <div className="orders-meta">{o.paymentType}</div>
                      </td>
                      <td className="orders-td-right orders-net tabular-nums">
                        {formatVnd(o.netAmount)}
                      </td>
                      <td>
                        <span className={`orders-badge ${STATUS_BADGE[o.paymentStatus]}`}>
                          {o.paymentStatus}
                        </span>
                      </td>
                      <td className="orders-actions-cell" onClick={(e) => e.stopPropagation()}>
                        <div className="orders-actions-group">
                          {(o.paymentStatus === 'PENDING' || o.paymentStatus === 'EXPIRED') && (
                            <button
                              type="button"
                              disabled={initiatePaymentMut.isPending}
                              onClick={() => handleOpenOrRetryQr(o.id)}
                              className="orders-btn-qr"
                            >
                              <QrCode className="orders-icon-xs" aria-hidden="true" />
                              Mở QR
                            </button>
                          )}
                          {o.paymentStatus !== 'CANCELLED' && (
                            <button
                              type="button"
                              disabled={cancelMut.isPending}
                              onClick={() => handleCancelOrder(o.id, o.orderCode)}
                              className="orders-btn-cancel"
                            >
                              <XCircle className="orders-icon-xs" aria-hidden="true" />
                              Hủy
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {ordersQuery.data && ordersQuery.data.totalPages > 1 && (
            <div className="orders-pagination">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="orders-page-btn"
              >
                Trang trước
              </button>
              <span>
                Trang {ordersQuery.data.page + 1} / {ordersQuery.data.totalPages}
              </span>
              <button
                type="button"
                disabled={!ordersQuery.data.hasNext}
                onClick={() => setPage((p) => p + 1)}
                className="orders-page-btn"
              >
                Trang sau
              </button>
            </div>
          )}
        </div>

        {/* Receipt Detail Panel */}
        <div className="orders-detail-card">
          <h2 className="orders-detail-title">Chi tiết Biên lai</h2>
          {!selectedOrderId ? (
            <p className="orders-detail-hint">
              Chọn một đơn bên trái để xem chi tiết món &amp; phiên thanh toán.
            </p>
          ) : detailQuery.isLoading ? (
            <p className="orders-detail-hint">Đang tải chi tiết...</p>
          ) : detailQuery.data ? (
            <div className="orders-detail-body">
              <div className="orders-detail-head">
                <div className="orders-detail-code">{detailQuery.data.orderCode}</div>
                <div className="orders-meta">
                  {detailQuery.data.channelName} · {formatDateTime(detailQuery.data.createdAt)}
                </div>
              </div>

              <div className="orders-detail-items">
                {detailQuery.data.items.map((it) => (
                  <div key={it.id} className="orders-detail-item">
                    <span>
                      {it.productName} × {formatQty(it.quantity)} {it.unit}
                    </span>
                    <span className="tabular-nums" style={{ fontWeight: 500 }}>
                      {formatVnd(it.subtotal)}
                    </span>
                  </div>
                ))}
              </div>

              <div className="orders-detail-totals">
                <div className="orders-detail-subrow">
                  <span>Tổng gộp</span>
                  <span className="tabular-nums">{formatVnd(detailQuery.data.grossAmount)}</span>
                </div>
                <div className="orders-detail-subrow">
                  <span>Chiết khấu ({detailQuery.data.commissionRate}%)</span>
                  <span className="tabular-nums">-{formatVnd(detailQuery.data.commissionFee)}</span>
                </div>
                <div className="orders-detail-netrow">
                  <span>Thực nhận</span>
                  <span className="tabular-nums orders-detail-netval">
                    {formatVnd(detailQuery.data.netAmount)}
                  </span>
                </div>
              </div>

              {detailQuery.data.latestPaymentAttempt && (
                <div className="orders-attempt-box">
                  <div className="orders-attempt-title">
                    Phiên TT: {detailQuery.data.latestPaymentAttempt.status}
                  </div>
                  <div>Mã ref: {detailQuery.data.latestPaymentAttempt.paymentReference}</div>
                  <div>
                    Role người chuyển: <strong>{detailQuery.data.latestPaymentAttempt.payerRole}</strong>
                    {detailQuery.data.latestPaymentAttempt.payerName
                      ? ` (${detailQuery.data.latestPaymentAttempt.payerName})`
                      : ''}
                  </div>
                  {detailQuery.data.latestPaymentAttempt.reconcileStatus !== 'NONE' && (
                    <div className="orders-reconcile">
                      Đối soát: {detailQuery.data.latestPaymentAttempt.reconcileStatus}
                    </div>
                  )}
                </div>
              )}
            </div>
          ) : null}
        </div>
      </div>

      {qrModalAttempt && (
        <PayosQrModal
          initialAttempt={qrModalAttempt}
          onClose={() => setQrModalAttempt(null)}
        />
      )}
    </div>
  );
}
