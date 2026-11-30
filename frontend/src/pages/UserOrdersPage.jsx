import { useEffect, useState, useCallback } from 'react';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './OrdersPage.css';
import { USER_STATUS_FILTERS, getStatusLabel } from '../constants/orderStatuses';

export default function UserOrdersPage() {
    const {
        regionNode,
        ordersVersion,
        apiCall,
        pendingConfirms,
        clearPendingConfirm,
    } = useApp();

    const [orders, setOrders] = useState([]);
    const [statusFilter, setStatusFilter] = useState('');
    const [page, setPage] = useState(0);
    const [hasNext, setHasNext] = useState(false);
    const [loading, setLoading] = useState(false);

    const [expandedDetails, setExpandedDetails] = useState({});
    const [codeInputs, setCodeInputs] = useState({});

    const PAGE_SIZE = 6;

    const fetchOrders = useCallback(async () => {
        setLoading(true);
        try {
            const params = { page, size: PAGE_SIZE };
            if (statusFilter) params.status = statusFilter;

            const data = await apiCall(() => axiosClient.get('/orders/my', { params }));
            setOrders(data.items || []);
            setHasNext(Boolean(data.hasNext));
        } catch {
        } finally {
            setLoading(false);
        }
    }, [page, statusFilter, regionNode, ordersVersion, apiCall]);

    useEffect(() => {
        fetchOrders();
    }, [fetchOrders]);

    const handleToggleDetails = async (orderId) => {
        if (expandedDetails[orderId]) {
            setExpandedDetails((prev) => {
                const next = { ...prev };
                delete next[orderId];
                return next;
            });
            return;
        }
        try {
            const details = await apiCall(() => axiosClient.get(`/orders/${orderId}`));
            setExpandedDetails((prev) => ({ ...prev, [orderId]: details }));
        } catch {
        }
    };

    const handleConfirm = async (e, orderId) => {
        e.preventDefault();
        const code = codeInputs[orderId] || '';
        try {
            await apiCall(
                () => axiosClient.post(`/orders/${orderId}/confirm`, null, { params: { code } }),
                'заказ подтвержден! ожидай подтверждения модератором ✨'
            );
            clearPendingConfirm(orderId);
            await fetchOrders();
        } catch {
            await fetchOrders();
        }
    };

    const handleCancel = async (orderId) => {
        if (!window.confirm('точно отменить этот заказ?')) return;
        try {
            await apiCall(() => axiosClient.post(`/orders/${orderId}/cancel`), 'заказ отменен');
            clearPendingConfirm(orderId);
            await fetchOrders();
        } catch {
        }
    };

    return (
        <div className="glass-card">
            <div className="orders-header">
                <h2 className="orders-title">📦 мои заказы</h2>
                <button type="button" className="btn-outline" onClick={fetchOrders} disabled={loading}>
                    {loading ? 'загрузка...' : 'обновить ♡'}
                </button>
            </div>

            <div className="status-filters">
                {USER_STATUS_FILTERS.map((st) => (
                    <button
                        key={st || 'ALL'}
                        type="button"
                        className={`filter-pill ${statusFilter === st ? 'active' : ''}`}
                        onClick={() => {
                            setStatusFilter(st);
                            setPage(0);
                        }}
                    >
                        {getStatusLabel(st)}
                    </button>
                ))}
            </div>

            {orders.length === 0 && !loading ? (
                <div className="empty-state">заказов по выбранному фильтру пока нет 🌸</div>
            ) : (
                <div className="orders-list">
                    {orders.map((order) => {
                        const pendingInfo = pendingConfirms[order.id];
                        const details = expandedDetails[order.id];

                        return (
                            <div key={order.id} className="order-card">
                                <div className="order-card-top">
                                    <div>
                                        <span style={{ fontWeight: 700 }}>{order.id}</span>
                                        <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)', marginTop: '4px' }}>
                                            {new Date(order.createdAt).toLocaleString('ru-RU')} • позиций: {order.itemsCount}
                                        </div>
                                    </div>

                                    <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                                        <span style={{ fontWeight: 700, color: 'var(--pink-main)', fontSize: '1.1rem' }}>
                                          {order.totalPrice} ₽
                                        </span>
                                        <span className={`status-badge status-${order.status}`}>
                                          {getStatusLabel(order.status)}
                                        </span>
                                    </div>
                                </div>

                                {order.status === 'NEW' && (
                                    <form
                                        onSubmit={(e) => handleConfirm(e, order.id)}
                                        className="order-actions-row"
                                        style={{
                                            padding: '10px 12px',
                                            borderRadius: '12px',
                                            background: 'rgba(255, 79, 163, 0.1)',
                                            border: '1px dashed var(--pink-main)',
                                        }}
                                    >
                                        {pendingInfo && (
                                            <span style={{ fontSize: '0.82rem', color: 'var(--pink-hover)' }}>
                                                код: <b>{pendingInfo.code}</b>
                                            </span>
                                        )}
                                        <input
                                            type="text"
                                            maxLength={4}
                                            className="pink-input"
                                            style={{ width: '130px', padding: '6px 10px' }}
                                            placeholder="4 цифры..."
                                            value={codeInputs[order.id] || ''}
                                            onChange={(e) =>
                                                setCodeInputs((prev) => ({ ...prev, [order.id]: e.target.value }))
                                            }
                                            required
                                        />
                                        <button type="submit" className="btn-pink" style={{ padding: '6px 14px' }}>
                                            подтвердить ♡
                                        </button>
                                    </form>
                                )}

                                {details && (
                                    <div className="order-items-box">
                                        {details.items.map((it, idx) => (
                                            <div key={idx} style={{ display: 'flex', justifyContent: 'space-between' }}>
                                                <span>
                                                  {it.productName} ({it.price} ₽ × {it.quantity} шт.)
                                                </span>
                                                <b>{it.subtotal} ₽</b>
                                            </div>
                                        ))}
                                    </div>
                                )}

                                <div className="order-actions-row">
                                    <button
                                        type="button"
                                        className="btn-outline"
                                        onClick={() => handleToggleDetails(order.id)}
                                    >
                                        {details ? 'скрыть состав ▲' : 'состав заказа ▼'}
                                    </button>

                                    {(order.status === 'NEW' || order.status === 'CONFIRMED') && (
                                        <button
                                            type="button"
                                            className="btn-danger"
                                            onClick={() => handleCancel(order.id)}
                                        >
                                            отменить заказ ✕
                                        </button>
                                    )}
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}

            {(page > 0 || hasNext) && (
                <div className="pagination-bar">
                    <button
                        type="button"
                        className="btn-outline"
                        disabled={page === 0 || loading}
                        onClick={() => setPage((p) => p - 1)}
                    >
                        {"<-"} назад
                    </button>
                    <span style={{ color: 'var(--text-muted)' }}>страница {page + 1}</span>
                    <button
                        type="button"
                        className="btn-outline"
                        disabled={!hasNext || loading}
                        onClick={() => setPage((p) => p + 1)}
                    >
                        вперед {"->"}
                    </button>
                </div>
            )}
        </div>
    );
}
