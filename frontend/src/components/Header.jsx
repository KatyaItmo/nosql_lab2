import { NavLink, Link } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import './Header.css';

export default function Header() {
    const {
        user,
        effectiveRole,
        isRealModerator,
        actAsUser,
        toggleActAsUser,
        regionNode,
        changeRegion,
        logout,
    } = useApp();

    return (
        <header className="site-header">
            <div className="header-top">
                <Link to="/" className="brand-title">
                    ✨ MOG fitness club
                </Link>

                <div className="header-controls">
                    <select
                        className="region-select"
                        value={regionNode}
                        onChange={(e) => changeRegion(e.target.value)}
                        title="выбор регионального узла БД"
                    >
                        <option value="1">🌍 EU-West (Узел 1)</option>
                        <option value="2">🌎 US-East (Узел 2)</option>
                    </select>

                    {isRealModerator && (
                        <button type="button" className="btn-outline" onClick={toggleActAsUser}>
                            {actAsUser ? '🛍️ вид: покупатель' : '🛡️ вид: модер'}
                        </button>
                    )}

                    {user && (
                        <>
              <span className="user-badge">
                @{user.username} ({effectiveRole.toLowerCase()})
              </span>
                            <button type="button" className="btn-outline" onClick={logout}>
                                выйти
                            </button>
                        </>
                    )}
                </div>
            </div>

            <nav className="header-nav">
                <NavLink to="/" end className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                    каталог ♡
                </NavLink>

                {effectiveRole === 'GUEST' && (
                    <NavLink to="/login" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                        войти / рег ♡
                    </NavLink>
                )}

                {effectiveRole === 'USER' && (
                    <>
                        <NavLink to="/cart" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                            корзина 🛒
                        </NavLink>
                        <NavLink to="/orders" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                            мои заказы 📦
                        </NavLink>
                    </>
                )}

                {effectiveRole === 'MODERATOR' && (
                    <>
                        <NavLink to="/moderator/orders" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                            заказы клуба 📋
                        </NavLink>
                        <NavLink to="/moderator/analytics" className={({ isActive }) => `nav-tab ${isActive ? 'active' : ''}`}>
                            аналитика 📊
                        </NavLink>
                    </>
                )}
            </nav>
        </header>
    );
}
