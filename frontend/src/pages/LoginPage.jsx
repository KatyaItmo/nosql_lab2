import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './LoginPage.css';

export default function LoginPage() {
    const [isRegister, setIsRegister] = useState(false);
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [wantModerator, setWantModerator] = useState(false);
    const [moderatorCode, setModeratorCode] = useState('');
    const [loading, setLoading] = useState(false);

    const { apiCall, loginSuccess } = useApp();
    const navigate = useNavigate();

    const handleToggleMode = () => {
        setIsRegister((prev) => !prev);
        setWantModerator(false);
        setModeratorCode('');
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        setLoading(true);

        try {
            if (isRegister) {
                const payload = {
                    username,
                    password,
                    moderatorCode: wantModerator ? moderatorCode : null,
                };
                const data = await apiCall(
                    () => axiosClient.post('/auth/register', payload),
                    `добро пожаловать в клуб, @${username} ♡`
                );
                loginSuccess(data);
            } else {
                const data = await apiCall(
                    () => axiosClient.post('/auth/login', { username, password }),
                    `с возвращением, @${username} ♡`
                );
                loginSuccess(data);
            }
            navigate('/');
        } catch {
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="login-wrapper">
            <div className="glass-card login-card">
                <h2 className="login-title">
                    {isRegister ? '🌸 регистрация в клубе' : '✨ вход в аккаунт'}
                </h2>
                <p className="login-subtitle">
                    {isRegister
                        ? 'создай профиль, чтобы заказывать штуки'
                        : 'введи логин и пароль от своего профиля'}
                </p>

                <form className="login-form" onSubmit={handleSubmit}>
                    <div className="form-group">
                        <label className="form-label">логин</label>
                        <input
                            type="text"
                            className="pink-input"
                            placeholder="тихо, не спеша, не пержа, cheremsha"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            required
                        />
                    </div>

                    <div className="form-group">
                        <label className="form-label">пароль</label>
                        <input
                            type="password"
                            className="pink-input"
                            placeholder="••••••••"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            required
                        />
                    </div>

                    {isRegister && (
                        <>
                            <label className="moderator-checkbox-row">
                                <input
                                    type="checkbox"
                                    checked={wantModerator}
                                    onChange={(e) => {
                                        setWantModerator(e.target.checked);
                                        if (!e.target.checked) setModeratorCode('');
                                    }}
                                />
                                <span>🛡️ зарегистрироваться как модератор</span>
                            </label>

                            {wantModerator && (
                                <div className="form-group">
                                    <label className="form-label">секретный код модератора</label>
                                    <input
                                        type="password"
                                        className="pink-input"
                                        placeholder="введи секретный код..."
                                        value={moderatorCode}
                                        onChange={(e) => setModeratorCode(e.target.value)}
                                        required
                                    />
                                </div>
                            )}
                        </>
                    )}

                    <button type="submit" className="btn-pink login-submit-btn" disabled={loading}>
                        {loading
                            ? 'загрузка...'
                            : isRegister
                                ? 'зарегистрироваться ♡'
                                : 'войти ♡'}
                    </button>
                </form>

                <div className="login-switch-wrapper">
                    <button type="button" className="link-switch-btn" onClick={handleToggleMode}>
                        {isRegister
                            ? 'уже есть аккаунт? войти ♡'
                            : 'нет аккаунта? зарегистрироваться ♡'}
                    </button>
                </div>
            </div>
        </div>
    );
}
