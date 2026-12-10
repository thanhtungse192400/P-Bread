import { useMemo, useState } from 'react';
import { BarChart3, TrendingDown, TrendingUp } from 'lucide-react';
import { useProfitAnalyticsQuery } from './hooks';
import { formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './ProfitAnalyticsPage.css';

export function ProfitAnalyticsPage() {
  const [granularity, setGranularity] = useState<'WEEK' | 'MONTH' | 'YEAR'>('WEEK');
  const [customRange, setCustomRange] = useState(false);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');

  const query = useProfitAnalyticsQuery(
    granularity,
    customRange && fromDate ? fromDate : undefined,
    customRange && toDate ? toDate : undefined
  );

  const data = query.data;

  const maxBarValue = useMemo(() => {
    if (!data || data.series.length === 0) return 1;
    const peak = Math.max(
      ...data.series.map((b) => Math.max(b.income, b.expense, Math.abs(b.profit)))
    );
    return peak > 0 ? peak : 1;
  }, [data]);

  return (
    <div className="profit-page">
      <div className="profit-header">
        <div>
          <h1 className="profit-title">
            <BarChart3 className="profit-title-icon" aria-hidden="true" />
            Biểu đồ Lợi nhuận &amp; Dòng tiền
          </h1>
          <p className="profit-subtitle">
            Theo dõi Thu, Chi và Lợi nhuận ròng theo Tuần, Tháng, Năm hoặc khoảng ngày tùy chọn
          </p>
        </div>

        <div className="profit-controls">
          <div className="profit-tabs">
            {(
              [
                { key: 'WEEK', label: 'Tuần (7 ngày)' },
                { key: 'MONTH', label: 'Tháng (30 ngày)' },
                { key: 'YEAR', label: 'Năm (12 tháng)' },
              ] as const
            ).map((opt) => (
              <button
                key={opt.key}
                type="button"
                onClick={() => {
                  setGranularity(opt.key);
                  setCustomRange(false);
                }}
                className={`profit-tab-btn ${
                  !customRange && granularity === opt.key ? 'profit-tab-btn--active' : ''
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={() => setCustomRange((v) => !v)}
            className={`profit-custom-btn ${customRange ? 'profit-custom-btn--active' : ''}`}
          >
            Tùy chọn ngày
          </button>
        </div>
      </div>

      {customRange && (
        <div className="profit-range-bar">
          <span style={{ fontSize: '0.875rem', fontWeight: 600, color: 'var(--stone-700)' }}>
            Khoảng ngày:
          </span>
          <input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="profit-date-input"
          />
          <span style={{ color: 'var(--stone-400)' }}>→</span>
          <input
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="profit-date-input"
          />
        </div>
      )}

      {query.isLoading ? (
        <div className="profit-loading">Đang tổng hợp biểu đồ...</div>
      ) : query.isError ? (
        <div className="profit-error">{extractErrorMessage(query.error)}</div>
      ) : data ? (
        <>
          {/* Summary KPIs */}
          <div className="profit-kpi-grid">
            <div className="profit-kpi-card">
              <div className="profit-kpi-label">
                <TrendingUp className="profit-icon-sm" style={{ color: 'var(--emerald-600)' }} aria-hidden="true" />
                Tổng Thu ({data.totalOrders} đơn)
              </div>
              <div className="profit-kpi-val profit-kpi-val--income tabular-nums">
                {formatVnd(data.totalIncome)}
              </div>
            </div>

            <div className="profit-kpi-card">
              <div className="profit-kpi-label">
                <TrendingDown className="profit-icon-sm" style={{ color: 'var(--red-600)' }} aria-hidden="true" />
                Tổng Chi
              </div>
              <div className="profit-kpi-val profit-kpi-val--expense tabular-nums">
                {formatVnd(data.totalExpense)}
              </div>
            </div>

            <div className="profit-kpi-card profit-kpi-card--highlight">
              <div className="profit-kpi-label">Lợi nhuận ròng</div>
              <div className="profit-kpi-val tabular-nums">{formatVnd(data.netProfit)}</div>
            </div>

            <div className="profit-kpi-card">
              <div className="profit-kpi-label">Biên lợi nhuận</div>
              <div className="profit-kpi-val tabular-nums">{data.profitMarginPercent}%</div>
              <div className="profit-kpi-sub tabular-nums">
                Chiết khấu sàn: {formatVnd(data.totalCommission)}
              </div>
            </div>
          </div>

          {/* Bar Chart (Thu vs Chi) */}
          <div className="profit-card">
            <div className="profit-chart-head">
              <h2 className="profit-card-title">
                Biểu đồ Thu / Chi ({data.fromDate} → {data.toDate})
              </h2>
              <div className="profit-legend">
                <span className="profit-legend-item">
                  <span className="profit-dot profit-dot--inc" /> Thu
                </span>
                <span className="profit-legend-item">
                  <span className="profit-dot profit-dot--exp" /> Chi
                </span>
              </div>
            </div>

            <div className="profit-chart-scroll">
              <div className="profit-chart-bars">
                {data.series.map((b) => {
                  const incPct = Math.round((b.income / maxBarValue) * 100);
                  const expPct = Math.round((b.expense / maxBarValue) * 100);
                  return (
                    <div
                      key={b.periodStart}
                      className="profit-bar-col"
                      title={`${b.label}: Thu ${formatVnd(b.income)} | Chi ${formatVnd(b.expense)} | Lãi ${formatVnd(b.profit)}`}
                    >
                      <div className="profit-bar-pair">
                        <div
                          className="profit-bar-inc"
                          style={{ height: `${b.income > 0 ? Math.max(incPct, 4) : 0}%` }}
                        />
                        <div
                          className="profit-bar-exp"
                          style={{ height: `${b.expense > 0 ? Math.max(expPct, 4) : 0}%` }}
                        />
                      </div>
                      <span className="profit-bar-label">{b.label}</span>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>

          {/* Detailed Period Table */}
          <div className="profit-card">
            <h2 className="profit-card-title">Bảng số liệu chi tiết</h2>
            <div className="profit-table-wrap">
              <table className="profit-table">
                <thead>
                  <tr>
                    <th>Kỳ</th>
                    <th className="profit-right">Số đơn</th>
                    <th className="profit-right">Tổng Thu</th>
                    <th className="profit-right">Tổng Chi</th>
                    <th className="profit-right">Lợi nhuận</th>
                  </tr>
                </thead>
                <tbody>
                  {data.series.map((b) => (
                    <tr key={b.periodStart}>
                      <td style={{ fontWeight: 500, color: 'var(--stone-900)' }}>{b.label}</td>
                      <td className="profit-right tabular-nums">{b.orderCount}</td>
                      <td
                        className="profit-right tabular-nums"
                        style={{ color: 'var(--emerald-700)', fontWeight: 600 }}
                      >
                        {formatVnd(b.income)}
                      </td>
                      <td
                        className="profit-right tabular-nums"
                        style={{ color: 'var(--red-600)', fontWeight: 600 }}
                      >
                        {formatVnd(b.expense)}
                      </td>
                      <td
                        className="profit-right tabular-nums"
                        style={{
                          fontWeight: 700,
                          color: b.profit >= 0 ? 'var(--stone-900)' : 'var(--red-700)',
                        }}
                      >
                        {formatVnd(b.profit)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
