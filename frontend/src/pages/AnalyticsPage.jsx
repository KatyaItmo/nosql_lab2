import { useEffect, useState, useCallback } from 'react';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './AnalyticsPage.css';

export default function AnalyticsPage() {
    const { regionNode, ordersVersion, apiCall } = useApp();

    const [stats, setStats] = useState(null);
    const [loading, setLoading] = useState(true);

    const fetchAnalytics = useCallback(async () => {
        setLoading(true);
        try {
            const data = await apiCall(() => axiosClient.get('/orders/analytics'));
            setStats(data);
        } catch {
        } finally {
            setLoading(false);
        }
    }, [regionNode, ordersVersion, apiCall]);

    useEffect(() => {
        fetchAnalytics();
    }, [fetchAnalytics]);

    return (
        <div className="glass-card">
            <div className="analytics-header">
                <h2 className="analytics-title">📊 аналитика заказов</h2>
                <button type="button" className="btn-outline" onClick={fetchAnalytics} disabled={loading}>
                    {loading ? 'расчет...' : 'пересчитать ♡'}
                </button>
            </div>

            {loading && !stats ? (
                <div>выполнение MapReduce-запроса в CouchDB...</div>
            ) : stats ? (
                <>
                    <div className="stats-grid">
                        <div className="stat-box highlight">
                            <div className="stat-value">
                                {Number(stats.averageStatusChanges).toFixed(2)}
                            </div>
                            <div className="stat-label">среднее число смен статуса</div>
                        </div>

                        <div className="stat-box">
                            <div className="stat-value">{stats.totalOrders}</div>
                            <div className="stat-label">всего заказов в базе</div>
                        </div>

                        <div className="stat-box">
                            <div className="stat-value">{stats.minStatusChanges}</div>
                            <div className="stat-label">минимум смен статуса</div>
                        </div>

                        <div className="stat-box">
                            <div className="stat-value">{stats.maxStatusChanges}</div>
                            <div className="stat-label">максимум смен статуса</div>
                        </div>
                    </div>

                    <div className="mapreduce-note">
                        <b style={{ color: 'var(--pink-hover)' }}>как это посчитано:</b> статистика рассчитана напрямую
                        внутри базы данных с помощью технологии MapReduce — система автоматически собирает данные по всем
                        заказам и сразу вычисляет итоговое среднее значение, не перегружая сервер лишними данными
                    </div>
                </>
            ) : null}
        </div>
    );
}
