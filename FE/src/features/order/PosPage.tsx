import { useMemo, useState } from 'react';
import { Banknote, Minus, Plus, QrCode, Smartphone, Trash2 } from 'lucide-react';
import { useChannelsQuery, useProductsQuery } from '../catalog/hooks';
import type { ProductDto, SalesChannelDto } from '../catalog/types';
import { useCreateOrderMutation } from './hooks';
import type { PaymentAttemptDto } from './types';
import { PayosQrModal } from './PayosQrModal';
import type { PaymentType } from '../../lib/commonTypes';
import { formatQty, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './PosPage.css';

interface CartLine {
  product: ProductDto;
  quantity: number;
}

export function PosPage() {
  const channelsQuery = useChannelsQuery(true);
  const menuQuery = useProductsQuery({ productKind: 'MENU_ITEM', page: 0, size: 100 });
  const createOrderMut = useCreateOrderMutation();

  const [selectedChannelId, setSelectedChannelId] = useState<string>('');
  const [paymentType, setPaymentType] = useState<PaymentType>('CASH');
  const [externalOrderCode, setExternalOrderCode] = useState('');
  const [note, setNote] = useState('');
  const [cashReceived, setCashReceived] = useState('');
  const [cart, setCart] = useState<CartLine[]>([]);
  // Stable Idempotency-Key per checkout draft: prevents duplicate charge/order on double-click or network retry!
  const [draftIdempotencyKey, setDraftIdempotencyKey] = useState<string>(() => crypto.randomUUID());
  const [banner, setBanner] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);
  const [activeQrAttempt, setActiveQrAttempt] = useState<PaymentAttemptDto | null>(null);

  const channels = channelsQuery.data ?? [];
  const activeChannel: SalesChannelDto | undefined = useMemo(() => {
    if (selectedChannelId) {
      return channels.find((c) => c.id === selectedChannelId);
    }
    return channels.find((c) => c.code === 'DIRECT') ?? channels[0];
  }, [channels, selectedChannelId]);

  const handleSelectChannel = (channel: SalesChannelDto) => {
    setSelectedChannelId(channel.id);
    setPaymentType(channel.defaultPaymentType);
    setCashReceived('');
    setDraftIdempotencyKey(crypto.randomUUID());
    setBanner(null);
  };

  const addToCart = (product: ProductDto) => {
    setBanner(null);
    setDraftIdempotencyKey(crypto.randomUUID());
    setCart((prev) => {
      const idx = prev.findIndex((l) => l.product.id === product.id);
      if (idx === -1) {
        return [...prev, { product, quantity: 1 }];
      }
      return prev.map((line, i) => (i === idx ? { ...line, quantity: line.quantity + 1 } : line));
    });
  };

  const updateLineQty = (productId: string, delta: number) => {
    setDraftIdempotencyKey(crypto.randomUUID());
    setCart((prev) =>
      prev
        .map((l) => (l.product.id === productId ? { ...l, quantity: l.quantity + delta } : l))
        .filter((l) => l.quantity > 0)
    );
  };

  const grossAmount = useMemo(
    () => cart.reduce((sum, l) => sum + l.product.sellPrice * l.quantity, 0),
    [cart]
  );
  const commissionRate = activeChannel?.defaultCommissionRate ?? 0;
  const commissionFee = Math.round((grossAmount * commissionRate) / 100);
  const netAmount = grossAmount - commissionFee;

  const isCashCounter = paymentType === 'CASH';
  const hasCashInput = isCashCounter && cashReceived.trim() !== '';
  const cashReceivedNum = hasCashInput ? Math.max(0, Number(cashReceived) || 0) : 0;
  const cashChange = cashReceivedNum - netAmount;
  const cashShort = hasCashInput && cart.length > 0 && cashChange < 0;

  const handleCheckout = (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeChannel || cart.length === 0 || cashShort) return;
    setBanner(null);

    createOrderMut.mutate(
      {
        idempotencyKey: draftIdempotencyKey,
        payload: {
          channelId: activeChannel.id,
          externalOrderCode: externalOrderCode.trim() || undefined,
          paymentType,
          note: note.trim() || undefined,
          items: cart.map((l) => ({
            productId: l.product.id,
            quantity: l.quantity,
          })),
        },
      },
      {
        onSuccess: (order) => {
          const paidChange = isCashCounter && hasCashInput && cashChange > 0 ? cashChange : 0;
          setCart([]);
          setExternalOrderCode('');
          setNote('');
          setCashReceived('');
          setDraftIdempotencyKey(crypto.randomUUID());

          if (
            order.paymentType === 'BANK_QR' &&
            order.latestPaymentAttempt &&
            order.latestPaymentAttempt.status === 'AWAITING_PAYMENT'
          ) {
            setActiveQrAttempt(order.latestPaymentAttempt);
          } else {
            setBanner({
              type: 'ok',
              text:
                paidChange > 0
                  ? `Đã chốt đơn ${order.orderCode} (${order.channelName}) · Thực nhận ${formatVnd(order.netAmount)} · Tiền thừa trả khách: ${formatVnd(paidChange)}`
                  : `Đã chốt đơn ${order.orderCode} (${order.channelName}) · Thực nhận ${formatVnd(order.netAmount)}`,
            });
          }
        },
        onError: (err) => {
          setBanner({ type: 'err', text: extractErrorMessage(err) });
        },
      }
    );
  };

  const menuProducts = (menuQuery.data?.items ?? []).filter((p) => p.status !== 'INACTIVE');

  return (
    <div className="pos-page">
      <div>
        <h1 className="pos-title">Quầy Bán Bánh Mì &amp; Ghi Nhanh Đơn App</h1>
        <p className="pos-subtitle">
          Chọn kênh bán (Tại quầy / ShopeeFood / GrabFood...) để mở đúng phiếu thanh toán hoặc tạo VietQR PayOS 5 phút
        </p>
      </div>

      {/* Channel Selector Pills */}
      <div className="pos-channels">
        {channels.map((ch) => {
          const selected = activeChannel?.id === ch.id;
          return (
            <button
              key={ch.id}
              type="button"
              onClick={() => handleSelectChannel(ch)}
              className={`pos-channel-btn ${selected ? 'pos-channel-btn--active' : ''}`}
            >
              <span>{ch.name}</span>
              {ch.defaultCommissionRate > 0 && (
                <span className={`pos-channel-badge ${selected ? 'pos-channel-badge--active' : ''}`}>
                  -{ch.defaultCommissionRate}%
                </span>
              )}
            </button>
          );
        })}
      </div>

      {banner && (
        <div
          role="alert"
          className={`pos-banner ${banner.type === 'ok' ? 'pos-banner--ok' : 'pos-banner--err'}`}
        >
          {banner.text}
        </div>
      )}

      <div className="pos-layout">
        {/* Product Grid */}
        <div className="pos-products-col">
          {menuQuery.isLoading ? (
            <div className="pos-empty-card">Đang tải thực đơn...</div>
          ) : menuProducts.length === 0 ? (
            <div className="pos-empty-card">
              Chưa có món bán nào. Hãy qua mục <strong>Món &amp; Kho</strong> để tạo danh mục và thêm món bánh mì nhé!
            </div>
          ) : (
            <div className="pos-products-grid">
              {menuProducts.map((p) => {
                const outOfStock = p.trackInventory && p.stockQty <= 0;
                return (
                  <button
                    key={p.id}
                    type="button"
                    disabled={outOfStock}
                    onClick={() => addToCart(p)}
                    className="pos-product-card"
                  >
                    <div>
                      <div className="pos-product-name">{p.name}</div>
                      <div className="pos-product-stock">
                        {p.trackInventory ? `Còn: ${formatQty(p.stockQty)} ${p.unit}` : `Bán theo đơn (${p.unit})`}
                      </div>
                    </div>
                    <div className="pos-product-price tabular-nums">
                      {outOfStock ? 'Hết hàng' : formatVnd(p.sellPrice)}
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Cart & Quick Order Receipt Panel */}
        <form onSubmit={handleCheckout} className="pos-cart">
          <div className="pos-cart-header">
            <div>
              <h2 className="pos-cart-title">Phiếu đơn · {activeChannel?.name ?? 'Tại quầy'}</h2>
              <p className="pos-cart-idem">Idempotency: {draftIdempotencyKey.slice(0, 8)}...</p>
            </div>
            {cart.length > 0 && (
              <button
                type="button"
                onClick={() => {
                  setCart([]);
                  setCashReceived('');
                  setDraftIdempotencyKey(crypto.randomUUID());
                }}
                className="pos-clear-btn"
              >
                <Trash2 className="pos-icon-xs" aria-hidden="true" />
                Xóa giỏ
              </button>
            )}
          </div>

          {activeChannel?.requireExternalOrderCode && (
            <div>
              <label className="pos-ext-label">Mã đơn nổ trên App ({activeChannel.name}) *</label>
              <input
                required
                value={externalOrderCode}
                onChange={(e) => setExternalOrderCode(e.target.value)}
                placeholder="VD: #SP-88412 hoặc GF-902"
                className="pos-ext-input"
              />
            </div>
          )}

          {/* Cart Items */}
          {cart.length === 0 ? (
            <p className="pos-cart-empty">Chạm vào món bánh mì bên trái để thêm vào đơn</p>
          ) : (
            <div className="pos-cart-list">
              {cart.map((line) => (
                <div key={line.product.id} className="pos-cart-item">
                  <div className="pos-cart-item-info">
                    <div className="pos-cart-item-name">{line.product.name}</div>
                    <div className="pos-cart-item-price tabular-nums">
                      {formatVnd(line.product.sellPrice)} × {line.quantity}
                    </div>
                  </div>
                  <div className="pos-qty-controls">
                    <button
                      type="button"
                      aria-label="Giảm số lượng"
                      onClick={() => updateLineQty(line.product.id, -1)}
                      className="pos-qty-btn"
                    >
                      <Minus className="pos-icon-xs" aria-hidden="true" />
                    </button>
                    <span className="pos-qty-val tabular-nums">{line.quantity}</span>
                    <button
                      type="button"
                      aria-label="Tăng số lượng"
                      onClick={() => updateLineQty(line.product.id, 1)}
                      className="pos-qty-btn"
                    >
                      <Plus className="pos-icon-xs" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          {/* Payment Method Selector */}
          <div>
            <span className="pos-pay-label">Hình thức thanh toán &amp; Định tuyến Quỹ</span>
            <div className="pos-pay-grid">
              {activeChannel?.code === 'DIRECT' ? (
                <>
                  <button
                    type="button"
                    onClick={() => setPaymentType('CASH')}
                    className={`pos-pay-btn ${paymentType === 'CASH' ? 'pos-pay-btn--cash' : ''}`}
                  >
                    <Banknote className="pos-icon-sm" aria-hidden="true" />
                    Tiền mặt (+Két)
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentType('BANK_QR')}
                    className={`pos-pay-btn ${paymentType === 'BANK_QR' ? 'pos-pay-btn--amber' : ''}`}
                  >
                    <QrCode className="pos-icon-sm" aria-hidden="true" />
                    <span>QR OCB (5p)</span>
                  </button>
                </>
              ) : (
                <>
                  <button
                    type="button"
                    onClick={() => setPaymentType('APP_PREPAID')}
                    className={`pos-pay-btn pos-pay-btn--sm ${
                      paymentType === 'APP_PREPAID' ? 'pos-pay-btn--amber' : ''
                    }`}
                  >
                    <Smartphone className="pos-icon-sm" aria-hidden="true" />
                    App trả trước (+Ví App)
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentType('APP_COD')}
                    className={`pos-pay-btn pos-pay-btn--sm ${
                      paymentType === 'APP_COD' ? 'pos-pay-btn--cash' : ''
                    }`}
                  >
                    <Banknote className="pos-icon-sm" aria-hidden="true" />
                    Shipper trả TM (+Két)
                  </button>
                </>
              )}
            </div>
          </div>

          <input
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Ghi chú đơn (ít ớt, không hành...)"
            className="pos-note-input"
          />

          {/* Totals Preview */}
          <div className="pos-totals">
            <div className="pos-totals-row">
              <span>Tổng tiền món</span>
              <span className="tabular-nums">{formatVnd(grossAmount)}</span>
            </div>
            {commissionRate > 0 && (
              <div className="pos-totals-row">
                <span>
                  Chiết khấu {activeChannel?.name} ({commissionRate}%)
                </span>
                <span className="tabular-nums pos-totals-discount">-{formatVnd(commissionFee)}</span>
              </div>
            )}
            <div className="pos-totals-net">
              <span>Thực nhận</span>
              <span className="tabular-nums pos-totals-net-val">{formatVnd(netAmount)}</span>
            </div>
          </div>

          {isCashCounter && cart.length > 0 && (
            <div className="pos-cash-box">
              <div className="pos-cash-head">
                <label htmlFor="pos-cash-received" className="pos-cash-label">
                  Tiền khách đưa (₫)
                </label>
                {cashReceived !== '' && (
                  <button
                    type="button"
                    onClick={() => setCashReceived('')}
                    className="pos-cash-clear"
                  >
                    Xóa
                  </button>
                )}
              </div>

              <input
                id="pos-cash-received"
                type="number"
                min={0}
                step={1000}
                value={cashReceived}
                onChange={(e) => setCashReceived(e.target.value)}
                placeholder={`VD: 50000 hoặc 100000 (đơn ${formatVnd(netAmount)})`}
                className="pos-cash-input tabular-nums"
              />

              <div className="pos-cash-pills">
                <button
                  type="button"
                  onClick={() => setCashReceived(String(netAmount))}
                  className="pos-cash-pill"
                >
                  Đủ
                </button>
                {[50000, 100000, 200000, 500000].map((val) => (
                  <button
                    key={val}
                    type="button"
                    onClick={() => setCashReceived(String(val))}
                    className="pos-cash-pill tabular-nums"
                  >
                    {val / 1000}k
                  </button>
                ))}
              </div>

              {hasCashInput && (
                <div
                  className={`pos-cash-change ${
                    cashShort ? 'pos-cash-change--short' : 'pos-cash-change--ok'
                  }`}
                >
                  <span>{cashShort ? 'Khách đưa thiếu' : 'Tiền thừa trả khách'}</span>
                  <span className="pos-cash-change-val tabular-nums">
                    {formatVnd(Math.abs(cashChange))}
                  </span>
                </div>
              )}
            </div>
          )}

          <button
            type="submit"
            disabled={cart.length === 0 || cashShort || createOrderMut.isPending}
            className="pos-submit-btn"
          >
            {createOrderMut.isPending
              ? 'Đang khóa đơn & xử lý...'
              : paymentType === 'BANK_QR'
                ? `Tạo mã QR OCB Bank · ${formatVnd(netAmount)}`
                : `Chốt đơn & Ghi sổ · ${formatVnd(netAmount)}`}
          </button>
        </form>
      </div>

      {activeQrAttempt && (
        <PayosQrModal
          initialAttempt={activeQrAttempt}
          onClose={() => setActiveQrAttempt(null)}
        />
      )}
    </div>
  );
}
