import { useEffect, useState, useCallback } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './ProductDetailsPage.css';

export default function ProductDetailsPage() {
    const { id } = useParams();
    const navigate = useNavigate();
    const { effectiveRole, regionNode, productsVersion, apiCall } = useApp();

    const [product, setProduct] = useState(null);
    const [loading, setLoading] = useState(true);

    const [quantity, setQuantity] = useState(0);

    const [isEditing, setIsEditing] = useState(false);
    const [editName, setEditName] = useState('');
    const [editPrice, setEditPrice] = useState('');
    const [editDescription, setEditDescription] = useState('');
    const [editTagsText, setEditTagsText] = useState('');
    const [newFiles, setNewFiles] = useState([]);
    const [saving, setSaving] = useState(false);

    const fetchProduct = useCallback(async () => {
        setLoading(true);
        try {
            const data = await apiCall(() => axiosClient.get(`/products/${id}`));
            setProduct(data);
            setEditName(data.name || '');
            setEditPrice(data.price || '');
            setEditDescription(data.description || '');
            setEditTagsText((data.tags || []).join(', '));
        } catch {
            navigate('/');
        } finally {
            setLoading(false);
        }
    }, [id, regionNode, effectiveRole, apiCall, navigate]);

    useEffect(() => {
        fetchProduct();
    }, [fetchProduct]);

    const handleAddToCart = async () => {
        if (quantity <= 0) return;
        try {
            await apiCall(
                () => axiosClient.post('/cart/items', null, { params: { productId: product.id, quantity } }),
                `добавлено в корзину: ${quantity} шт. 🛒`
            );
            setQuantity(0);
        } catch {
        }
    };

    const handleUpdate = async (e) => {
        e.preventDefault();
        setSaving(true);
        try {
            const parsedTags = editTagsText
                .split(',')
                .map((t) => t.trim())
                .filter(Boolean);

            const payload = {
                name: editName.trim(),
                description: editDescription.trim(),
                price: Number(editPrice),
                tags: parsedTags,
            };

            const formData = new FormData();
            formData.append('product', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
            newFiles.forEach((f) => formData.append('files', f));

            const updated = await apiCall(
                () => axiosClient.put(`/products/${product.id}`, formData),
                'товар успешно обновлен ✨'
            );
            setProduct(updated);
            setNewFiles([]);
            setIsEditing(false);
        } catch {
            // Ошибка в Toast
        } finally {
            setSaving(false);
        }
    };

    const handleRemoveImage = async (filename) => {
        try {
            const updated = await apiCall(
                () => axiosClient.delete(`/products/${product.id}/attachments/${encodeURIComponent(filename)}`),
                `картинка '${filename}' удалена`
            );
            setProduct(updated);
        } catch {
        }
    };

    const handleDeleteProduct = async () => {
        if (!window.confirm(`точно удалить товар '${product.name}'?`)) return;
        try {
            await apiCall(() => axiosClient.delete(`/products/${product.id}`), 'товар удален');
            navigate('/');
        } catch {
        }
    };

    const handleResolveConflicts = async () => {
        try {
            const resolved = await apiCall(
                () => axiosClient.post(`/products/${product.id}/resolve`),
                'реплики успешно синхронизированы, теги объединены ♡'
            );
            setProduct(resolved);
        } catch {
        }
    };

    if (loading || !product) {
        return <div className="glass-card">загрузка карточки товара...</div>;
    }

    const calculatedSubtotal = (Number(product.price) * quantity).toFixed(2);

    return (
        <div className="glass-card">
            <div className="details-top-bar">
                <Link to="/" className="btn-outline">
                    {"<-"} в каталог
                </Link>

                {effectiveRole === 'MODERATOR' && (
                    <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                        <button
                            type="button"
                            className="btn-outline"
                            onClick={() => setIsEditing((prev) => !prev)}
                        >
                            {isEditing ? 'отменить правку ✕' : '✏️ редактировать'}
                        </button>
                        <button type="button" className="btn-danger" onClick={handleDeleteProduct}>
                            удалить товар 🗑️
                        </button>
                    </div>
                )}
            </div>

            {effectiveRole === 'MODERATOR' && product.conflicts?.length > 0 && (
                <div className="conflict-panel" style={{ marginBottom: '20px' }}>
                    <div style={{ fontWeight: 700, color: '#ff9eb0' }}>
                        ⚠️ обнаружена рассинхронизация реплик между узлами кластера!
                    </div>
                    <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                        конфликтующие ревизии: {product.conflicts.join(', ')}
                    </div>
                    <div>
                        <button type="button" className="btn-pink" onClick={handleResolveConflicts}>
                            синхронизировать версии (слить теги) ♡
                        </button>
                    </div>
                </div>
            )}

            {effectiveRole === 'MODERATOR' && isEditing ? (
                <form className="glass-card" style={{ display: 'flex', flexDirection: 'column', gap: '12px' }} onSubmit={handleUpdate}>
                    <h3 style={{ color: 'var(--pink-main)' }}>✏️ редактирование товара</h3>

                    <input
                        type="text"
                        className="pink-input"
                        value={editName}
                        onChange={(e) => setEditName(e.target.value)}
                        required
                    />
                    <input
                        type="number"
                        step="0.01"
                        min="0.01"
                        className="pink-input"
                        value={editPrice}
                        onChange={(e) => setEditPrice(e.target.value)}
                        required
                    />
                    <input
                        type="text"
                        className="pink-input"
                        placeholder="метки через запятую..."
                        value={editTagsText}
                        onChange={(e) => setEditTagsText(e.target.value)}
                    />
                    <textarea
                        className="pink-input"
                        rows="4"
                        value={editDescription}
                        onChange={(e) => setEditDescription(e.target.value)}
                        required
                    />

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                        <label style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                            добавить новые картинки (существующие останутся):
                        </label>
                        <input
                            type="file"
                            accept="image/*"
                            multiple
                            className="pink-input"
                            onChange={(e) => setNewFiles(Array.from(e.target.files || []))}
                        />
                    </div>

                    <button type="submit" className="btn-pink" disabled={saving}>
                        {saving ? 'сохранение...' : 'сохранить изменения ♡'}
                    </button>
                </form>
            ) : (
                <div className="details-layout">
                    <div>
                        {product.images?.length > 0 ? (
                            <div className="gallery-grid">
                                {product.images.map((img) => (
                                    <div key={img.filename} className="gallery-item">
                                        <img src={`${img.url}?node=${regionNode}`} alt={img.filename} />
                                        {effectiveRole === 'MODERATOR' && (
                                            <button
                                                type="button"
                                                className="delete-img-btn"
                                                onClick={() => handleRemoveImage(img.filename)}
                                                title="удалить картинку"
                                            >
                                                ✕
                                            </button>
                                        )}
                                    </div>
                                ))}
                            </div>
                        ) : (
                            <div className="product-img-box" style={{ height: '240px' }}>
                                нет прикрепленных фото 🌸
                            </div>
                        )}
                    </div>

                    <div className="details-info">
                        <h1 className="details-title">{product.name}</h1>
                        <div className="product-price" style={{ fontSize: '1.4rem' }}>
                            {product.price} ₽ / шт.
                        </div>

                        {product.tags?.length > 0 && (
                            <div className="tags-row">
                                {product.tags.map((t, idx) => (
                                    <span key={`${t}-${idx}`} className="tag-chip" style={{ cursor: 'default' }}>
                                        #{t}
                                    </span>
                                ))}
                            </div>
                        )}

                        <p className="details-desc">{product.description}</p>

                        {effectiveRole === 'USER' && (
                            <div className="cart-controls-box">
                                <div className="qty-row">
                                    <span style={{ fontSize: '0.88rem', color: 'var(--text-muted)' }}>количество:</span>
                                    <button
                                        type="button"
                                        className="qty-btn"
                                        disabled={quantity === 0}
                                        onClick={() => setQuantity((q) => Math.max(0, q - 1))}
                                    >
                                        -
                                    </button>
                                    <span style={{ fontWeight: 700, minWidth: '24px', textAlign: 'center' }}>{quantity}</span>
                                    <button
                                        type="button"
                                        className="qty-btn"
                                        onClick={() => setQuantity((q) => q + 1)}
                                    >
                                        +
                                    </button>
                                    <span style={{ marginLeft: 'auto', fontWeight: 700, color: 'var(--pink-hover)' }}>
                    итого: {calculatedSubtotal} ₽
                  </span>
                                </div>

                                <button
                                    type="button"
                                    className="btn-pink"
                                    disabled={quantity === 0}
                                    onClick={handleAddToCart}
                                >
                                    добавить в корзину 🛒
                                </button>
                            </div>
                        )}
                    </div>
                </div>
            )}
        </div>
    );
}
