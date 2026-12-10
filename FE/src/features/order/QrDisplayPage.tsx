import { useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import { CheckCircle2, Clock, Croissant, QrCode } from 'lucide-react';
import { useActiveQrDisplayQuery } from './hooks';
import type { PaymentAttemptDto } from './types';
import { formatCountdown, formatVnd } from '../../lib/format';
import './QrDisplayPage.css';

export const QR_BROADCAST_CHANNEL = 'pbread_qr_display';

export function QrDisplayPage() {
  const activeQuery = useActiveQrDisplayQuery();
  const [broadcastAttempt, setBroadcastAttempt] = useState<PaymentAttemptDto | null>(null);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return;
    const channel = new BroadcastChannel(QR_BROADCAST_CHANNEL);
    channel.onmessage = (event: MessageEvent<PaymentAttemptDto | null | { type: string }>) => {
      const payload = event.data;
      if (payload && typeof payload === 'object' && 'type' in payload) {
        return;
      }
      setBroadcastAttempt(payload as PaymentAttemptDto | null);
    };
    channel.postMessage({ type: 'REQUEST_SYNC' });
    return () => channel.close();
  }, []);

  // Server state (activeQuery.data) is authoritative when present; null from server clears stale QR
  const rawAttempt = activeQuery.isSuccess ? activeQuery.data : broadcastAttempt;
  const attempt = rawAttempt && rawAttempt.paymentType === 'BANK_QR' ? rawAttempt : null;

  const [secondsLeft, setSecondsLeft] = useState<number>(attempt?.remainingSeconds ?? 0);

  useEffect(() => {
    setSecondsLeft(attempt?.remainingSeconds ?? 0);
  }, [attempt?.id, attempt?.remainingSeconds, attempt?.serverNow]);

  useEffect(() => {
    if (!attempt || attempt.status !== 'AWAITING_PAYMENT') return;
    const timer = window.setInterval(() => {
      setSecondsLeft((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [attempt]);

  const isPaid = attempt && (attempt.status === 'PAID' || attempt.status === 'OVERPAID');
  const isWaiting = attempt && attempt.status === 'AWAITING_PAYMENT' && secondsLeft > 0;

  return (
    <div className="qr-display-page">
      <div className="qr-display-card">
        <div className="qr-display-brand">
          <div className="qr-display-logo">
            <Croissant aria-hidden="true" />
          </div>
          <div className="qr-display-brand-text">
            <div className="qr-display-brand-name">P-Bread</div>
            <div className="qr-display-brand-sub">Màn hình Quét mã OCB Bank</div>
          </div>
        </div>

        {isPaid ? (
          <div className="qr-display-paid">
            <CheckCircle2 className="qr-display-paid-icon" aria-hidden="true" />
            <div className="qr-display-paid-title">ĐÃ THANH TOÁN!</div>
            <div className="qr-display-paid-amount tabular-nums">
              {formatVnd(attempt.receivedAmount)}
            </div>
            <p className="qr-display-paid-order">
              Cảm ơn quý khách · Đơn {attempt.orderCode}
            </p>
          </div>
        ) : isWaiting && attempt.qrPayload ? (
          <div className="qr-display-waiting">
            <div className="qr-display-amount-box">
              <div className="qr-display-amount-label">Số tiền thanh toán</div>
              <div className="qr-display-amount-val tabular-nums">
                {formatVnd(attempt.expectedAmount)}
              </div>
            </div>

            <div className="qr-display-qr-wrap">
              <QRCodeSVG value={attempt.qrPayload} size={320} level="M" includeMargin />
            </div>

            <div className="qr-display-footer">
              <span className="qr-display-order-code">
                Đơn: <strong>{attempt.orderCode}</strong>
              </span>
              <span
                className={`qr-display-timer tabular-nums ${
                  secondsLeft <= 60 ? 'qr-display-timer--urgent' : ''
                }`}
              >
                <Clock aria-hidden="true" />
                {formatCountdown(secondsLeft)}
              </span>
            </div>
          </div>
        ) : (
          <div className="qr-display-idle">
            <QrCode className="qr-display-idle-icon" aria-hidden="true" />
            <div className="qr-display-idle-title">Đang chờ đơn thanh toán QR mới...</div>
            <p className="qr-display-idle-desc">
              Khi quầy tạo mã chuyển khoản OCB Bank, mã QR sẽ tự động hiện lên màn hình này.
            </p>
          </div>
        )}
      </div>
    </div>
  );
}
