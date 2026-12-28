// ==========================================
// API CONFIGURATION
// ==========================================
const API_BASE_URL = (window.location.protocol === 'http:' || window.location.protocol === 'https:')
    ? window.location.origin
    : "http://localhost:8080";

// ==========================================
// BEAUTIFUL CUSTOM POPUP NOTIFICATIONS (GLOBAL)
// ==========================================
window.showCustomAlert = function(message, type = 'info') {
    let alertContainer = document.getElementById('custom-alert-container');
    if (!alertContainer) {
        alertContainer = document.createElement('div');
        alertContainer.id = 'custom-alert-container';
        document.body.appendChild(alertContainer);

        const style = document.createElement('style');
        style.innerHTML = `
            #custom-alert-container { position: fixed; top: 20px; right: 20px; z-index: 999999; display: flex; flex-direction: column; gap: 15px; }
            .custom-alert { min-width: 280px; max-width: 350px; padding: 16px 20px; border-radius: 12px; background: #ffffff; box-shadow: 0 10px 30px rgba(0,0,0,0.1); display: flex; align-items: flex-start; gap: 15px; transform: translateX(120%); opacity: 0; transition: all 0.4s cubic-bezier(0.68, -0.55, 0.265, 1.55); border-left: 6px solid #00F2FE; }
            html.dark-mode .custom-alert { background: #1e1e1e; color: #ffffff; box-shadow: 0 10px 30px rgba(0,0,0,0.5); }
            .custom-alert.show { transform: translateX(0); opacity: 1; }
            .custom-alert.success { border-left-color: #00b894; }
            .custom-alert.error { border-left-color: #d63031; }
            .custom-alert.warning { border-left-color: #fdcb6e; }
            .custom-alert i.alert-icon { font-size: 1.4rem; margin-top: 2px; }
            .custom-alert.success i.alert-icon { color: #00b894; }
            .custom-alert.error i.alert-icon { color: #d63031; }
            .custom-alert.warning i.alert-icon { color: #fdcb6e; }
            .custom-alert.info i.alert-icon { color: #00F2FE; }
            .custom-alert-content { flex-grow: 1; font-family: 'Segoe UI', sans-serif; }
            .custom-alert-title { font-weight: bold; font-size: 1.05rem; margin-bottom: 4px; text-transform: capitalize; }
            .custom-alert-message { font-size: 0.9rem; line-height: 1.4; color: #555; }
            html.dark-mode .custom-alert-message { color: #ccc; }
            .custom-alert-close { cursor: pointer; color: #999; transition: color 0.2s; font-size: 1rem; }
            .custom-alert-close:hover { color: #333; }
            html.dark-mode .custom-alert-close:hover { color: #fff; }
        `;
        document.head.appendChild(style);
    }

    const alertBox = document.createElement('div');
    alertBox.className = `custom-alert ${type}`;
    let iconClass = type === 'success' ? 'fas fa-check-circle' : type === 'error' ? 'fas fa-exclamation-circle' : type === 'warning' ? 'fas fa-exclamation-triangle' : 'fas fa-info-circle';

    const safeType = (window.escapeHtml ? window.escapeHtml(type) : String(type));
    const safeMessage = (window.escapeHtml ? window.escapeHtml(message) : String(message));
    alertBox.innerHTML = `
        <i class="${iconClass} alert-icon"></i>
        <div class="custom-alert-content"><div class="custom-alert-title">${safeType}</div><div class="custom-alert-message">${safeMessage}</div></div>
        <i class="fas fa-times custom-alert-close"></i>
    `;
    alertContainer.appendChild(alertBox);
    setTimeout(() => alertBox.classList.add('show'), 10);
    const closeAlert = () => { alertBox.classList.remove('show'); setTimeout(() => { if (alertBox.parentElement) alertBox.remove(); }, 400); };
    alertBox.querySelector('.custom-alert-close').addEventListener('click', closeAlert);
    setTimeout(closeAlert, 4000);
};

// ==========================================
// BEAUTIFUL CUSTOM CONFIRM DIALOG (GLOBAL)
// ==========================================
window.showCustomConfirm = function(message) {
    return new Promise((resolve) => {
        const overlay = document.createElement('div');
        Object.assign(overlay.style, {
            position: 'fixed', top: 0, left: 0, width: '100%', height: '100%',
            background: 'rgba(0,0,0,0.5)', zIndex: 999999, display: 'flex',
            alignItems: 'center', justifyContent: 'center', opacity: 0, transition: 'opacity 0.3s'
        });

        const modal = document.createElement('div');
        modal.className = 'custom-confirm-modal';

        const style = document.createElement('style');
        style.innerHTML = `
            .custom-confirm-modal { background: #fff; padding: 24px 30px; border-radius: 12px; box-shadow: 0 10px 25px rgba(0,0,0,0.2); transform: translateY(-20px); transition: all 0.3s cubic-bezier(0.68, -0.55, 0.265, 1.55); min-width: 320px; text-align: center; font-family: 'Segoe UI', sans-serif; }
            html.dark-mode .custom-confirm-modal { background: #1e1e1e; border: 1px solid #333; box-shadow: 0 10px 25px rgba(0,0,0,0.7); }
            .custom-confirm-text { font-size: 1.1rem; margin-bottom: 25px; color: #333; font-weight: 500; }
            html.dark-mode .custom-confirm-text { color: #fff; }
            .custom-confirm-actions { display: flex; gap: 12px; justify-content: center; }
            .custom-confirm-btn { padding: 10px 20px; border: none; border-radius: 6px; font-weight: bold; cursor: pointer; transition: transform 0.2s, opacity 0.2s; }
            .custom-confirm-btn:hover { transform: translateY(-2px); opacity: 0.9; }
            .btn-cancel { background: #e5e7eb; color: #374151; }
            html.dark-mode .btn-cancel { background: #374151; color: #fff; }
            .btn-danger { background: #ef4444; color: white; }
        `;
        document.head.appendChild(style);

        const safeMsg = (window.escapeHtml ? window.escapeHtml(message) : String(message));
        modal.innerHTML = `
            <div class="custom-confirm-text"><i class="fas fa-exclamation-triangle" style="color: #ef4444; margin-bottom: 10px; font-size: 2rem; display: block;"></i> ${safeMsg}</div>
            <div class="custom-confirm-actions">
                <button class="custom-confirm-btn btn-cancel" id="confirm-no">Cancel</button>
                <button class="custom-confirm-btn btn-danger" id="confirm-yes">Yes, Delete</button>
            </div>
        `;

        overlay.appendChild(modal);
        document.body.appendChild(overlay);

        setTimeout(() => { overlay.style.opacity = 1; modal.style.transform = 'translateY(0)'; }, 10);

        const close = (result) => {
            overlay.style.opacity = 0;
            modal.style.transform = 'translateY(-20px)';
            setTimeout(() => overlay.remove(), 300);
            resolve(result);
        };

        modal.querySelector('#confirm-yes').onclick = () => close(true);
        modal.querySelector('#confirm-no').onclick = () => close(false);
    });
};

// ==========================================
// Admin Dashboard Logic - Navigation, Real Data & Charts
// ==========================================

document.addEventListener('DOMContentLoaded', function() {
    // 1. Security Check (Redirect if not logged in)
    checkAdminAuth();

    // 2. Initialize Navigation (Switching between Dashboard, Products, etc.)
    initNavigation();

    // 3. Initialize Theme (Dark/Light Mode)
    initTheme();

    // 4. Initialize Charts (Visuals) with Async Data Fetching
    setTimeout(initCharts, 100);

    // 5. Fetch REAL Data from Database (Counts & Sales)
    loadDashboardStats();

    // 6. Initialize Sidebar Toggle
    initSidebar();

    // 7. Setup Logout Button
    initLogout();

    // 8. INITIALIZE DYNAMIC PRODUCT STOCK LOADING
    loadProducts();

    // Auto-refresh product stock every 15 seconds so admin doesn't need to refresh the page
    setInterval(loadProducts, 15000);
});

// --- 1. Authentication Check ---
function checkAdminAuth() {
    if (typeof Auth !== 'undefined') {
        if (!Auth.isAuthenticated() && !window.location.pathname.includes('login.html')) {
            window.location.href = '../login.html';
        }
    } else {
        const token = localStorage.getItem('token');
        if (!token && !window.location.pathname.includes('login.html')) {
            window.location.href = '../login.html';
        }
    }
}

// --- 2. Navigation Logic ---
function initNavigation() {
    const navLinks = document.querySelectorAll('.nav-link');
    const contentViews = document.querySelectorAll('.content-view');

    navLinks.forEach(link => {
        if (link.hasAttribute('data-target')) {
            link.addEventListener('click', function(e) {
                e.preventDefault();

                navLinks.forEach(l => l.classList.remove('active'));
                this.classList.add('active');

                const targetId = this.getAttribute('data-target');
                contentViews.forEach(view => {
                    view.classList.remove('active');
                    if (view.id === targetId) {
                        view.classList.add('active');
                        view.classList.remove('fade-in');
                        void view.offsetWidth;
                        view.classList.add('fade-in');

                        // If switching to products view, fetch latest stock immediately
                        if (targetId === 'products') {
                            loadProducts();
                        }
                    }
                });

                if (window.innerWidth <= 768) {
                    const sidebar = document.querySelector('.sidebar');
                    if (sidebar && sidebar.classList.contains('active')) {
                        sidebar.classList.remove('active');
                    }
                }
            });
        }
    });
}

// --- 3. Sidebar Logic ---
function initSidebar() {
    const sidebarToggle = document.getElementById('sidebarToggle');
    const sidebar = document.querySelector('.sidebar');
    const mainContent = document.querySelector('.main-content');

    if (sidebarToggle && sidebar) {
        sidebarToggle.addEventListener('click', (e) => {
            e.stopPropagation();
            sidebar.classList.toggle('active');
            if (mainContent) {
                mainContent.classList.toggle('expanded');
            }
        });

        document.addEventListener('click', (e) => {
            if (window.innerWidth <= 768 &&
                sidebar.classList.contains('active') &&
                !sidebar.contains(e.target) &&
                e.target !== sidebarToggle) {
                sidebar.classList.remove('active');
            }
        });
    }
}

// --- 4. Theme Logic ---
function initTheme() {
    const themeToggle = document.getElementById('themeToggle');
    if (!themeToggle) return;

    const themeIcon = themeToggle.querySelector('i');
    const savedTheme = localStorage.getItem('admin-theme');
    const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;

    if (savedTheme === 'dark' || (!savedTheme && prefersDark)) {
        document.documentElement.classList.add('dark-mode');
        updateThemeIcon(true);
    } else {
        updateThemeIcon(false);
    }

    themeToggle.addEventListener('click', function(e) {
        e.preventDefault();
        document.documentElement.classList.toggle('dark-mode');
        const isDark = document.documentElement.classList.contains('dark-mode');

        localStorage.setItem('admin-theme', isDark ? 'dark' : 'light');
        updateThemeIcon(isDark);
        initCharts(); // Refresh chart colors
    });

    function updateThemeIcon(isDark) {
        if (!themeIcon) return;
        if (isDark) {
            themeIcon.classList.remove('fa-moon');
            themeIcon.classList.add('fa-sun');
        } else {
            themeIcon.classList.remove('fa-sun');
            themeIcon.classList.add('fa-moon');
        }
    }
}

// --- 5. Real Data Fetching (Stats API) ---
async function loadDashboardStats() {
    try {
        const data = await Api.get('/admin/stats');

        if(document.getElementById('total-sales')) animateCounter('total-sales', data.totalSales, true);
        if(document.getElementById('total-orders')) animateCounter('total-orders', data.totalOrders);
        if(document.getElementById('total-products')) animateCounter('total-products', data.totalProducts);
        if(document.getElementById('total-customers')) animateCounter('total-customers', data.totalCustomers);

    } catch (error) {
        console.error('Error loading stats:', error);
        animateCounter('total-sales', 0, true);
        animateCounter('total-orders', 0);
        animateCounter('total-products', 0);
        animateCounter('total-customers', 0);
    }
}

function animateCounter(elementId, targetValue, isCurrency = false) {
    const element = document.getElementById(elementId);
    if (!element) return;

    if (element.dataset.intervalId) {
        clearInterval(parseInt(element.dataset.intervalId));
    }

    let finalValue = parseFloat(targetValue);
    if (isNaN(finalValue)) finalValue = 0;

    if (finalValue === 0) {
        element.textContent = isCurrency ? 'Rs. 0.00' : '0';
        return;
    }

    let startValue = 0;
    const duration = 1500;
    const stepTime = 20;
    const steps = duration / stepTime;
    const increment = finalValue / steps;

    const timer = setInterval(() => {
        startValue += increment;

        if ((increment > 0 && startValue >= finalValue) || (increment < 0 && startValue <= finalValue)) {
            startValue = finalValue;
            clearInterval(timer);
            delete element.dataset.intervalId;
        }

        if (isCurrency) {
            element.textContent = 'Rs. ' + startValue.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
        } else {
            element.textContent = Math.floor(startValue).toLocaleString();
        }
    }, stepTime);

    element.dataset.intervalId = timer;
}

// --- 6. Charts Initialization (Dynamic Data) ---
async function initCharts() {
    if (typeof Chart === 'undefined') {
        console.warn('Chart.js not loaded');
        return;
    }

    const primaryColor = getCSSVariable('--primary-color') || '#00F2FE';
    const secondaryColor = getCSSVariable('--secondary-color') || '#4FACFE';

    // Default Fallback Data
    let salesLabels = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun'];
    let salesData = [12000, 19000, 15000, 18000, 22000, 24000];

    let categoryLabels = ['Electronics', 'Mobile', 'Audio', 'Home'];
    let categoryData = [35, 25, 20, 20];

    // Attempt to fetch real chart data from backend
    try {
        const chartData = await Api.get('/admin/chart-data');
        if (chartData.salesLabels && chartData.salesData) {
            salesLabels = chartData.salesLabels;
            salesData = chartData.salesData;
        }
        if (chartData.categoryLabels && chartData.categoryData) {
            categoryLabels = chartData.categoryLabels;
            categoryData = chartData.categoryData;
        }
    } catch (error) {
        console.log("Using placeholder chart data (API endpoint '/api/admin/chart-data' not found or failed).");
    }

    // 1. Sales Chart
    const salesCanvas = document.getElementById('salesChart');
    if (salesCanvas) {
        const existingChart = Chart.getChart(salesCanvas);
        if (existingChart) existingChart.destroy();

        const salesCtx = salesCanvas.getContext('2d');
        new Chart(salesCtx, {
            type: 'line',
            data: {
                labels: salesLabels,
                datasets: [{
                    label: 'Sales (Rs.)',
                    data: salesData,
                    borderColor: primaryColor,
                    backgroundColor: hexToRgba(primaryColor, 0.1),
                    tension: 0.4,
                    fill: true
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    y: {
                        beginAtZero: true,
                        grid: { color: 'rgba(0,0,0,0.05)' }
                    },
                    x: { grid: { display: false } }
                }
            }
        });
    }

    // 2. Category Chart
    const categoryCanvas = document.getElementById('categoryChart');
    if (categoryCanvas) {
        const existingChart = Chart.getChart(categoryCanvas);
        if (existingChart) existingChart.destroy();

        const categoryCtx = categoryCanvas.getContext('2d');
        new Chart(categoryCtx, {
            type: 'doughnut',
            data: {
                labels: categoryLabels,
                datasets: [{
                    data: categoryData,
                    backgroundColor: [
                        primaryColor,
                        secondaryColor,
                        '#009DFF',
                        '#0077B6'
                    ],
                    borderWidth: 0
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '70%',
                plugins: {
                    legend: {
                        position: 'bottom',
                        labels: { padding: 20, usePointStyle: true }
                    }
                }
            }
        });
    }
}

// ==========================================
// NEW: PRODUCT MANAGEMENT LOGIC (Dynamic Stock)
// ==========================================
async function loadProducts() {
    const tableBody = document.getElementById('productTableBody');
    if (!tableBody) return; // Only execute if the product table exists on the current page

    try {
        const token = localStorage.getItem('token');
        // UPDATED FETCH URL
        const response = await fetch(`${API_BASE_URL}/api/products`, {
            method: 'GET',
            headers: {
                'Authorization': 'Bearer ' + token,
                'Content-Type': 'application/json'
            }
        });

        if (!response.ok) throw new Error('Failed to fetch products');

        const products = await response.json();
        tableBody.innerHTML = ''; // Clear existing static rows

        products.forEach(product => {
            // Dynamic badge coloring based on stockQuantity
            let stockBadgeClass = 'bg-success';
            let stockText = product.stockQuantity + ' Units';

            if (product.stockQuantity <= 0) {
                stockBadgeClass = 'bg-danger';
                stockText = 'Out of Stock';
            } else if (product.stockQuantity <= 5) {
                stockBadgeClass = 'bg-warning'; // Yellow badge for low stock
            }

            // Create row matching your UI (XSS-safe)
            const esc = window.escapeHtml || (v => String(v ?? ''));
            const safeImg = window.sanitizeImageUrl ? window.sanitizeImageUrl(product.imageUrl, '/default-product.png') : '/default-product.png';
            const safeId = Number(product.id) || 0;
            const row = document.createElement('tr');
            row.innerHTML = `
                <td>#${safeId}</td>
                <td>
                    <div style="display: flex; align-items: center; gap: 10px;">
                        <img src="${esc(safeImg)}" alt="Product" style="width: 40px; height: 40px; border-radius: 5px; object-fit: cover;">
                        <strong>${esc(product.name)}</strong>
                    </div>
                </td>
                <td>${esc(product.category || 'N/A')}</td>
                <td>Rs. ${parseFloat(product.price).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}</td>
                <td>
                    <span class="badge ${stockBadgeClass}" style="padding: 5px 10px; border-radius: 4px; font-weight: bold; color: white;">
                        ${esc(stockText)}
                    </span>
                </td>
                <td>${Number(product.soldQuantity) || 0}</td>
                <td>
                    <button class="btn btn-sm btn-primary" onclick="editProduct(${safeId})" style="margin-right: 5px;">
                        <i class="fas fa-edit"></i> Edit
                    </button>
                    <button class="btn btn-sm btn-danger" onclick="deleteProduct(${safeId})">
                        <i class="fas fa-trash"></i>
                    </button>
                </td>
            `;
            tableBody.appendChild(row);
        });
    } catch (error) {
        console.error("Error loading products:", error);
    }
}


// --- 7. Helper Functions ---

function initLogout() {
    const logoutBtn = document.querySelector('.logout-btn') || document.getElementById('logoutBtn');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', function(e) {
            e.preventDefault();
            logout();
        });
    }
}

function logout() {
    if (typeof Auth !== 'undefined') {
        Auth.logout();
    } else {
        localStorage.removeItem('token');
        localStorage.removeItem('user_info');
        window.location.href = '../login.html';
    }
}

function getCSSVariable(name) {
    const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
    return value === '' ? null : value;
}

function hexToRgba(hex, alpha) {
    if (!hex) return `rgba(0, 0, 0, ${alpha})`;
    let r = 0, g = 0, b = 0;

    if (hex.length === 4) {
        r = parseInt(hex[1] + hex[1], 16);
        g = parseInt(hex[2] + hex[2], 16);
        b = parseInt(hex[3] + hex[3], 16);
    }
    else if (hex.length === 7) {
        r = parseInt(hex.substring(1, 3), 16);
        g = parseInt(hex.substring(3, 5), 16);
        b = parseInt(hex.substring(5, 7), 16);
    }
    return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}