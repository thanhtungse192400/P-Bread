import { useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import {
  AlertCircle,
  Banknote,
  CheckCircle2,
  Clock,
  ExternalLink,
  MonitorSmartphone,
  RefreshCw,
  X,
} from 'lucide-react';
import { QR_BROADCAST_CHANNEL } from './QrDisplayPage';
import {
  useForceRefreshPaymentMutation,
  useInitiatePaymentMutation,
  usePaymentStatusPolling,
} from './hooks';
import type { PaymentAttemptDto } from './types';
import { formatCountdown, formatVnd } from '../../lib/format';
import { extractErrorMessage } from '../../lib/http';
import './PayosQrModal.css';

interface PayosQrModalProps {
  initialAttempt: PaymentAttemptDto;
  onClose: () => void;
}

export function PayosQrModal({ initialAttempt, onClose }: PayosQrModalProps) {
  const [currentAttemptId, setCurrentAttemptId] = useState(initialAttempt.id);
  const [actionError, setActionError] = useState<string | null>(null);

  const pollQuery = usePaymentStatusPolling(currentAttemptId, true);
  const attempt = pollQuery.data ?? initialAttempt;

  const [secondsLeft, setSecondsLeft] = useState(attempt.remainingSeconds);

  // Sync local 1s ticker whenever authoritative server remainingSeconds arrives
  useEffect(() => {
    setSecondsLeft(attempt.remainingSeconds);
  }, [attempt.remainingSeconds, attempt.serverNow]);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return;
    const channel = new BroadcastChannel(QR_BROADCAST_CHANNEL);
    const payloadToSend = attempt.paymentType === 'BANK_QR' ? attempt : null;
    channel.postMessage(payloadToSend);
    channel.onmessage = (event: MessageEvent<{ type?: string }>) => {
      if (event.data?.type === 'REQUEST_SYNC') {
        channel.postMessage(payloadToSend);
      }
    };
    return () => channel.close();
  }, [attempt]);

  useEffect(() => {
    if (attempt.status !== 'AWAITING_PAYMENT') return;
    const timer = window.setInterval(() => {
      setSecondsLeft((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [attempt.status]);

  const forceRefreshMut = useForceRefreshPaymentMutation();
  const reinitiateMut = useInitiatePaymentMutation();

  const handleManualCheck = () => {
    setActionError(null);
    forceRefreshMut.mutate(attempt.id, {
      onError: (err) => setActionError(extractErrorMessage(err)),
    });
  };

  const handleNewQrAfterExpiry = () => {
    setActionError(null);
    reinitiateMut.mutate(
      {
        orderId: attempt.orderId,
        idempotencyKey: crypto.randomUUID(),
        paymentType: 'BANK_QR',
      },
      {
        onSuccess: (next) => setCurrentAttemptId(next.id),
        onError: (err) => setActionError(extractErrorMessage(err)),
      }
    );
  };

  const handleSwitchToCash = () => {
    setActionError(null);
    reinitiateMut.mutate(
      {
        orderId: attempt.orderId,
        idempotencyKey: crypto.randomUUID(),
        paymentType: 'CASH',
      },
      {
        onSuccess: (next) => setCurrentAttemptId(next.id),
        onError: (err) => setActionError(extractErrorMessage(err)),
      }
    );
  };

  const isPaid = attempt.status === 'PAID' || attempt.status === 'OVERPAID';
  const isExpired =
    attempt.status === 'EXPIRED' || (attempt.status === 'AWAITING_PAYMENT' && secondsLeft === 0);

  return (
    <div className="payos-backdrop">
      <div className="payos-modal">
        <div className="payos-header">
          <div className="payos-title-wrap">
            <h3 className="payos-title">Chuyển khoản OCB Bank</h3>
            <p className="payos-ref">
              {attempt.orderCode} · {attempt.paymentReference}
            </p>
          </div>
          <div className="payos-header-actions">
            <button
              type="button"
              onClick={() => window.open('/qr-display', 'pbread_qr_screen', 'noopener')}
              title="Mở sang màn hình 2 / iPad cho khách quét"
              className="payos-screen-btn"
            >
              <MonitorSmartphone className="payos-icon-sm" aria-hidden="true" />
              <span>Màn 2 / iPad</span>
            </button>
            <button
              type="button"
              onClick={() => {
                if (typeof BroadcastChannel !== 'undefined') {
                  const ch = new BroadcastChannel(QR_BROADCAST_CHANNEL);
                  ch.postMessage(null);
                  ch.close();
                }
                onClose();
              }}
              aria-label="Đóng cửa sổ QR"
              className="payos-close-btn"
            >
              <X className="payos-icon-sm" aria-hidden="true" />
            </button>
          </div>
        </div>

        <div className="payos-amount-box">
          <span className="payos-amount-label">Số tiền cần chuyển</span>
          <span className="payos-amount-value tabular-nums">
            {formatVnd(attempt.expectedAmount)}
          </span>
        </div>

        {actionError && <div className="payos-error">{actionError}</div>}

        {isPaid ? (
          <div className="payos-paid-box">
            <CheckCircle2 className="payos-paid-icon" aria-hidden="true" />
            <div className="payos-paid-title">ĐÃ NHẬN CHUYỂN KHOẢN!</div>
            <div className="payos-paid-amount tabular-nums">
              Đã cộng {formatVnd(attempt.receivedAmount)} vào Ngân hàng OCB
            </div>
            {attempt.payerName && (
              <div className="payos-paid-payer">
                Người chuyển (Role {attempt.payerRole}): <strong>{attempt.payerName}</strong>
              </div>
            )}
            <button type="button" onClick={onClose} className="payos-paid-done">
              Hoàn tất đơn mới
            </button>
          </div>
        ) : isExpired ? (
          <div className="payos-expired-box">
            <AlertCircle className="payos-expired-icon" aria-hidden="true" />
            <div className="payos-expired-title">Phiên QR 5 phút đã hết hạn</div>
            <p className="payos-expired-desc">
              Nếu khách vừa bấm chuyển lúc rớt mạng, hãy bấm &ldquo;Kiểm tra lại với PayOS&rdquo; (hoặc khi có mạng lại Webhook vẫn tự cứu đơn).
            </p>
            <div className="payos-expired-actions">
              <button
                type="button"
                disabled={forceRefreshMut.isPending}
                onClick={handleManualCheck}
                className="payos-btn-secondary"
              >
                <RefreshCw
                  className={`payos-icon-sm ${forceRefreshMut.isPending ? 'pb-spin' : ''}`}
                  aria-hidden="true"
                />
                Kiểm tra lại với PayOS
              </button>
              <button
                type="button"
                disabled={reinitiateMut.isPending}
                onClick={handleNewQrAfterExpiry}
                className="payos-btn-primary"
              >
                Tạo mã QR 5 phút mới
              </button>
            </div>
          </div>
        ) : (
          <div className="payos-body">
            <div className="payos-timer-row">
              <span className="payos-timer-label">
                <Clock className="payos-icon-sm" style={{ color: 'var(--amber-600)' }} aria-hidden="true" />
                Tự hủy sau:
              </span>
              <span
                className={`payos-timer-value tabular-nums ${
                  secondsLeft <= 60 ? 'payos-timer-value--urgent' : ''
                }`}
              >
                {formatCountdown(secondsLeft)}
              </span>
            </div>

            <div className="payos-qr-frame">
              {attempt.qrPayload ? (
                <QRCodeSVG value={attempt.qrPayload} size={220} level="M" includeMargin />
              ) : (
                <p className="payos-qr-empty">Không có chuỗi QR, mở trang PayOS bên dưới</p>
              )}
              {attempt.checkoutUrl && (
                <a
                  href={attempt.checkoutUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="payos-paylink"
                >
                  <span>Mở trang thanh toán PayOS</span>
                  <ExternalLink style={{ width: '0.875rem', height: '0.875rem' }} aria-hidden="true" />
                </a>
              )}
            </div>

            <div className="payos-actions-grid">
              <button
                type="button"
                disabled={forceRefreshMut.isPending}
                onClick={handleManualCheck}
                className="payos-btn-secondary"
              >
                <RefreshCw
                  className={`payos-icon-sm ${forceRefreshMut.isPending ? 'pb-spin' : ''}`}
                  aria-hidden="true"
                />
                {forceRefreshMut.isPending ? 'Đang hỏi PayOS...' : 'Kiểm tra trạng thái'}
              </button>

              <button
                type="button"
                disabled={reinitiateMut.isPending}
                onClick={handleSwitchToCash}
                className="payos-btn-dark"
              >
                <Banknote className="payos-icon-sm" aria-hidden="true" />
                Đổi sang Thu tiền mặt
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
