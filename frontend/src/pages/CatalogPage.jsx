import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { useApp } from '../context/AppContext';
import './CatalogPage.css';

export default function CatalogPage() {
    const { effectiveRole, regionNode, productsVersion, apiCall } = useApp();

    const [items, setItems] = useState([]);
    const [page, setPage] = useState(0);
    const [hasNext, setHasNext] = useState(false);
    const [tagInput, setTagInput] = useState('');
    const [activeTag, setActiveTag] = useState('');
    const [loading, setLoading] = useState(false);

    const [showCreateForm, setShowCreateForm] = useState(false);
    const [name, setName] = useState('');
    const [price, setPrice] = useState('');
    const [description, setDescription] = useState('');
    const [tagsText, setTagsText] = useState('');
    const [files, setFiles] = useState([]);
    const [creating, setCreating] = useState(false);

    const PAGE_SIZE = 6;

    const fetchProducts = useCallback(async () => {
        setLoading(true);
        try {
            const params = { page, size: PAGE_SIZE };
            if (activeTag) params.tag = activeTag;

            const data = await apiCall(() => axiosClient.get('/products', { params }));
            setItems(data.items || []);
            setHasNext(Boolean(data.hasNext));
        } catch {
        } finally {
            setLoading(false);
        }
    }, [page, activeTag, regionNode, productsVersion, apiCall]);

    useEffect(() => {
        fetchProducts();
    }, [fetchProducts]);

    const handleFilterSubmit = (e) => {
        e.preventDefault();
        setPage(0);
        setActiveTag(tagInput.trim());
    };

    const handleTagChipClick = (tag) => {
        setTagInput(tag);
        setPage(0);
        setActiveTag(tag);
    };

    const handleResetFilter = () => {
        setTagInput('');
        setActiveTag('');
        setPage(0);
    };

    const handleAddToCart = async (productId, productName) => {
        try {
            await apiCall(
                () => axiosClient.post('/cart/items', null, { params: { productId, quantity: 1 } }),
                `'${productName}' добавлен в корзину 🛒`
            );
        } catch {
        }
    };

    const handleCreateProduct = async (e) => {
        e.preventDefault();
        setCreating(true);
        try {
            const parsedTags = Array.from(
                new Set(tagsText.split(',').map((t) => t.trim()).filter(Boolean))
            );

            const productPayload = {
                name: name.trim(),
                description: description.trim(),
                price: Number(price),
                tags: parsedTags,
            };

            const formData = new FormData();
            formData.append('product', new Blob([JSON.stringify(productPayload)], { type: 'application/json' }));
            files.forEach((f) => formData.append('files', f));

            await apiCall(
                () => axiosClient.post('/products', formData),
                `товар '${productPayload.name}' создан ✨`
            );

            setName('');
            setPrice('');
            setDescription('');
            setTagsText('');
            setFiles([]);
            setShowCreateForm(false);
            setPage(0);
            await fetchProducts();
        } catch {
        } finally {
            setCreating(false);
        }
    };

    return (
        <div className="glass-card">
            <div className="catalog-header">
                <h2 className="catalog-title">🌸 каталог товаров</h2>

                <div style={{ display: 'flex', gap: '10px' }}>
                    <button type="button" className="btn-outline" onClick={fetchProducts} disabled={loading}>
                        {loading ? 'загрузка...' : 'обновить список ♡'}
                    </button>

                    {effectiveRole === 'MODERATOR' && (
                        <button
                            type="button"
                            className="btn-pink"
                            onClick={() => setShowCreateForm((prev) => !prev)}
                        >
                            {showCreateForm ? 'закрыть форму ✕' : '+ новый товар ♡'}
                        </button>
                    )}
                </div>
            </div>

            {effectiveRole === 'MODERATOR' && showCreateForm && (
                <form className="glass-card create-product-form" onSubmit={handleCreateProduct}>
                    <h3 style={{ color: 'var(--pink-main)' }}>✨ добавление нового товара</h3>

                    <div className="create-form-grid">
                        <input
                            type="text"
                            className="pink-input"
                            placeholder="название товара (например, Секрет бобра)"
                            value={name}
                            onChange={(e) => setName(e.target.value)}
                            required
                        />
                        <input
                            type="number"
                            step="0.01"
                            min="0.01"
                            className="pink-input"
                            placeholder="цена в ₽ (например, 1488)"
                            value={price}
                            onChange={(e) => setPrice(e.target.value)}
                            required
                        />
                    </div>

                    <input
                        type="text"
                        className="pink-input"
                        placeholder="метки через запятую (например: six-seven, kitten, cheremsha)"
                        value={tagsText}
                        onChange={(e) => setTagsText(e.target.value)}
                    />

                    <textarea
                        className="pink-input"
                        rows="3"
                        placeholder="описание товара..."
                        value={description}
                        onChange={(e) => setDescription(e.target.value)}
                        required
                    />

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                        <label style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                            прикрепить картинки:
                        </label>
                        <input
                            type="file"
                            accept="image/*"
                            multiple
                            className="pink-input"
                            onChange={(e) => setFiles(Array.from(e.target.files || []))}
                        />
                    </div>

                    <button type="submit" className="btn-pink" disabled={creating}>
                        {creating ? 'сохранение...' : 'создать товар ♡'}
                    </button>
                </form>
            )}

            <form className="catalog-toolbar" onSubmit={handleFilterSubmit}>
                <input
                    type="text"
                    className="pink-input"
                    placeholder="фильтр по метке..."
                    value={tagInput}
                    onChange={(e) => setTagInput(e.target.value)}
                />
                <button type="submit" className="btn-pink">
                    найти ♡
                </button>
                {activeTag && (
                    <button type="button" className="btn-outline" onClick={handleResetFilter}>
                        сбросить: #{activeTag} ✕
                    </button>
                )}
            </form>

            {items.length === 0 && !loading ? (
                <div className="empty-state">
                    <div>у нас пока нет товаров по этому запросу, мы бомжи 💔</div>
                </div>
            ) : (
                <div className="products-grid">
                    {items.map((product) => (
                        <div key={product.id} className="glass-card product-card">
                            <div>
                                <Link to={`/products/${product.id}`} className="product-img-box">
                                    {product.previewImageUrl ? (
                                        <img
                                            src={`${product.previewImageUrl}?node=${regionNode}`}
                                            alt={product.name}
                                        />
                                    ) : (
                                        <span>нет фото 🌸</span>
                                    )}
                                </Link>

                                <div style={{ marginTop: '12px', display: 'flex', flexDirection: 'column', gap: '6px' }}>
                                    <Link to={`/products/${product.id}`} className="product-name">
                                        {product.name}
                                    </Link>
                                    <div className="product-price">{product.price} ₽</div>

                                    {effectiveRole === 'MODERATOR' && product.hasConflicts && (
                                        <div className="conflict-badge">
                                            ⚠️ рассинхронизация реплик (EU / US)
                                        </div>
                                    )}

                                    {product.tags?.length > 0 && (
                                        <div className="tags-row">
                                            {product.tags.map((t, idx) => (
                                                <span
                                                    key={`${t}-${idx}`}
                                                    className="tag-chip"
                                                    onClick={() => handleTagChipClick(t)}
                                                    title="нажми, чтобы отфильтровать по метке"
                                                >
                                                    #{t}
                                                </span>
                                            ))}
                                        </div>
                                    )}
                                </div>
                            </div>

                            <div className="product-actions">
                                <Link to={`/products/${product.id}`} className="btn-outline" style={{ flex: 1, justifyContent: 'center' }}>
                                    подробнее
                                </Link>

                                {effectiveRole === 'USER' && (
                                    <button
                                        type="button"
                                        className="btn-pink"
                                        onClick={() => handleAddToCart(product.id, product.name)}
                                        title="добавить в корзину"
                                    >
                                        + 🛒
                                    </button>
                                )}
                            </div>
                        </div>
                    ))}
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

                    <span style={{ color: 'var(--text-muted)', fontSize: '0.9rem' }}>
            страница {page + 1}
          </span>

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