// ==========================================
// CENTRAL CONFIGURATION
// ==========================================
const CONFIG = {
    API_BASE_URL: (window.location.protocol === 'http:' || window.location.protocol === 'https:')
        ? `${window.location.origin}/api`
        : 'http://localhost:8080/api',
    TOKEN_KEY: 'token',
    USER_KEY: 'user_info'
};

// ==========================================
// XSS & URL SANITIZATION HELPERS (GLOBAL)
// ==========================================
window.escapeHtml = function(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
};

window.sanitizeImageUrl = function(url, fallback = '') {
    if (!url || typeof url !== 'string') return fallback;
    const trimmed = url.trim();
    if (trimmed.startsWith('https://') || trimmed.startsWith('http://') || trimmed.startsWith('/') ||
        /^data:image\/(jpeg|jpg|png|webp|gif);base64,/i.test(trimmed)) {
        return trimmed;
    }
    return fallback;
};

// ==========================================
// AUTHENTICATION & USER MANAGEMENT
// ==========================================
const Auth = {
    getToken: () => localStorage.getItem(CONFIG.TOKEN_KEY),

    setToken: (token) => localStorage.setItem(CONFIG.TOKEN_KEY, token),

    removeToken: () => {
        localStorage.removeItem(CONFIG.TOKEN_KEY);
        localStorage.removeItem(CONFIG.USER_KEY);
        localStorage.removeItem('userId'); // FIX: Ensure ID is securely wiped on logout
    },

    isAuthenticated: () => !!localStorage.getItem(CONFIG.TOKEN_KEY),

    setUser: (user) => {
        localStorage.setItem(CONFIG.USER_KEY, JSON.stringify(user));

        // FIX: Explicitly save the userId to local storage so script.js and my-orders can easily find it!
        if (user && user.id) {
            localStorage.setItem('userId', user.id);
        }
    },

    getUser: () => {
        const user = localStorage.getItem(CONFIG.USER_KEY);
        try {
            return user ? JSON.parse(user) : null;
        } catch (e) {
            console.error("Error parsing user data from localStorage", e);
            return null;
        }
    },

    // Check if current user has an admin role
    isAdmin: () => {
        const user = Auth.getUser();
        if (!user) return false;
        return !!(user.roles && (user.roles.includes('ROLE_ADMIN') || user.roles.includes('ADMIN')));
    },

    logout: () => {
        Auth.removeToken();
        const isInAdmin = window.location.pathname.includes('/Admin/');
        // UPDATED: Admin goes to login.html, Customer goes to index.html
        window.location.href = isInAdmin ? '../login.html' : 'index.html';
    }
};

// ==========================================
// CENTRALIZED API REQUEST WRAPPER
// ==========================================
const Api = {
    async request(endpoint, options = {}) {
        // Automatically ensure the endpoint starts with a slash
        let finalEndpoint = endpoint.startsWith('/') ? endpoint : `/${endpoint}`;

        // Safeguard: If endpoint already includes '/api', remove it so we don't get '/api/api/...'
        if (finalEndpoint.startsWith('/api/')) {
            finalEndpoint = finalEndpoint.replace('/api', '');
        }

        const url = `${CONFIG.API_BASE_URL}${finalEndpoint}`;

        const headers = {
            'Content-Type': 'application/json',
            ...options.headers
        };

        const token = Auth.getToken();
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        try {
            const response = await fetch(url, config);

            const isAuthEndpoint = endpoint.includes('/auth/');

            // Handle 401 Unauthorized (Expired or Invalid Token)
            if (response.status === 401 && !isAuthEndpoint) {
                Auth.removeToken();
                const isInAdmin = window.location.pathname.includes('/Admin/');
                // UPDATED: Admin goes to login.html, Customer goes to index.html
                window.location.href = isInAdmin ? '../login.html' : 'index.html';
                throw new Error('Session expired. Please log in again.');
            }

            // Handle 403 Forbidden (Valid Token, but lacking Roles/Permissions)
            if (response.status === 403 && !isAuthEndpoint) {
                const isInAdmin = window.location.pathname.includes('/Admin/');
                if (isInAdmin) {
                    // ONLY redirect if the user is explicitly NOT an admin.
                    if (!Auth.isAdmin()) {
                        window.location.href = '../index.html';
                        throw new Error('Access denied. Admin privileges required.');
                    } else {
                        // If they are an Admin, DO NOT redirect. Just log the error so the page stays open.
                        console.warn(`API 403 Forbidden on ${endpoint}. Check Spring Security @PreAuthorize rules.`);
                    }
                }
            }

            // SAFELY parse JSON (prevents crash on empty responses like DELETE or PATCH)
            const text = await response.text();
            let data = {};
            if (text) {
                try {
                    data = JSON.parse(text);
                } catch (e) {
                    data = { message: text }; // Fallback if backend returns plain text
                }
            }

            if (!response.ok) {
                throw new Error(data.message || data.error || `API request failed with status ${response.status}`);
            }

            return data;
        } catch (error) {
            console.error(`Error in API request to ${endpoint}:`, error);
            throw error;
        }
    },

    get: (endpoint) => Api.request(endpoint, { method: 'GET' }),

    post: (endpoint, data) => Api.request(endpoint, {
        method: 'POST',
        body: JSON.stringify(data)
    }),

    put: (endpoint, data) => Api.request(endpoint, {
        method: 'PUT',
        body: JSON.stringify(data)
    }),

    patch: (endpoint, data) => Api.request(endpoint, {
        method: 'PATCH',
        body: data ? JSON.stringify(data) : undefined
    }),

    delete: (endpoint) => Api.request(endpoint, { method: 'DELETE' })
};

// ==========================================
// BULLETPROOF STORE THEME TOGGLE
// ==========================================
document.addEventListener('DOMContentLoaded', () => {
    const themeToggleBtn = document.getElementById('themeToggle');

    // Only run if the button actually exists on the page
    if (themeToggleBtn) {
        const themeIcon = themeToggleBtn.querySelector('i');
        const htmlElement = document.documentElement; // Targets the <html> root tag

        // 1. Check existing storage or system preference
        const savedTheme = localStorage.getItem('store-theme');
        const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;

        // 2. Apply theme on initial load
        if (savedTheme === 'dark' || (!savedTheme && prefersDark)) {
            htmlElement.classList.add('dark-mode');
            if (themeIcon) {
                themeIcon.classList.remove('fa-moon');
                themeIcon.classList.add('fa-sun');
            }
        } else {
            htmlElement.classList.remove('dark-mode');
            if (themeIcon) {
                themeIcon.classList.remove('fa-sun');
                themeIcon.classList.add('fa-moon');
            }
        }

        // 3. Toggle theme when button is clicked
        themeToggleBtn.addEventListener('click', function(e) {
            e.preventDefault(); // Prevents page from jumping if it's an <a> tag

            htmlElement.classList.toggle('dark-mode');

            // Update icon and save preference safely
            const isDark = htmlElement.classList.contains('dark-mode');
            if (isDark) {
                if (themeIcon) {
                    themeIcon.classList.remove('fa-moon');
                    themeIcon.classList.add('fa-sun');
                }
                localStorage.setItem('store-theme', 'dark');
            } else {
                if (themeIcon) {
                    themeIcon.classList.remove('fa-sun');
                    themeIcon.classList.add('fa-moon');
                }
                localStorage.setItem('store-theme', 'light');
            }
        });
    }
});