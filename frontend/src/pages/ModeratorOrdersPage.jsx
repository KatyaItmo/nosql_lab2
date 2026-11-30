import { useEffect, useState, useCallback } from 'react';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './OrdersPage.css';
import { MODERATOR_STATUS_FILTERS, getStatusLabel } from '../constants/orderStatuses';

export default function ModeratorOrdersPage() {
    const { regionNode, ordersVersion, apiCall } = useApp();

    const [orders, setOrders] = useState([]);
    const [statusFilter, setStatusFilter] = useState('');
    const [page, setPage] = useState(0);
    const [hasNext, setHasNext] = useState(false);
    const [loading, setLoading] = useState(false);

    const [expandedDetails, setExpandedDetails] = useState({});

    const PAGE_SIZE = 6;

    const fetchOrders = useCallback(async () => {
        setLoading(true);
        try {
            const params = { page, size: PAGE_SIZE };
            if (statusFilter) params.status = statusFilter;

            const data = await apiCall(() => axiosClient.get('/orders/moderator', { params }));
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

    const handleModerate = async (orderId, decision) => {
        try {
            await apiCall(
                () => axiosClient.patch(`/orders/${orderId}/moderate`, null, { params: { decision } }),
                `заказ переведен в статус '${decision}' ✨`
            );
            await fetchOrders();
            if (expandedDetails[orderId]) {
                const fresh = await axiosClient.get(`/orders/${orderId}`);
                setExpandedDetails((prev) => ({ ...prev, [orderId]: fresh.data }));
            }
        } catch {
        }
    };

    const handleResolveConflict = async (orderId) => {
        try {
            const resolved = await apiCall(
                () => axiosClient.post(`/orders/${orderId}/resolve`),
                'реплики заказа синхронизированы ♡'
            );
            setExpandedDetails((prev) => ({ ...prev, [orderId]: resolved }));
            await fetchOrders();
        } catch {
        }
    };

    return (
        <div className="glass-card">
            <div className="orders-header">
                <h2 className="orders-title">📋 управление заказами клуба</h2>
                <button type="button" className="btn-outline" onClick={fetchOrders} disabled={loading}>
                    {loading ? 'загрузка...' : 'обновить ♡'}
                </button>
            </div>

            <div className="status-filters">
                {MODERATOR_STATUS_FILTERS.map((st) => (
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
                <div className="empty-state">заказов не найдено 🌸</div>
            ) : (
                <div className="orders-list">
                    {orders.map((order) => {
                        const details = expandedDetails[order.id];

                        return (
                            <div key={order.id} className="order-card">
                                <div className="order-card-top">
                                    <div>
                                        <span style={{ fontWeight: 700 }}>{order.id}</span>
                                        <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginTop: '4px' }}>
                                            покупатель: <b style={{ color: 'var(--pink-hover)' }}>@{order.customerUsername}</b> •{' '}
                                            {new Date(order.createdAt).toLocaleString('ru-RU')}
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

                                {order.hasConflicts && (
                                    <div className="conflict-badge">
                                        ⚠️ обнаружена рассинхронизация реплик заказа (EU / US)
                                    </div>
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

                                        {details.conflicts?.length > 0 && (
                                            <div style={{ marginTop: '8px' }}>
                                                <button
                                                    type="button"
                                                    className="btn-pink"
                                                    onClick={() => handleResolveConflict(order.id)}
                                                >
                                                    синхронизировать реплики заказа ♡
                                                </button>
                                            </div>
                                        )}
                                    </div>
                                )}

                                <div className="order-actions-row">
                                    <button
                                        type="button"
                                        className="btn-outline"
                                        onClick={() => handleToggleDetails(order.id)}
                                    >
                                        {details ? 'скрыть детали ▲' : 'подробнее ▼'}
                                    </button>

                                    {order.status === 'CONFIRMED' && (
                                        <>
                                            <button
                                                type="button"
                                                className="btn-pink"
                                                onClick={() => handleModerate(order.id, 'ACCEPTED')}
                                            >
                                                принять ✓
                                            </button>
                                            <button
                                                type="button"
                                                className="btn-danger"
                                                onClick={() => handleModerate(order.id, 'REJECTED')}
                                            >
                                                отклонить ✕
                                            </button>
                                        </>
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
