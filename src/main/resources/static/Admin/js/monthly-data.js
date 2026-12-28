document.addEventListener('DOMContentLoaded', () => {
    // 1. Basic Auth & Theme
    if (typeof Auth !== 'undefined' && !Auth.isAuthenticated()) {
        window.location.href = '../login.html';
    }

    const logoutBtn = document.getElementById('logoutBtn');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', (e) => {
            e.preventDefault();
            if (typeof Auth !== 'undefined') { Auth.logout(); }
            else { localStorage.clear(); window.location.href = '../login.html'; }
        });
    }

    const themeToggle = document.getElementById('themeToggle');
    if (themeToggle) {
        themeToggle.addEventListener('click', () => {
            document.documentElement.classList.toggle('dark-mode');
            const isDark = document.documentElement.classList.contains('dark-mode');
            localStorage.setItem('admin-theme', isDark ? 'dark' : 'light');
            themeToggle.innerHTML = isDark ? '<i class="fas fa-sun"></i>' : '<i class="fas fa-moon"></i>';
        });
    }

    // 2. Set default value for Month Picker to Current Month
    const monthSelector = document.getElementById('monthSelector');
    const now = new Date();
    const currentYear = now.getFullYear();
    const currentMonth = String(now.getMonth() + 1).padStart(2, '0');
    monthSelector.value = `${currentYear}-${currentMonth}`;

    // 3. Event Listeners for Generating and Downloading
    document.getElementById('generateBtn').addEventListener('click', fetchMonthlyData);
    document.getElementById('downloadCsvBtn').addEventListener('click', downloadCsv);

    // Load current month on initial page load
    fetchMonthlyData();
});

// Global variable to hold the fetched data so the CSV downloader can access it
let loadedOrderData = [];

// --- API FETCH LOGIC ---
async function fetchMonthlyData() {
    const monthVal = document.getElementById('monthSelector').value;
    if (!monthVal) {
        if (window.showCustomAlert) window.showCustomAlert('Please select a valid month.', 'warning');
        else alert('Please select a valid month.');
        return;
    }

    const generateBtn = document.getElementById('generateBtn');
    generateBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Loading...';

    try {
        // Using the centralized Api object from config.js
        const data = await Api.get(`/admin/reports/monthly-data?month=${monthVal}`);

        // Update summary cards
        document.getElementById('monthRevenue').textContent = `Rs. ${parseFloat(data.totalRevenue).toFixed(2)}`;
        document.getElementById('monthOrders').textContent = data.totalOrders;
        document.getElementById('monthCustomers').textContent = data.newCustomers;

        // Update table
        loadedOrderData = data.orders || [];
        renderTable(loadedOrderData);

    } catch (error) {
        console.error('Error fetching monthly data:', error);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load data for ' + monthVal, 'error');
        else alert('Failed to load data for ' + monthVal);
    } finally {
        generateBtn.innerHTML = '<i class="fas fa-sync"></i> Generate';
    }
}

// --- TABLE RENDERING LOGIC ---
function renderTable(orders) {
    const tbody = document.getElementById('monthlyOrdersTable');
    tbody.innerHTML = '';

    if (orders.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 2rem;">No orders found for this month.</td></tr>';
        return;
    }

    const esc = window.escapeHtml || (v => String(v ?? ''));
    orders.forEach(order => {
        const tr = document.createElement('tr');
        const safeStatus = esc(order.status);
        const safeDate = esc(order.date);
        const safeId = Number(order.id) || 0;

        // Determine status color
        let statusBadge = `<span style="padding: 0.25rem 0.75rem; border-radius: 20px; font-size: 0.85rem; font-weight: 500; background: rgba(245, 158, 11, 0.15); color: #f59e0b;">${safeStatus}</span>`;
        if(order.status === 'Completed' || order.status === 'Delivered') {
            statusBadge = `<span style="padding: 0.25rem 0.75rem; border-radius: 20px; font-size: 0.85rem; font-weight: 500; background: rgba(16, 185, 129, 0.15); color: #10b981;">${safeStatus}</span>`;
        }

        tr.innerHTML = `
            <td><strong>#ORD-${new Date(order.date).getFullYear() || 2026}-${String(safeId).padStart(4, '0')}</strong></td>
            <td>${safeDate}</td>
            <td>${statusBadge}</td>
            <td style="font-weight: 600;">Rs. ${parseFloat(order.amount).toFixed(2)}</td>
        `;
        tbody.appendChild(tr);
    });
}

// --- CSV EXPORT LOGIC ---
function downloadCsv() {
    if (loadedOrderData.length === 0) {
        if (window.showCustomAlert) window.showCustomAlert("There is no data to download for the selected month.", "warning");
        else alert("There is no data to download for the selected month.");
        return;
    }

    // Prepare CSV Headers
    let csvContent = "Order ID,Date,Status,Total Amount (Rs.)\n";

    // Append Rows
    loadedOrderData.forEach(order => {
        csvContent += `${order.id},${order.date},${order.status},${order.amount}\n`;
    });

    // Create Blob and Trigger Download securely
    const monthVal = document.getElementById('monthSelector').value;
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const link = document.createElement("a");
    const url = URL.createObjectURL(blob);

    link.setAttribute("href", url);
    link.setAttribute("download", `Teckzuno_Orders_${monthVal}.csv`);
    link.style.visibility = 'hidden';

    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
}