import { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, BarChart3, FileSpreadsheet, TrendingDown, TrendingUp } from 'lucide-react';
import { useDashboardQuery, useReconcileCsvMutation } from './hooks';
import { useChannelsQuery } from '../catalog/hooks';
import type { ReconciliationResultDto } from './types';
import { formatQty, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './DashboardPage.css';

function todayVnIso(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
}

export function DashboardPage() {
  const [fromDate, setFromDate] = useState(todayVnIso);
  const [toDate, setToDate] = useState(todayVnIso);
  const [csvChannelId, setCsvChannelId] = useState('');
  const [csvResult, setCsvResult] = useState<ReconciliationResultDto | null>(null);
  const [csvError, setCsvError] = useState<string | null>(null);

  const dashQuery = useDashboardQuery(fromDate, toDate);
  const channelsQuery = useChannelsQuery(true);
  const reconcileMut = useReconcileCsvMutation();

  const appChannels = (channelsQuery.data ?? []).filter((c) => c.code !== 'DIRECT');

  const handleUploadCsv = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const channelId = csvChannelId || appChannels[0]?.id;
    if (!channelId) return;

    setCsvError(null);
    reconcileMut.mutate(
      { channelId, file },
      {
        onSuccess: (res) => setCsvResult(res),
        onError: (err) => setCsvError(extractErrorMessage(err)),
      }
    );
    e.target.value = '';
  };

  const d = dashQuery.data;

  return (
    <div className="dash-page">
      <div className="dash-header">
        <div>
          <h1 className="dash-title">Tổng kết Doanh thu &amp; Lợi nhuận</h1>
          <p className="dash-subtitle">
            Tính chuẩn theo múi giờ Việt Nam (Asia/Ho_Chi_Minh) · Tất toán ví App không tính trùng doanh thu
          </p>
        </div>

        <div className="dash-date-range">
          <input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="dash-date-input"
          />
          <span style={{ color: 'var(--stone-400)' }}>→</span>
          <input
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="dash-date-input"
          />
        </div>
      </div>

      {dashQuery.isLoading ? (
        <div className="dash-loading">Đang tổng hợp báo cáo...</div>
      ) : dashQuery.isError ? (
        <div className="dash-error-box">{extractErrorMessage(dashQuery.error)}</div>
      ) : d ? (
        <>
          {/* Attention Alert Banner */}
          {(d.paymentAttentionCount > 0 || d.webhookAttentionCount > 0) && (
            <div className="dash-alert-banner">
              <AlertTriangle
                style={{ width: '1.25rem', height: '1.25rem', color: 'var(--amber-600)', flexShrink: 0 }}
                aria-hidden="true"
              />
              <div>
                Có <strong>{d.paymentAttentionCount}</strong> phiên thanh toán và{' '}
                <strong>{d.webhookAttentionCount}</strong> log Webhook cần kiểm tra (về trễ sau rớt mạng / chuyển khoản đúp / lệch tiền).
              </div>
            </div>
          )}

          {/* KPI Cards */}
          <div className="dash-kpi-grid">
            <div className="dash-kpi-card">
              <div className="dash-kpi-label">Doanh thu đơn ({d.paidOrderCount} đơn)</div>
              <div className="dash-kpi-val tabular-nums">{formatVnd(d.grossOrderRevenue)}</div>
              <div className="dash-kpi-sub tabular-nums">
                Chiết khấu sàn: -{formatVnd(d.totalPlatformCommission)}
              </div>
            </div>

            <div className="dash-kpi-card">
              <div className="dash-kpi-label">
                <TrendingUp className="dash-icon-sm" style={{ color: 'var(--emerald-600)' }} aria-hidden="true" />
                Tổng Thu dòng tiền
              </div>
              <div className="dash-kpi-val dash-kpi-val--income tabular-nums">
                {formatVnd(d.totalCashflowIncome)}
              </div>
              <div className="dash-kpi-sub tabular-nums">
                Thực nhận đơn: {formatVnd(d.netOrderRevenue)}
              </div>
            </div>

            <div className="dash-kpi-card">
              <div className="dash-kpi-label">
                <TrendingDown className="dash-icon-sm" style={{ color: 'var(--red-600)' }} aria-hidden="true" />
                Tổng Chi nguyên liệu / VH
              </div>
              <div className="dash-kpi-val dash-kpi-val--expense tabular-nums">
                {formatVnd(d.totalCashflowExpense)}
              </div>
            </div>

            <Link to="/analytics" className="dash-analytics-card">
              <div className="dash-analytics-label">
                <BarChart3 className="dash-icon-sm" aria-hidden="true" />
                Biểu đồ Lợi nhuận
              </div>
              <div className="dash-analytics-cta">Xem Tuần / Tháng / Năm →</div>
              <div className="dash-analytics-sub">Phân tích Thu, Chi &amp; Biên lợi nhuận</div>
            </Link>
          </div>

          <div className="dash-main-grid">
            {/* Revenue by Channel */}
            <div className="dash-card dash-channels-col">
              <h2 className="dash-card-title">Doanh thu theo Kênh bán</h2>
              {d.revenueByChannel.length === 0 ? (
                <p className="dash-empty">Chưa có đơn hoàn tất trong khoảng ngày này.</p>
              ) : (
                <table className="dash-table">
                  <thead>
                    <tr>
                      <th>Kênh</th>
                      <th className="dash-right">Số đơn</th>
                      <th className="dash-right">Doanh thu gộp</th>
                      <th className="dash-right">Thực nhận</th>
                    </tr>
                  </thead>
                  <tbody>
                    {d.revenueByChannel.map((ch) => (
                      <tr key={ch.channelCode}>
                        <td style={{ fontWeight: 500 }}>{ch.channelName}</td>
                        <td className="dash-right tabular-nums">{ch.orderCount}</td>
                        <td className="dash-right tabular-nums">{formatVnd(ch.grossAmount)}</td>
                        <td
                          className="dash-right tabular-nums"
                          style={{ fontWeight: 600, color: 'var(--amber-700)' }}
                        >
                          {formatVnd(ch.netAmount)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>

            {/* Low-Stock Alerts & CSV Reconcile */}
            <div className="dash-side-col">
              <div className="dash-card">
                <h2 className="dash-card-title">Cảnh báo Nguyên liệu &amp; Đồ uống sắp hết</h2>
                {d.lowStockIngredients.length === 0 && d.lowStockProducts.length === 0 ? (
                  <p style={{ fontSize: '0.875rem', color: 'var(--emerald-700)' }}>
                    Tất cả nguyên liệu và mặt hàng đều đủ tồn kho an toàn.
                  </p>
                ) : (
                  <div className="dash-stock-list">
                    {d.lowStockIngredients.map((ing) => (
                      <div key={ing.id} className="dash-stock-item dash-stock-item--red">
                        <span style={{ fontWeight: 600 }}>[NL] {ing.name}</span>
                        <span className="tabular-nums" style={{ fontWeight: 700 }}>
                          Còn {formatQty(ing.currentQty)} / {formatQty(ing.lowStockThreshold)} {ing.unit}
                        </span>
                      </div>
                    ))}
                    {d.lowStockProducts.map((p) => (
                      <div key={p.id} className="dash-stock-item dash-stock-item--amber">
                        <span style={{ fontWeight: 600 }}>[Món] {p.name}</span>
                        <span className="tabular-nums" style={{ fontWeight: 700 }}>
                          Còn {formatQty(p.stockQty)} / {formatQty(p.lowStockThreshold)} {p.unit}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* CSV Reconciliation */}
              {appChannels.length > 0 && (
                <div className="dash-card">
                  <h2 className="dash-card-title">
                    <FileSpreadsheet className="dash-icon-sm" style={{ color: 'var(--amber-600)' }} aria-hidden="true" />
                    Đối soát CSV cuối ngày (Shopee / Grab)
                  </h2>
                  <p style={{ fontSize: '0.75rem', color: 'var(--stone-500)' }}>
                    Định dạng cột CSV: <code>externalOrderCode,grossAmount,netAmount</code>
                  </p>
                  <select
                    value={csvChannelId || appChannels[0]?.id || ''}
                    onChange={(e) => setCsvChannelId(e.target.value)}
                    className="dash-select"
                  >
                    {appChannels.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                  <input
                    type="file"
                    accept=".csv,text/csv"
                    onChange={handleUploadCsv}
                    className="dash-file-input"
                  />
                  {csvError && <p style={{ fontSize: '0.75rem', color: 'var(--red-600)' }}>{csvError}</p>}
                  {csvResult && (
                    <div className="dash-csv-result">
                      <div>
                        Tổng dòng CSV: <strong>{csvResult.totalCsvRows}</strong> · Khớp:{' '}
                        <strong style={{ color: 'var(--emerald-700)' }}>{csvResult.matchedCount}</strong>
                      </div>
                      {csvResult.missingInSystem.length > 0 && (
                        <div style={{ color: 'var(--red-700)' }}>
                          Thiếu trên web: {csvResult.missingInSystem.join(', ')}
                        </div>
                      )}
                      {csvResult.amountMismatches.length > 0 && (
                        <div style={{ color: 'var(--amber-800)' }}>
                          Lệch tiền: {csvResult.amountMismatches.map((m) => m.externalOrderCode).join(', ')}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
