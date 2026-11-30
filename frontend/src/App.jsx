import { Routes, Route, Navigate } from 'react-router-dom';
import { useApp } from './context/AppContext';
import Header from './components/Header';
import Footer from './components/Footer';

import CatalogPage from './pages/CatalogPage';
import ProductDetailsPage from './pages/ProductDetailsPage';
import LoginPage from './pages/LoginPage';
import CartPage from './pages/CartPage';
import UserOrdersPage from './pages/UserOrdersPage';
import ModeratorOrdersPage from './pages/ModeratorOrdersPage';
import AnalyticsPage from './pages/AnalyticsPage';

function ProtectedRoute({ allowedRoles, children }) {
    const { effectiveRole } = useApp();
    if (!allowedRoles.includes(effectiveRole)) {
        return <Navigate to={effectiveRole === 'GUEST' ? '/login' : '/'} replace />;
    }
    return children;
}

export default function App() {
    return (
        <>
            <Header />

            <main className="main-container">
                <Routes>
                    <Route path="/" element={<CatalogPage />} />
                    <Route path="/products/:id" element={<ProductDetailsPage />} />
                    <Route path="/login" element={<LoginPage />} />

                    <Route
                        path="/cart"
                        element={
                            <ProtectedRoute allowedRoles={['USER']}>
                                <CartPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/orders"
                        element={
                            <ProtectedRoute allowedRoles={['USER']}>
                                <UserOrdersPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route
                        path="/moderator/orders"
                        element={
                            <ProtectedRoute allowedRoles={['MODERATOR']}>
                                <ModeratorOrdersPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/moderator/analytics"
                        element={
                            <ProtectedRoute allowedRoles={['MODERATOR']}>
                                <AnalyticsPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
            </main>

            <Footer />
        </>
    );
}