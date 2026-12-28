document.addEventListener('DOMContentLoaded', () => {
    // 1. Safety Check: Only run this script if we are actually on the reports page
    if (!document.getElementById('salesChart')) {
        return;
    }

    // 2. Shared Chart Configuration for theming
    if (typeof Chart !== 'undefined') {
        const isDark = document.documentElement.classList.contains('dark-mode');
        const textColor = isDark ? '#ffffff' : '#000000';
        const gridColor = isDark ? '#333333' : '#e0e0e0';

        Chart.defaults.color = textColor;
        if (Chart.defaults.scale && Chart.defaults.scale.grid) {
            Chart.defaults.scale.grid.color = gridColor;
        }
    }

    // 3. Load all reports concurrently
    loadSalesTrend();
    loadUserRegistrations();
    loadTopProducts();
    loadOrderStatus();
    loadLowStockAlerts();
});

// 1. Load Sales Trend (Line Chart)
async function loadSalesTrend() {
    try {
        const res = await Api.get('/admin/reports/sales-trend');
        const canvas = document.getElementById('salesChart');

        if (canvas && res && res.labels) {
            const existingChart = Chart.getChart(canvas);
            if (existingChart) existingChart.destroy();

            new Chart(canvas, {
                type: 'line',
                data: {
                    labels: res.labels,
                    datasets: [{
                        label: 'Revenue (Rs.)',
                        data: res.data,
                        borderColor: '#00F2FE',
                        backgroundColor: 'rgba(0, 242, 254, 0.2)',
                        tension: 0.4,
                        fill: true
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }
    } catch (e) {
        console.error("Error loading sales trend:", e);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load Sales Trend data.', 'error');
        else alert('Failed to load Sales Trend data.');
    }
}

// 2. Load User Registrations (Bar Chart)
async function loadUserRegistrations() {
    try {
        const res = await Api.get('/admin/reports/registrations');
        const canvas = document.getElementById('usersChart');

        if (canvas && res && res.labels) {
            const existingChart = Chart.getChart(canvas);
            if (existingChart) existingChart.destroy();

            new Chart(canvas, {
                type: 'bar',
                data: {
                    labels: res.labels,
                    datasets: [{
                        label: 'New Users',
                        data: res.data,
                        backgroundColor: '#4FACFE',
                        borderRadius: 5
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }
    } catch (e) {
        console.error("Error loading users:", e);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load User Registration data.', 'error');
        else alert('Failed to load User Registration data.');
    }
}

// 3. Load Top Products (Horizontal Bar Chart)
async function loadTopProducts() {
    try {
        const res = await Api.get('/admin/reports/top-products');
        const canvas = document.getElementById('productsChart');

        if (canvas && res && res.labels) {
            const existingChart = Chart.getChart(canvas);
            if (existingChart) existingChart.destroy();

            new Chart(canvas, {
                type: 'bar',
                data: {
                    labels: res.labels,
                    datasets: [{
                        label: 'Units Sold',
                        data: res.data,
                        backgroundColor: ['#00F2FE', '#4FACFE', '#009DFF', '#10b981', '#f59e0b']
                    }]
                },
                options: {
                    indexAxis: 'y', // Makes it horizontal
                    responsive: true, maintainAspectRatio: false
                }
            });
        }
    } catch (e) {
        console.error("Error loading top products:", e);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load Top Products data.', 'error');
        else alert('Failed to load Top Products data.');
    }
}

// 4. Load Order Status (Pie/Doughnut Chart)
async function loadOrderStatus() {
    try {
        const res = await Api.get('/admin/reports/order-status');
        const canvas = document.getElementById('statusChart');

        if (canvas && res && res.labels) {
            const existingChart = Chart.getChart(canvas);
            if (existingChart) existingChart.destroy();

            new Chart(canvas, {
                type: 'doughnut',
                data: {
                    labels: res.labels,
                    datasets: [{
                        data: res.data,
                        backgroundColor: ['#f59e0b', '#10b981', '#ef4444', '#3b82f6'],
                        borderWidth: 0
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }
    } catch (e) {
        console.error("Error loading status:", e);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load Order Status data.', 'error');
        else alert('Failed to load Order Status data.');
    }
}

// 5. Load Low Stock Table
async function loadLowStockAlerts() {
    try {
        const products = await Api.get('/admin/reports/low-stock');
        const tbody = document.getElementById('lowStockBody');

        if (!tbody) return;

        if (!products || products.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" style="text-align: center;">Inventory looks healthy. No low stock items.</td></tr>';
            return;
        }

        const esc = window.escapeHtml || (v => String(v ?? ''));
        tbody.innerHTML = products.map(p => `
            <tr>
                <td>#${Number(p.id) || 0}</td>
                <td><strong>${esc(p.name)}</strong></td>
                <td>${esc(p.category || 'N/A')}</td>
                <td class="text-danger">${Number(p.stockQuantity) || 0} Remaining</td>
            </tr>
        `).join('');

    } catch (e) {
        console.error("Error loading low stock:", e);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load Low Stock alerts.', 'error');
        else alert('Failed to load Low Stock alerts.');
    }
}