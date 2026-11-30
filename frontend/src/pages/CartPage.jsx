import { useEffect, useState, useCallback } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './CartPage.css';

export default function CartPage() {
    const {
        regionNode,
        apiCall,
        pendingConfirms,
        savePendingConfirm,
        clearPendingConfirm,
    } = useApp();

    const navigate = useNavigate();

    const [items, setItems] = useState([]);
    const [totalPrice, setTotalPrice] = useState(0);
    const [removedNotices, setRemovedNotices] = useState([]);
    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);

    const [codeInput, setCodeInput] = useState('');
    const [secondsLeft, setSecondsLeft] = useState(0);

    const latestEntry = Object.entries(pendingConfirms).at(-1);
    const latestOrderId = latestEntry ? latestEntry[0] : null;
    const latestConfirm = latestEntry ? latestEntry[1] : null;

    useEffect(() => {
        if (!latestConfirm) {
            setSecondsLeft(0);
            return;
        }
        const updateTimer = () => {
            const diff = Math.max(0, Math.floor((latestConfirm.expiresAt - Date.now()) / 1000));
            setSecondsLeft(diff);
        };
        updateTimer();
        const interval = setInterval(updateTimer, 1000);
        return () => clearInterval(interval);
    }, [latestConfirm]);

    const fetchCart = useCallback(async () => {
        setLoading(true);
        try {
            const data = await apiCall(() => axiosClient.get('/cart'));
            setItems(data.items || []);
            setTotalPrice(data.totalPrice || 0);
            setRemovedNotices(data.removedNotices || []);
        } catch {
        } finally {
            setLoading(false);
        }
    }, [regionNode, apiCall]);

    useEffect(() => {
        fetchCart();
    }, [fetchCart]);

    const handleRemoveItem = async (productId) => {
        try {
            const data = await apiCall(
                () => axiosClient.delete(`/cart/items/${productId}`),
                'позиция удалена из корзины'
            );
            setItems(data.items || []);
            setTotalPrice(data.totalPrice || 0);
        } catch {
        }
    };

    const handleClearCart = async () => {
        try {
            await apiCall(() => axiosClient.delete('/cart'), 'корзина очищена');
            setItems([]);
            setTotalPrice(0);
        } catch {
        }
    };

    const handleCheckout = async () => {
        setSubmitting(true);
        try {
            const res = await apiCall(
                () => axiosClient.post('/orders'),
                'заказ создан! введи код подтверждения в течение 5 минут ♡'
            );
            setItems([]);
            setTotalPrice(0);
            setCodeInput('');
            savePendingConfirm(res.order.id, res.confirmationCode, res.expiresInSeconds);
        } catch {
        } finally {
            setSubmitting(false);
        }
    };

    const handleConfirmCode = async (e) => {
        e.preventDefault();
        if (!latestOrderId) return;
        setSubmitting(true);
        try {
            await apiCall(
                () => axiosClient.post(`/orders/${latestOrderId}/confirm`, null, {
                    params: { code: codeInput },
                }),
                'заказ успешно подтвержден! ✨'
            );
            clearPendingConfirm(latestOrderId);
            navigate('/orders');
        } catch {
            if (secondsLeft === 0) clearPendingConfirm(latestOrderId);
        } finally {
            setSubmitting(false);
        }
    };


    const formatTimer = (sec) => {
        const m = String(Math.floor(sec / 60)).padStart(2, '0');
        const s = String(sec % 60).padStart(2, '0');
        return `${m}:${s}`;
    };

    return (
        <div className="glass-card">
            <div className="cart-header">
                <h2 className="cart-title">🛒 твоя корзина</h2>
                {items.length > 0 && (
                    <button type="button" className="btn-outline" onClick={handleClearCart}>
                        очистить корзину ✕
                    </button>
                )}
            </div>

            {latestConfirm && secondsLeft > 0 && (
                <div className="glass-card confirm-box">
                    <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}>
                        <span style={{ fontWeight: 700, color: 'var(--pink-main)' }}>
                          ✨ подтверждение нового заказа
                        </span>
                        <span style={{ fontSize: '0.88rem', color: 'var(--pink-hover)' }}>
                            осталось времени: <b>{formatTimer(secondsLeft)}</b>
                        </span>
                    </div>

                    <div style={{ fontSize: '0.88rem' }}>
                        твой одноразовый код подтверждения: <span className="code-badge">{latestConfirm.code}</span>
                    </div>

                    <form onSubmit={handleConfirmCode} style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                        <input
                            type="text"
                            maxLength={4}
                            className="pink-input"
                            placeholder="введи 4 цифры..."
                            value={codeInput}
                            onChange={(e) => setCodeInput(e.target.value)}
                            required
                        />
                        <button type="submit" className="btn-pink" disabled={submitting}>
                            {submitting ? 'проверка...' : 'подтвердить заказ ♡'}
                        </button>
                    </form>
                </div>
            )}

            {removedNotices.length > 0 && (
                <div className="notice-banner">
                    {removedNotices.map((msg, idx) => (
                        <div key={idx}>⚠️ {msg}</div>
                    ))}
                </div>
            )}

            {loading ? (
                <div>загрузка корзины...</div>
            ) : items.length === 0 ? (
                <div className="empty-state">
                    <div>в корзине пока пусто 💔</div>
                    <Link to="/" className="btn-pink">
                        перейти в каталог ♡
                    </Link>
                </div>
            ) : (
                <>
                    <div className="cart-list">
                        {items.map((item) => (
                            <div key={item.product.id} className="cart-item-row">
                                <div>
                                    <Link
                                        to={`/products/${item.product.id}`}
                                        style={{ fontWeight: 700, color: 'var(--text-main)', textDecoration: 'none' }}
                                    >
                                        {item.product.name}
                                    </Link>
                                    <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginTop: '4px' }}>
                                        {item.product.price} ₽ × {item.quantity} шт.
                                    </div>
                                </div>

                                <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                                  <span style={{ fontWeight: 700, color: 'var(--pink-main)', fontSize: '1.05rem' }}>
                                    {item.subtotal} ₽
                                  </span>
                                    <button
                                        type="button"
                                        className="btn-outline"
                                        onClick={() => handleRemoveItem(item.product.id)}
                                        title="убрать из корзины"
                                    >
                                        ✕
                                    </button>
                                </div>
                            </div>
                        ))}
                    </div>

                    <div className="cart-footer-bar">
                        <div style={{ fontSize: '1.2rem', fontWeight: 700 }}>
                            итого к оплате: <span style={{ color: 'var(--pink-main)' }}>{totalPrice} ₽</span>
                        </div>

                        <button
                            type="button"
                            className="btn-pink"
                            disabled={submitting}
                            onClick={handleCheckout}
                        >
                            {submitting ? 'оформление...' : 'оформить заказ ♡'}
                        </button>
                    </div>
                </>
            )}
        </div>
    );
}
