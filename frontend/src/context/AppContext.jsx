import { createContext, useContext, useEffect, useState, useCallback } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import axiosClient from '../api/axiosClient';

const AppContext = createContext(null);

export function AppProvider({ children }) {
    const [user, setUser] = useState(() => {
        const saved = localStorage.getItem('user');
        return saved ? JSON.parse(saved) : null;
    });

    const [regionNode, setRegionNode] = useState(() => localStorage.getItem('regionNode') || '1');

    const [actAsUser, setActAsUser] = useState(() => localStorage.getItem('actAsUser') === 'true');

    const [productsVersion, setProductsVersion] = useState(0);
    const [ordersVersion, setOrdersVersion] = useState(0);

    const [toasts, setToasts] = useState([]);

    const showToast = useCallback((message, type = 'info') => {
        const id = Date.now() + Math.random();
        setToasts((prev) => [...prev, { id, message, type }]);
        setTimeout(() => {
            setToasts((prev) => prev.filter((t) => t.id !== id));
        }, 3500);
    }, []);

    const apiCall = useCallback(async (requestFn, successMsg = null) => {
        try {
            const response = await requestFn();
            if (successMsg) {
                showToast(successMsg, 'success');
            }
            return response.data;
        } catch (err) {
            const msg = err.response?.data?.message || err.message || 'ошибка соединения с сервером';
            showToast(`⚠️ ${msg}`, 'error');
            throw err;
        }
    }, [showToast]);

    const loginSuccess = (authData) => {
        localStorage.setItem('token', authData.token);
        localStorage.setItem('user', JSON.stringify(authData.user));
        localStorage.removeItem('actAsUser');
        setActAsUser(false);
        setUser(authData.user);
    };

    const logout = async () => {
        try {
            await axiosClient.post('/auth/logout');
        } catch {
        } finally {
            localStorage.removeItem('token');
            localStorage.removeItem('user');
            localStorage.removeItem('actAsUser');
            setActAsUser(false);
            setUser(null);
            showToast('вы вышли из аккаунта ♡');
        }
    };

    const changeRegion = (newNode) => {
        localStorage.setItem('regionNode', newNode);
        setRegionNode(newNode);
        const label = newNode === '1' ? 'EU-West (европа)' : 'US-East (США)';
        showToast(`🌍 сервер переключен на ${label}`);
    };

    const toggleActAsUser = () => {
        const next = !actAsUser;
        localStorage.setItem('actAsUser', String(next));
        setActAsUser(next);
        showToast(next ? '🛍️ режим покупателя включен' : '🛡️ режим модератора возвращен');
    };

    useEffect(() => {
        const client = new Client({
            webSocketFactory: () => new SockJS('/ws'),
            reconnectDelay: 5000,
            onConnect: () => {
                client.subscribe('/topic/products', () => {
                    setProductsVersion((v) => v + 1);
                });
                client.subscribe('/topic/orders', () => {
                    setOrdersVersion((v) => v + 1);
                });
            },
        });

        client.activate();
        return () => {client.deactivate()};
    }, []);

    const isRealModerator = user?.role === 'MODERATOR';
    const effectiveRole = !user ? 'GUEST' : (isRealModerator && !actAsUser ? 'MODERATOR' : 'USER');

    const [pendingConfirms, setPendingConfirms] = useState(() => {
        const saved = localStorage.getItem('pendingOrderConfirms');
        if (!saved) return {};
        const parsed = JSON.parse(saved);
        const now = Date.now();
        return Object.fromEntries(
            Object.entries(parsed).filter(([, info]) => info.expiresAt > now)
        );
    });

    const savePendingConfirm = useCallback((orderId, code, expiresInSeconds) => {
        setPendingConfirms((prev) => {
            const updated = {
                ...prev,
                [orderId]: { code, expiresAt: Date.now() + expiresInSeconds * 1000 },
            };
            localStorage.setItem('pendingOrderConfirms', JSON.stringify(updated));
            return updated;
        });
    }, []);

    const clearPendingConfirm = useCallback((orderId) => {
        setPendingConfirms((prev) => {
            const updated = { ...prev };
            delete updated[orderId];
            localStorage.setItem('pendingOrderConfirms', JSON.stringify(updated));
            return updated;
        });
    }, []);

    useEffect(() => {
        const entries = Object.entries(pendingConfirms);
        if (entries.length === 0) return;

        const interval = setInterval(() => {
            const now = Date.now();
            let expiredCount = 0;

            setPendingConfirms((prev) => {
                const next = {};
                for (const [id, info] of Object.entries(prev)) {
                    if (info.expiresAt > now) {
                        next[id] = info;
                    } else {
                        expiredCount++;
                    }
                }
                if (expiredCount > 0) {
                    localStorage.setItem('pendingOrderConfirms', JSON.stringify(next));
                }
                return expiredCount > 0 ? next : prev;
            });

            if (expiredCount > 0) {
                showToast('⏰ время подтверждения заказа истекло — статус \'удален\'', 'error');
            }
        }, 1000);

        return () => clearInterval(interval);
    }, [pendingConfirms, showToast]);

    return (
        <AppContext.Provider
            value={{
                user,
                effectiveRole,
                isRealModerator,
                actAsUser,
                toggleActAsUser,
                regionNode,
                changeRegion,
                productsVersion,
                ordersVersion,
                showToast,
                apiCall,
                loginSuccess,
                logout,
                pendingConfirms,
                savePendingConfirm,
                clearPendingConfirm,
            }}
        >
            {children}

            <div className="toast-container">
                {toasts.map((t) => (
                    <div key={t.id} className={`toast-item ${t.type}`}>
                        {t.message}
                    </div>
                ))}
            </div>
        </AppContext.Provider>
    );
}

export const useApp = () => useContext(AppContext);
