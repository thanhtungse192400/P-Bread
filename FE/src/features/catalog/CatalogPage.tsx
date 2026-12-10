import { useState } from 'react';
import { AlertTriangle, Pencil, Plus, SlidersHorizontal, Store } from 'lucide-react';
import {
  useAdjustStockMutation,
  useCategoriesQuery,
  useChannelsQuery,
  useCreateCategoryMutation,
  useCreateChannelMutation,
  useCreateProductMutation,
  useProductsQuery,
  useUpdateChannelMutation,
} from './hooks';
import type { ProductDto, SalesChannelDto } from './types';
import type { CategoryType, PaymentType } from '../../lib/commonTypes';
import { formatQty, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './CatalogPage.css';

export function CatalogPage() {
  const [tab, setTab] = useState<'PRODUCTS' | 'CATEGORIES' | 'CHANNELS'>('PRODUCTS');
  const [page, setPage] = useState(0);
  const [feedback, setFeedback] = useState<string | null>(null);

  // Stock adjustment modal (for tracked packaged items like bottled drinks)
  const [adjustTarget, setAdjustTarget] = useState<ProductDto | null>(null);
  const [adjustType, setAdjustType] = useState<'IMPORT' | 'ADJUSTMENT'>('IMPORT');
  const [adjustDelta, setAdjustDelta] = useState('24');
  const [adjustNote, setAdjustNote] = useState('');

  // Quick create category
  const [catName, setCatName] = useState('');
  const [catType, setCatType] = useState<CategoryType>('MENU_ITEM');

  // Simplified Menu Item creation (no forced stock/cost for made-to-order banh mi)
  const [prodCategoryId, setProdCategoryId] = useState('');
  const [prodSku, setProdSku] = useState('');
  const [prodName, setProdName] = useState('');
  const [prodUnit, setProdUnit] = useState('ổ');
  const [prodSellPrice, setProdSellPrice] = useState('25000');
  const [trackInventory, setTrackInventory] = useState(false);
  const [prodInitQty, setProdInitQty] = useState('24');
  const [prodThreshold, setProdThreshold] = useState('5');

  // Create channel
  const [chCode, setChCode] = useState('');
  const [chName, setChName] = useState('');
  const [chRate, setChRate] = useState('');
  const [chPayType, setChPayType] = useState<PaymentType>('APP_PREPAID');

  // Edit channel modal
  const [editChannel, setEditChannel] = useState<SalesChannelDto | null>(null);
  const [editChName, setEditChName] = useState('');
  const [editChRate, setEditChRate] = useState('');
  const [editChPayType, setEditChPayType] = useState<PaymentType>('APP_PREPAID');
  const [editChReqExt, setEditChReqExt] = useState(false);
  const [editChActive, setEditChActive] = useState(true);

  const categoriesQuery = useCategoriesQuery(undefined, false);
  const channelsQuery = useChannelsQuery(false);
  const productsQuery = useProductsQuery({
    productKind: 'MENU_ITEM',
    page,
    size: 8,
  });

  const createCategoryMut = useCreateCategoryMutation();
  const createProductMut = useCreateProductMutation();
  const adjustStockMut = useAdjustStockMutation();
  const createChannelMut = useCreateChannelMutation();
  const updateChannelMut = useUpdateChannelMutation();

  const menuCategories = (categoriesQuery.data ?? []).filter(
    (c) => c.active && c.type === 'MENU_ITEM'
  );

  const handleCreateCategory = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    createCategoryMut.mutate(
      { name: catName, type: catType },
      {
        onSuccess: () => {
          setCatName('');
          setFeedback('Đã thêm danh mục mới.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleCreateProduct = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const chosenCat = prodCategoryId || menuCategories[0]?.id;
    if (!chosenCat) {
      setFeedback('Vui lòng tạo danh mục Món bán (MENU_ITEM) ở tab Danh mục trước.');
      return;
    }
    createProductMut.mutate(
      {
        categoryId: chosenCat,
        sku: prodSku,
        name: prodName,
        productKind: 'MENU_ITEM',
        unit: prodUnit,
        sellPrice: Number(prodSellPrice) || 0,
        costPrice: 0,
        initialImportedQty: trackInventory ? Math.max(0, Math.floor(Number(prodInitQty) || 0)) : 0,
        lowStockThreshold: trackInventory ? Math.max(0, Math.floor(Number(prodThreshold) || 0)) : 0,
        trackInventory,
      },
      {
        onSuccess: () => {
          setProdSku('');
          setProdName('');
          setTrackInventory(false);
          setFeedback('Đã thêm món vào Thực đơn bán hàng.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleAdjustStock = (e: React.FormEvent) => {
    e.preventDefault();
    if (!adjustTarget) return;
    setFeedback(null);
    adjustStockMut.mutate(
      {
        productId: adjustTarget.id,
        payload: {
          movementType: adjustType,
          quantityDelta: Math.trunc(Number(adjustDelta)),
          note: adjustNote || undefined,
        },
      },
      {
        onSuccess: () => {
          setAdjustTarget(null);
          setAdjustNote('');
          setFeedback('Đã cập nhật tồn kho món đóng gói.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const handleCreateChannel = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const parsedRate = chRate.trim() === '' ? null : Number(chRate);
    createChannelMut.mutate(
      {
        code: chCode,
        name: chName,
        defaultCommissionRate: parsedRate,
        defaultPaymentType: chPayType,
        requireExternalOrderCode: chPayType === 'APP_PREPAID' || chPayType === 'APP_COD',
      },
      {
        onSuccess: () => {
          setChCode('');
          setChName('');
          setChRate('');
          setFeedback('Đã thêm kênh bán & tự động khởi tạo ví đối soát.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  const openEditChannel = (ch: SalesChannelDto) => {
    setEditChannel(ch);
    setEditChName(ch.name);
    setEditChRate(ch.defaultCommissionRate ? String(ch.defaultCommissionRate) : '');
    setEditChPayType(ch.defaultPaymentType);
    setEditChReqExt(ch.requireExternalOrderCode);
    setEditChActive(ch.active);
  };

  const handleUpdateChannel = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editChannel) return;
    setFeedback(null);
    const parsedRate = editChRate.trim() === '' ? null : Number(editChRate);
    updateChannelMut.mutate(
      {
        channelId: editChannel.id,
        payload: {
          name: editChName,
          defaultCommissionRate: parsedRate,
          defaultPaymentType: editChPayType,
          requireExternalOrderCode: editChReqExt,
          active: editChActive,
        },
      },
      {
        onSuccess: () => {
          setEditChannel(null);
          setFeedback('Đã cập nhật thông tin & chiết khấu kênh bán.');
        },
        onError: (err) => setFeedback(extractErrorMessage(err)),
      }
    );
  };

  return (
    <div className="catalog-page">
      <div className="catalog-header">
        <div>
          <h1 className="catalog-title">Thực đơn Món bán, Danh mục &amp; Kênh App</h1>
          <p className="catalog-subtitle">
            Quản lý món bán trên POS (Nguyên liệu nhập mua theo kg/ổ đã tách riêng sang mục Nguyên liệu)
          </p>
        </div>

        <div className="catalog-tabs">
          {(['PRODUCTS', 'CATEGORIES', 'CHANNELS'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setTab(t)}
              className={`catalog-tab-btn ${tab === t ? 'catalog-tab-btn--active' : ''}`}
            >
              {t === 'PRODUCTS' ? 'Thực đơn (Món bán)' : t === 'CATEGORIES' ? 'Danh mục' : 'Kênh bán'}
            </button>
          ))}
        </div>
      </div>

      {feedback && <div className="catalog-feedback">{feedback}</div>}

      {tab === 'PRODUCTS' && (
        <div className="catalog-grid-3">
          <form onSubmit={handleCreateProduct} className="catalog-card catalog-card--fit">
            <h2 className="catalog-card-title">
              <Plus className="catalog-icon-sm" aria-hidden="true" />
              Thêm Món bán mới
            </h2>

            <div>
              <label className="catalog-label">Danh mục món</label>
              <select
                value={prodCategoryId || menuCategories[0]?.id || ''}
                onChange={(e) => setProdCategoryId(e.target.value)}
                className="catalog-select"
              >
                {menuCategories.length === 0 && (
                  <option value="">-- Tạo danh mục Món bán (MENU_ITEM) trước --</option>
                )}
                {menuCategories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="catalog-two-col">
              <div>
                <label className="catalog-label">Mã SKU</label>
                <input
                  required
                  value={prodSku}
                  onChange={(e) => setProdSku(e.target.value)}
                  placeholder="BM_KEBAB"
                  className="catalog-input"
                />
              </div>
              <div>
                <label className="catalog-label">Đơn vị</label>
                <input
                  required
                  value={prodUnit}
                  onChange={(e) => setProdUnit(e.target.value)}
                  placeholder="ổ / ly / lon"
                  className="catalog-input"
                />
              </div>
            </div>

            <div>
              <label className="catalog-label">Tên món bán</label>
              <input
                required
                value={prodName}
                onChange={(e) => setProdName(e.target.value)}
                placeholder="Bánh mì Kebab"
                className="catalog-input"
              />
            </div>

            <div>
              <label className="catalog-label">Giá bán (₫)</label>
              <input
                type="number"
                min={0}
                step={500}
                required
                value={prodSellPrice}
                onChange={(e) => setProdSellPrice(e.target.value)}
                className="catalog-input tabular-nums"
              />
            </div>

            <div className="catalog-track-box">
              <label className="catalog-checkbox-label">
                <input
                  type="checkbox"
                  checked={trackInventory}
                  onChange={(e) => setTrackInventory(e.target.checked)}
                  className="catalog-checkbox"
                />
                Theo dõi tồn kho (chỉ bật cho đồ đóng chai/lon)
              </label>

              {trackInventory && (
                <div className="catalog-two-col">
                  <div>
                    <label className="catalog-label">Số lượng đầu</label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      value={prodInitQty}
                      onChange={(e) => setProdInitQty(e.target.value)}
                      className="catalog-input-sm tabular-nums"
                    />
                  </div>
                  <div>
                    <label className="catalog-label">Ngưỡng báo hết</label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      value={prodThreshold}
                      onChange={(e) => setProdThreshold(e.target.value)}
                      className="catalog-input-sm tabular-nums"
                    />
                  </div>
                </div>
              )}
            </div>

            <button
              type="submit"
              disabled={createProductMut.isPending}
              className="catalog-btn-primary"
            >
              {createProductMut.isPending ? 'Đang lưu...' : 'Thêm vào Thực đơn'}
            </button>
          </form>

          <div className="catalog-card catalog-span-2">
            <h2 className="catalog-card-title">Danh sách Món đang bán</h2>

            {productsQuery.isLoading ? (
              <p className="catalog-empty">Đang tải thực đơn...</p>
            ) : productsQuery.isError ? (
              <p className="catalog-error">{extractErrorMessage(productsQuery.error)}</p>
            ) : (productsQuery.data?.items.length ?? 0) === 0 ? (
              <p className="catalog-empty">
                Chưa có món nào. Hãy tạo danh mục Món bán rồi thêm món bên trái.
              </p>
            ) : (
              <div className="catalog-table-wrap">
                <table className="catalog-table">
                  <thead>
                    <tr>
                      <th>Món bán</th>
                      <th className="catalog-right">Giá bán</th>
                      <th className="catalog-right">Đã bán</th>
                      <th className="catalog-right">Tồn kho</th>
                      <th className="catalog-right">Kho</th>
                    </tr>
                  </thead>
                  <tbody>
                    {productsQuery.data?.items.map((p) => (
                      <tr key={p.id}>
                        <td>
                          <div className="catalog-prod-name">
                            <span>{p.name}</span>
                            {p.lowStock && (
                              <span title="Sắp hết hàng" className="catalog-low-badge">
                                <AlertTriangle style={{ width: '0.75rem', height: '0.75rem' }} aria-hidden="true" />
                                Sắp hết
                              </span>
                            )}
                          </div>
                          <div className="catalog-prod-meta">
                            {p.sku} · {p.categoryName}
                          </div>
                        </td>
                        <td className="catalog-right tabular-nums" style={{ fontWeight: 600 }}>
                          {formatVnd(p.sellPrice)}
                        </td>
                        <td className="catalog-right tabular-nums" style={{ color: 'var(--stone-600)' }}>
                          {formatQty(p.soldQty)} {p.unit}
                        </td>
                        <td className="catalog-right tabular-nums">
                          {p.trackInventory ? (
                            <span style={{ fontWeight: 600 }}>
                              {formatQty(p.stockQty)} {p.unit}
                            </span>
                          ) : (
                            <span className="catalog-prod-meta">Theo đơn</span>
                          )}
                        </td>
                        <td className="catalog-right">
                          {p.trackInventory ? (
                            <button
                              type="button"
                              onClick={() => {
                                setAdjustTarget(p);
                                setAdjustType('IMPORT');
                                setAdjustDelta('24');
                              }}
                              className="catalog-adjust-btn"
                            >
                              <SlidersHorizontal className="catalog-icon-xs" aria-hidden="true" />
                              Nhập/Chỉnh
                            </button>
                          ) : (
                            <span style={{ fontSize: '0.75rem', color: 'var(--stone-400)' }}>—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {productsQuery.data && productsQuery.data.totalPages > 1 && (
              <div className="catalog-pagination">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="catalog-page-btn"
                >
                  Trang trước
                </button>
                <span style={{ color: 'var(--stone-600)' }}>
                  Trang {productsQuery.data.page + 1} / {productsQuery.data.totalPages}
                </span>
                <button
                  type="button"
                  disabled={!productsQuery.data.hasNext}
                  onClick={() => setPage((p) => p + 1)}
                  className="catalog-page-btn"
                >
                  Trang sau
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'CATEGORIES' && (
        <div className="catalog-grid-3">
          <form onSubmit={handleCreateCategory} className="catalog-card catalog-card--fit">
            <h2 className="catalog-card-title">Tạo Danh mục mới</h2>
            <div>
              <label className="catalog-label">Nhóm danh mục</label>
              <select
                value={catType}
                onChange={(e) => setCatType(e.target.value as CategoryType)}
                className="catalog-select"
              >
                <option value="MENU_ITEM">Món bán (MENU_ITEM)</option>
                <option value="INGREDIENT">Nguyên liệu nhập (INGREDIENT)</option>
                <option value="EXPENSE_CATEGORY">Hạng mục Chi (EXPENSE_CATEGORY)</option>
                <option value="INCOME_CATEGORY">Hạng mục Thu khác (INCOME_CATEGORY)</option>
              </select>
            </div>
            <div>
              <label className="catalog-label">Tên danh mục</label>
              <input
                required
                value={catName}
                onChange={(e) => setCatName(e.target.value)}
                placeholder="Bánh mì Kebab / Thịt & Pate"
                className="catalog-input"
              />
            </div>
            <button
              type="submit"
              disabled={createCategoryMut.isPending}
              className="catalog-btn-primary"
            >
              Thêm danh mục
            </button>
          </form>

          <div className="catalog-card catalog-span-2">
            <h2 className="catalog-card-title">Danh mục hiện có</h2>
            <div className="catalog-cards-grid">
              {(categoriesQuery.data ?? []).map((c) => (
                <div key={c.id} className="catalog-item-card">
                  <div>
                    <div style={{ fontWeight: 500, color: 'var(--stone-900)' }}>{c.name}</div>
                    <div className="catalog-prod-meta">{c.type}</div>
                  </div>
                  <span className="catalog-status-on">Đang bật</span>
                </div>
              ))}
              {(categoriesQuery.data ?? []).length === 0 && (
                <p style={{ fontSize: '0.875rem', color: 'var(--stone-500)' }}>Chưa có danh mục nào.</p>
              )}
            </div>
          </div>
        </div>
      )}

      {tab === 'CHANNELS' && (
        <div className="catalog-grid-3">
          <form onSubmit={handleCreateChannel} className="catalog-card catalog-card--fit">
            <h2 className="catalog-card-title">
              <Store className="catalog-icon-sm" aria-hidden="true" />
              Thêm App giao đồ ăn / Kênh bán
            </h2>
            <div>
              <label className="catalog-label">Mã kênh (IN HOA)</label>
              <input
                required
                value={chCode}
                onChange={(e) => setChCode(e.target.value.toUpperCase())}
                placeholder="BEFOOD / XANHSM"
                className="catalog-input"
              />
            </div>
            <div>
              <label className="catalog-label">Tên hiển thị</label>
              <input
                required
                value={chName}
                onChange={(e) => setChName(e.target.value)}
                placeholder="BeFood"
                className="catalog-input"
              />
            </div>
            <div className="catalog-two-col">
              <div>
                <label className="catalog-label catalog-label--lg">% Chiết khấu (trống = 0%)</label>
                <input
                  type="number"
                  min={0}
                  max={100}
                  step="0.1"
                  placeholder="0"
                  value={chRate}
                  onChange={(e) => setChRate(e.target.value)}
                  className="catalog-input catalog-input--lg tabular-nums"
                />
              </div>
              <div>
                <label className="catalog-label catalog-label--lg">TT Mặc định</label>
                <select
                  value={chPayType}
                  onChange={(e) => setChPayType(e.target.value as PaymentType)}
                  className="catalog-select catalog-select--lg"
                >
                  <option value="APP_PREPAID">App trả trước</option>
                  <option value="APP_COD">Shipper trả TM</option>
                  <option value="CASH">Tiền mặt</option>
                  <option value="BANK_QR">Chuyển khoản OCB (QR)</option>
                </select>
              </div>
            </div>
            <button
              type="submit"
              disabled={createChannelMut.isPending}
              className="catalog-btn-primary catalog-btn-primary--lg"
            >
              Tạo kênh &amp; Ví đối soát
            </button>
          </form>

          <div className="catalog-card catalog-span-2">
            <h2 className="catalog-card-title catalog-card-title--lg">Danh mục Kênh bán</h2>
            <div className="catalog-cards-grid">
              {(channelsQuery.data ?? []).map((ch) => (
                <div key={ch.id} className="catalog-channel-card">
                  <div className="catalog-channel-top">
                    <span className="catalog-channel-name">{ch.name}</span>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.375rem' }}>
                      <span className="catalog-channel-code">{ch.code}</span>
                      <button
                        type="button"
                        onClick={() => openEditChannel(ch)}
                        className="catalog-edit-btn"
                      >
                        <Pencil className="catalog-icon-xs" aria-hidden="true" />
                        Sửa
                      </button>
                    </div>
                  </div>
                  <div style={{ fontSize: '0.875rem', color: 'var(--stone-700)' }}>
                    Chiết khấu sàn: <strong className="tabular-nums">{ch.defaultCommissionRate}%</strong> · Mặc định:{' '}
                    <strong>{ch.defaultPaymentType}</strong>
                  </div>
                  {!ch.active && <span className="catalog-off-tag">Đang tạm tắt</span>}
                  {ch.walletFundCode && (
                    <div className="catalog-wallet-tag">Ví gắn kèm: {ch.walletFundCode}</div>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Edit Channel Modal */}
      {editChannel && (
        <div className="catalog-modal-backdrop">
          <form onSubmit={handleUpdateChannel} className="catalog-modal">
            <h3 className="catalog-card-title catalog-card-title--lg">
              Chỉnh sửa kênh: {editChannel.code}
            </h3>

            <div>
              <label className="catalog-label catalog-label--lg">Tên hiển thị</label>
              <input
                required
                value={editChName}
                onChange={(e) => setEditChName(e.target.value)}
                className="catalog-input catalog-input--lg"
              />
            </div>

            <div className="catalog-two-col">
              <div>
                <label className="catalog-label catalog-label--lg">% Chiết khấu (trống = 0%)</label>
                <input
                  type="number"
                  min={0}
                  max={100}
                  step="0.1"
                  placeholder="0"
                  value={editChRate}
                  onChange={(e) => setEditChRate(e.target.value)}
                  className="catalog-input catalog-input--lg tabular-nums"
                />
              </div>
              <div>
                <label className="catalog-label catalog-label--lg">TT Mặc định</label>
                <select
                  value={editChPayType}
                  onChange={(e) => setEditChPayType(e.target.value as PaymentType)}
                  className="catalog-select catalog-select--lg"
                >
                  <option value="CASH">Tiền mặt</option>
                  <option value="BANK_QR">Chuyển khoản OCB (QR)</option>
                  <option value="APP_PREPAID">App trả trước</option>
                  <option value="APP_COD">Shipper trả TM</option>
                </select>
              </div>
            </div>

            <div className="catalog-track-box">
              <label className="catalog-checkbox-label catalog-checkbox-label--lg">
                <input
                  type="checkbox"
                  checked={editChReqExt}
                  onChange={(e) => setEditChReqExt(e.target.checked)}
                  className="catalog-checkbox catalog-checkbox--lg"
                />
                Bắt buộc nhập mã đơn App
              </label>
              <label className="catalog-checkbox-label catalog-checkbox-label--lg">
                <input
                  type="checkbox"
                  checked={editChActive}
                  onChange={(e) => setEditChActive(e.target.checked)}
                  className="catalog-checkbox catalog-checkbox--lg"
                />
                Đang bật kênh bán này
              </label>
            </div>

            <div className="catalog-modal-actions">
              <button
                type="button"
                onClick={() => setEditChannel(null)}
                className="catalog-modal-close"
                style={{ minHeight: '50px', fontSize: '1rem', fontWeight: 600 }}
              >
                Đóng
              </button>
              <button
                type="submit"
                disabled={updateChannelMut.isPending}
                className="catalog-modal-save"
                style={{ minHeight: '50px', fontSize: '1rem', fontWeight: 700 }}
              >
                {updateChannelMut.isPending ? 'Đang lưu...' : 'Lưu thay đổi'}
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Stock Adjustment Modal */}
      {adjustTarget && (
        <div className="catalog-modal-backdrop">
          <form onSubmit={handleAdjustStock} className="catalog-modal">
            <h3 className="catalog-card-title catalog-card-title--lg">
              Nhập / Chỉnh tồn: {adjustTarget.name}
            </h3>
            <p style={{ fontSize: '0.75rem', color: 'var(--stone-600)' }}>
              Tồn hiện tại: <strong>{formatQty(adjustTarget.stockQty)} {adjustTarget.unit}</strong>
            </p>

            <div className="catalog-two-col">
              <button
                type="button"
                onClick={() => {
                  setAdjustType('IMPORT');
                  setAdjustDelta('24');
                }}
                className={`catalog-mode-btn ${
                  adjustType === 'IMPORT' ? 'catalog-mode-btn--import' : ''
                }`}
              >
                + Nhập thêm
              </button>
              <button
                type="button"
                onClick={() => {
                  setAdjustType('ADJUSTMENT');
                  setAdjustDelta('-1');
                }}
                className={`catalog-mode-btn ${
                  adjustType === 'ADJUSTMENT' ? 'catalog-mode-btn--adjust' : ''
                }`}
              >
                ± Kiểm kê
              </button>
            </div>

            <div>
              <label className="catalog-label">Số lượng thay đổi ({adjustTarget.unit})</label>
              <input
                type="number"
                step={1}
                required
                value={adjustDelta}
                onChange={(e) => setAdjustDelta(e.target.value)}
                className="catalog-input tabular-nums"
              />
            </div>

            <input
              value={adjustNote}
              onChange={(e) => setAdjustNote(e.target.value)}
              placeholder="Ghi chú..."
              className="catalog-input"
            />

            <div className="catalog-modal-actions">
              <button
                type="button"
                onClick={() => setAdjustTarget(null)}
                className="catalog-modal-close"
              >
                Đóng
              </button>
              <button
                type="submit"
                disabled={adjustStockMut.isPending}
                className="catalog-modal-save"
              >
                {adjustStockMut.isPending ? 'Đang cập nhật...' : 'Xác nhận'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
