import { useState } from 'react';
import { AlertTriangle, ClipboardCheck, History, PackagePlus, Plus } from 'lucide-react';
import {
  useCreateIngredientMutation,
  useImportIngredientMutation,
  useIngredientMovementsQuery,
  useIngredientsQuery,
  useRecordIngredientUsageMutation,
  useStockCountIngredientMutation,
} from './hooks';
import type { IngredientDto } from './types';
import { useCategoriesQuery } from '../catalog/hooks';
import { useFundsQuery } from '../ledger/hooks';
import { formatDateTime, formatQty, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './IngredientsPage.css';

export function IngredientsPage() {
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [feedback, setFeedback] = useState<string | null>(null);

  // Create new ingredient + optional initial purchase expense
  const [categoryId, setCategoryId] = useState('');
  const [name, setName] = useState('');
  const [unit, setUnit] = useState('kg');
  const [threshold, setThreshold] = useState('2');
  const [initQty, setInitQty] = useState('10');
  const [initTotalCost, setInitTotalCost] = useState('1000000');
  const [recordExpense, setRecordExpense] = useState(true);
  const [fundId, setFundId] = useState('');
  const [note, setNote] = useState('');

  // Import batch modal
  const [importTarget, setImportTarget] = useState<IngredientDto | null>(null);
  const [batchQty, setBatchQty] = useState('10');
  const [batchCost, setBatchCost] = useState('1000000');
  const [batchRecordExpense, setBatchRecordExpense] = useState(true);
  const [batchFundId, setBatchFundId] = useState('');
  const [batchNote, setBatchNote] = useState('');

  // Stock count / Usage modal
  const [countTarget, setCountTarget] = useState<IngredientDto | null>(null);
  const [countMode, setCountMode] = useState<'STOCK_COUNT' | 'USAGE' | 'WASTE'>('STOCK_COUNT');
  const [countValue, setCountValue] = useState('');
  const [countNote, setCountNote] = useState('');

  // Movement history modal
  const [historyTarget, setHistoryTarget] = useState<IngredientDto | null>(null);
  const [historyPage, setHistoryPage] = useState(0);

  const categoriesQuery = useCategoriesQuery('INGREDIENT', true);
  const fundsQuery = useFundsQuery();
  const ingredientsQuery = useIngredientsQuery({
    keyword: keyword.trim() || undefined,
    page,
    size: 8,
  });
  const movementsQuery = useIngredientMovementsQuery(historyTarget?.id ?? null, historyPage);

  const createMut = useCreateIngredientMutation();
  const importMut = useImportIngredientMutation();
  const stockCountMut = useStockCountIngredientMutation();
  const usageMut = useRecordIngredientUsageMutation();

  const ingCategories = categoriesQuery.data ?? [];
  const cashBankFunds = (fundsQuery.data ?? []).filter((f) => f.fundType !== 'APP_WALLET');

  const previewUnitCost =
    Number(initQty) > 0 && Number(initTotalCost) > 0
      ? Math.round(Number(initTotalCost) / Number(initQty))
      : 0;

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const chosenCat = categoryId || ingCategories[0]?.id;
    if (!chosenCat) {
      setFeedback('Vui lòng tạo Danh mục loại Nguyên liệu (INGREDIENT) ở mục Thực đơn -> Danh mục trước.');
      return;
    }
    const chosenFund = fundId || cashBankFunds[0]?.id;

    createMut.mutate(
      {
        categoryId: chosenCat,
        name,
        unit,
        lowStockThreshold: Number(threshold) || 0,
        initialQuantity: Number(initQty) || 0,
        totalCost: Number(initTotalCost) || 0,
        recordExpense,
        fundId: recordExpense ? chosenFund : undefined,
        note: note.trim() || undefined,
      },
      {
        onSuccess: () => {
          setName('');
          setNote('');
          setFeedback(
            recordExpense
              ? 'Đã thêm nguyên liệu và tự động ghi phiếu Chi vào Sổ quỹ!'
              : 'Đã thêm nguyên liệu mới.'
          );
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleImportBatch = (e: React.FormEvent) => {
    e.preventDefault();
    if (!importTarget) return;
    setFeedback(null);
    const chosenFund = batchFundId || cashBankFunds[0]?.id;

    importMut.mutate(
      {
        ingredientId: importTarget.id,
        payload: {
          quantity: Number(batchQty),
          totalCost: Number(batchCost) || 0,
          recordExpense: batchRecordExpense,
          fundId: batchRecordExpense ? chosenFund : undefined,
          note: batchNote.trim() || undefined,
        },
      },
      {
        onSuccess: () => {
          setImportTarget(null);
          setBatchNote('');
          setFeedback(
            batchRecordExpense
              ? 'Đã nhập thêm nguyên liệu và tự động trừ Sổ quỹ!'
              : 'Đã nhập thêm số lượng nguyên liệu.'
          );
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleCountOrUsage = (e: React.FormEvent) => {
    e.preventDefault();
    if (!countTarget) return;
    setFeedback(null);

    if (countMode === 'STOCK_COUNT') {
      stockCountMut.mutate(
        {
          ingredientId: countTarget.id,
          payload: {
            actualRemainingQty: Number(countValue),
            note: countNote.trim() || undefined,
          },
        },
        {
          onSuccess: () => {
            setCountTarget(null);
            setCountNote('');
            setFeedback('Đã cập nhật kiểm kê cuối ngày và tự tính lượng đã dùng.');
          },
          onError: (err) => setFeedback(extractErrorMessage(err)),
        }
      );
      return;
    }

    usageMut.mutate(
      {
        ingredientId: countTarget.id,
        payload: {
          movementType: countMode,
          quantity: Number(countValue),
          note: countNote.trim() || undefined,
        },
      },
      {
        onSuccess: () => {
          setCountTarget(null);
          setCountNote('');
          setFeedback('Đã ghi nhận xuất dùng / hao hụt nguyên liệu.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  return (
    <div className="ing-page">
      <div>
        <h1 className="ing-title">Quản lý Nguyên liệu &amp; Nhập hàng</h1>
        <p className="ing-subtitle">
          Nhập mua thịt, vỏ bánh, pate và kiểm kê lượng dùng mỗi ngày
        </p>
      </div>

      {feedback && <div className="ing-feedback">{feedback}</div>}

      <div className="ing-grid">
        {/* Form Nhập Nguyên liệu mới */}
        <form onSubmit={handleCreate} className="ing-card ing-form-card">
          <h2 className="ing-card-title">
            <Plus className="ing-icon-sm" aria-hidden="true" />
            Thêm &amp; Nhập mua Nguyên liệu
          </h2>

          <div>
            <label className="ing-label">Danh mục nguyên liệu</label>
            <select
              value={categoryId || ingCategories[0]?.id || ''}
              onChange={(e) => setCategoryId(e.target.value)}
              className="ing-select"
            >
              {ingCategories.length === 0 && (
                <option value="">-- Tạo danh mục INGREDIENT ở mục Thực đơn --</option>
              )}
              {ingCategories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          <div className="ing-three-col">
            <div className="ing-span-2">
              <label className="ing-label">Tên nguyên liệu</label>
              <input
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Thịt Kebab"
                className="ing-input"
              />
            </div>
            <div>
              <label className="ing-label">Đơn vị</label>
              <input
                required
                value={unit}
                onChange={(e) => setUnit(e.target.value)}
                placeholder="kg / cây"
                className="ing-input"
              />
            </div>
          </div>

          <div className="ing-unit-pills">
            {['kg', 'cây', 'ổ', 'quả', 'gói'].map((u) => (
              <button
                key={u}
                type="button"
                onClick={() => setUnit(u)}
                className={`ing-unit-btn ${unit === u ? 'ing-unit-btn--active' : ''}`}
              >
                {u}
              </button>
            ))}
          </div>

          <div className="ing-two-col">
            <div>
              <label className="ing-label">Số lượng nhập</label>
              <input
                type="number"
                step="0.001"
                min={0}
                value={initQty}
                onChange={(e) => setInitQty(e.target.value)}
                className="ing-input ing-input--lg tabular-nums"
              />
            </div>
            <div>
              <label className="ing-label">Ngưỡng báo hết</label>
              <input
                type="number"
                step="0.001"
                min={0}
                value={threshold}
                onChange={(e) => setThreshold(e.target.value)}
                className="ing-input ing-input--lg tabular-nums"
              />
            </div>
          </div>

          <div>
            <label className="ing-label">Tổng tiền chi (nhập số liền)</label>
            <input
              type="number"
              min={0}
              value={initTotalCost}
              onChange={(e) => setInitTotalCost(e.target.value)}
              className="ing-input ing-input--bold tabular-nums"
            />
            <div className="ing-cost-preview">
              <span className="ing-cost-total tabular-nums">
                {formatVnd(Number(initTotalCost) || 0)}
              </span>
              {previewUnitCost > 0 && (
                <span className="ing-cost-unit tabular-nums">
                  ≈ {formatVnd(previewUnitCost)}/{unit}
                </span>
              )}
            </div>
          </div>

          <div className="ing-expense-box">
            <label className="ing-checkbox-label">
              <input
                type="checkbox"
                checked={recordExpense}
                onChange={(e) => setRecordExpense(e.target.checked)}
                className="ing-checkbox"
              />
              Ghi vào Sổ Chi tiêu
            </label>
            {recordExpense && (
              <select
                value={fundId || cashBankFunds[0]?.id || ''}
                onChange={(e) => setFundId(e.target.value)}
                className="ing-select--sm"
              >
                {cashBankFunds.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.name} ({formatVnd(f.balance)})
                  </option>
                ))}
              </select>
            )}
          </div>

          <input
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Ghi chú nguồn nhập (tùy chọn)"
            className="ing-input"
          />

          <button type="submit" disabled={createMut.isPending} className="ing-submit-btn">
            {createMut.isPending ? 'Đang lưu...' : 'Lưu nguyên liệu'}
          </button>
        </form>

        {/* Bảng Danh sách Nguyên liệu */}
        <div className="ing-card ing-list-card">
          <div className="ing-table-bar">
            <h2 className="ing-card-title">Sổ Theo dõi Nguyên liệu</h2>
            <input
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setPage(0);
              }}
              placeholder="Tìm tên nguyên liệu..."
              className="ing-search-input"
            />
          </div>

          {ingredientsQuery.isLoading ? (
            <p className="ing-empty">Đang tải nguyên liệu...</p>
          ) : (ingredientsQuery.data?.items.length ?? 0) === 0 ? (
            <p className="ing-empty">
              Chưa có nguyên liệu nào. Hãy nhập nguyên liệu đầu tiên ở khung bên trái.
            </p>
          ) : (
            <div className="ing-table-wrap">
              <table className="ing-table">
                <thead>
                  <tr>
                    <th>Nguyên liệu</th>
                    <th className="ing-right">Còn lại</th>
                    <th className="ing-right">Nhập / Dùng</th>
                    <th className="ing-right">Tổng đã chi</th>
                    <th className="ing-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {ingredientsQuery.data?.items.map((ing) => (
                    <tr key={ing.id}>
                      <td>
                        <div className="ing-name-row">
                          <span>{ing.name}</span>
                          {ing.lowStock && (
                            <span className="ing-low-badge">
                              <AlertTriangle style={{ width: '0.75rem', height: '0.75rem' }} aria-hidden="true" />
                              Sắp hết
                            </span>
                          )}
                        </div>
                        <div className="ing-meta">
                          {ing.categoryName} · {formatVnd(ing.lastUnitCost)}/{ing.unit}
                        </div>
                      </td>
                      <td className="ing-right tabular-nums" style={{ fontWeight: 700 }}>
                        {formatQty(ing.currentQty)} {ing.unit}
                      </td>
                      <td className="ing-right ing-qty-sub tabular-nums">
                        <div>Nhập: {formatQty(ing.totalImportedQty)} {ing.unit}</div>
                        <div>Dùng: {formatQty(ing.totalUsedQty)} {ing.unit}</div>
                      </td>
                      <td className="ing-right ing-spent tabular-nums">
                        {formatVnd(ing.totalSpentAmount)}
                      </td>
                      <td className="ing-right">
                        <div className="ing-actions">
                          <button
                            type="button"
                            onClick={() => {
                              setImportTarget(ing);
                              setBatchQty('10');
                              setBatchCost(String(Math.round(ing.lastUnitCost * 10)));
                              setBatchRecordExpense(true);
                            }}
                            className="ing-btn-import"
                          >
                            <PackagePlus className="ing-icon-xs" aria-hidden="true" />
                            Nhập
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setCountTarget(ing);
                              setCountMode('STOCK_COUNT');
                              setCountValue(String(ing.currentQty));
                            }}
                            className="ing-btn-outline"
                          >
                            <ClipboardCheck className="ing-icon-xs" aria-hidden="true" />
                            Kiểm kê
                          </button>
                          <button
                            type="button"
                            title="Lịch sử nhập/dùng"
                            onClick={() => {
                              setHistoryTarget(ing);
                              setHistoryPage(0);
                            }}
                            className="ing-btn-outline"
                          >
                            <History className="ing-icon-xs" aria-hidden="true" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {ingredientsQuery.data && ingredientsQuery.data.totalPages > 1 && (
            <div className="ing-pagination">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="ing-page-btn"
              >
                Trang trước
              </button>
              <span>
                Trang {ingredientsQuery.data.page + 1} / {ingredientsQuery.data.totalPages}
              </span>
              <button
                type="button"
                disabled={!ingredientsQuery.data.hasNext}
                onClick={() => setPage((p) => p + 1)}
                className="ing-page-btn"
              >
                Trang sau
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Modal Nhập thêm lô hàng */}
      {importTarget && (
        <div className="ing-modal-backdrop">
          <form onSubmit={handleImportBatch} className="ing-modal">
            <h3 className="ing-card-title">Nhập mua thêm: {importTarget.name}</h3>
            <div className="ing-two-col">
              <div>
                <label className="ing-label--sm">Số lượng ({importTarget.unit})</label>
                <input
                  type="number"
                  step="0.001"
                  min="0.001"
                  required
                  value={batchQty}
                  onChange={(e) => setBatchQty(e.target.value)}
                  className="ing-input--sm tabular-nums"
                />
              </div>
              <div>
                <label className="ing-label--sm">Tổng tiền chi (₫)</label>
                <input
                  type="number"
                  min={0}
                  required
                  value={batchCost}
                  onChange={(e) => setBatchCost(e.target.value)}
                  className="ing-input--sm tabular-nums"
                />
              </div>
            </div>

            <div className="ing-expense-box">
              <label className="ing-checkbox-label" style={{ fontSize: '0.75rem' }}>
                <input
                  type="checkbox"
                  checked={batchRecordExpense}
                  onChange={(e) => setBatchRecordExpense(e.target.checked)}
                  className="ing-checkbox"
                  style={{ width: '1rem', height: '1rem' }}
                />
                Tự động ghi phiếu Chi &amp; trừ quỹ
              </label>
              {batchRecordExpense && (
                <select
                  value={batchFundId || cashBankFunds[0]?.id || ''}
                  onChange={(e) => setBatchFundId(e.target.value)}
                  className="ing-select--sm"
                >
                  {cashBankFunds.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.name} ({formatVnd(f.balance)})
                    </option>
                  ))}
                </select>
              )}
            </div>

            <input
              value={batchNote}
              onChange={(e) => setBatchNote(e.target.value)}
              placeholder="Ghi chú lô nhập..."
              className="ing-input--sm"
            />

            <div className="ing-modal-actions">
              <button type="button" onClick={() => setImportTarget(null)} className="ing-modal-close">
                Đóng
              </button>
              <button type="submit" disabled={importMut.isPending} className="ing-modal-confirm">
                {importMut.isPending ? 'Đang lưu...' : 'Xác nhận nhập'}
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Modal Kiểm kê / Xuất dùng */}
      {countTarget && (
        <div className="ing-modal-backdrop">
          <form onSubmit={handleCountOrUsage} className="ing-modal">
            <h3 className="ing-card-title">Theo dõi tiêu hao: {countTarget.name}</h3>
            <p style={{ fontSize: '0.75rem', color: 'var(--stone-600)' }}>
              Đang có trên sổ: <strong>{formatQty(countTarget.currentQty)} {countTarget.unit}</strong>
            </p>

            <div className="ing-mode-grid">
              <button
                type="button"
                onClick={() => {
                  setCountMode('STOCK_COUNT');
                  setCountValue(String(countTarget.currentQty));
                }}
                className={`ing-mode-btn ${
                  countMode === 'STOCK_COUNT' ? 'ing-mode-btn--count' : ''
                }`}
              >
                Kiểm kê còn lại
              </button>
              <button
                type="button"
                onClick={() => {
                  setCountMode('USAGE');
                  setCountValue('1');
                }}
                className={`ing-mode-btn ${countMode === 'USAGE' ? 'ing-mode-btn--usage' : ''}`}
              >
                Xuất dùng (-SL)
              </button>
              <button
                type="button"
                onClick={() => {
                  setCountMode('WASTE');
                  setCountValue('0.5');
                }}
                className={`ing-mode-btn ${countMode === 'WASTE' ? 'ing-mode-btn--waste' : ''}`}
              >
                Hư hỏng (-SL)
              </button>
            </div>

            <div>
              <label className="ing-label--sm">
                {countMode === 'STOCK_COUNT'
                  ? `Số lượng CÒN LẠI thực tế (${countTarget.unit})`
                  : `Số lượng muốn TRỪ (${countTarget.unit})`}
              </label>
              <input
                type="number"
                step="0.001"
                min={countMode === 'STOCK_COUNT' ? '0' : '0.001'}
                required
                value={countValue}
                onChange={(e) => setCountValue(e.target.value)}
                className="ing-input--sm tabular-nums"
              />
            </div>

            <input
              value={countNote}
              onChange={(e) => setCountNote(e.target.value)}
              placeholder="Ghi chú kiểm kê / xuất bếp..."
              className="ing-input--sm"
            />

            <div className="ing-modal-actions">
              <button type="button" onClick={() => setCountTarget(null)} className="ing-modal-close">
                Đóng
              </button>
              <button
                type="submit"
                disabled={stockCountMut.isPending || usageMut.isPending}
                className="ing-modal-confirm ing-modal-confirm--dark"
              >
                Xác nhận
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Modal Lịch sử biến động nguyên liệu */}
      {historyTarget && (
        <div className="ing-modal-backdrop">
          <div className="ing-modal ing-modal--wide">
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
              <h3 className="ing-card-title">Lịch sử nhập / dùng: {historyTarget.name}</h3>
              <button
                type="button"
                onClick={() => setHistoryTarget(null)}
                className="ing-btn-outline"
              >
                Đóng
              </button>
            </div>

            {movementsQuery.isLoading ? (
              <p className="ing-empty">Đang tải lịch sử...</p>
            ) : (movementsQuery.data?.items.length ?? 0) === 0 ? (
              <p className="ing-empty">Chưa có biến động nào.</p>
            ) : (
              <div className="ing-history-list">
                {movementsQuery.data?.items.map((m) => (
                  <div key={m.id} className="ing-history-item">
                    <div>
                      <div style={{ fontWeight: 600, color: 'var(--stone-900)' }}>
                        {m.movementType} · {formatDateTime(m.createdAt)}
                      </div>
                      <div style={{ color: 'var(--stone-500)' }}>{m.note ?? '—'}</div>
                    </div>
                    <div className="ing-right tabular-nums">
                      <div
                        style={{
                          fontWeight: 700,
                          color: m.quantityDelta >= 0 ? 'var(--emerald-700)' : 'var(--red-600)',
                        }}
                      >
                        {m.quantityDelta > 0 ? '+' : ''}
                        {formatQty(m.quantityDelta)} {historyTarget.unit}
                      </div>
                      <div style={{ color: 'var(--stone-500)' }}>
                        Còn: {formatQty(m.qtyAfter)} {historyTarget.unit}
                        {m.totalCost ? ` · Chi ${formatVnd(m.totalCost)}` : ''}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {movementsQuery.data && movementsQuery.data.totalPages > 1 && (
              <div className="ing-pagination">
                <button
                  type="button"
                  disabled={historyPage === 0}
                  onClick={() => setHistoryPage((p) => Math.max(0, p - 1))}
                  className="ing-page-btn"
                >
                  Trước
                </button>
                <span>
                  Trang {movementsQuery.data.page + 1} / {movementsQuery.data.totalPages}
                </span>
                <button
                  type="button"
                  disabled={!movementsQuery.data.hasNext}
                  onClick={() => setHistoryPage((p) => p + 1)}
                  className="ing-page-btn"
                >
                  Sau
                </button>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
