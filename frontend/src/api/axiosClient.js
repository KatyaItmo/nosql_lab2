import axios from 'axios';

const axiosClient = axios.create({
    baseURL: '/api',
});

axiosClient.interceptors.request.use((config) => {
    const token = localStorage.getItem('token');
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }

    const node = localStorage.getItem('regionNode') || '1';
    config.params = {
        ...config.params,
        node: Number(node),
    };

    const actAsUser = localStorage.getItem('actAsUser') === 'true';
    if (actAsUser) {
        config.headers['X-Act-As-User'] = 'true';
    }

    return config;
});

axiosClient.interceptors.response.use(
    (response) => response,
    (error) => {
        if (error.response?.status === 401) {
            localStorage.removeItem('token');
            localStorage.removeItem('user');
            localStorage.removeItem('actAsUser');
            if (window.location.pathname !== '/login') {
                window.location.href = '/login';
            }
        }
        return Promise.reject(error);
    }
);

export default axiosClient;
