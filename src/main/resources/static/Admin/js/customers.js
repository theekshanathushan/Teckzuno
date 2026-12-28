document.addEventListener('DOMContentLoaded', () => {
    loadCustomers();

    // Event Listeners for forms
    const customerForm = document.getElementById('customerForm');
    if (customerForm) {
        customerForm.addEventListener('submit', handleCustomerRegistration);
    }

    const editCustomerForm = document.getElementById('editCustomerForm');
    if (editCustomerForm) {
        editCustomerForm.addEventListener('submit', handleCustomerUpdate);
    }

    // Event Listener for Search
    const searchInput = document.getElementById('customerSearch');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => filterCustomers(e.target.value));
    }
});

let allCustomers = [];

// ==========================================
// 1. Fetch & Display Customers
// ==========================================
async function loadCustomers() {
    try {
        // Use the centralized Api object from config.js
        allCustomers = await Api.get('/admin/customers');

        // --- NEW: Update the dashboard statistic cards ---
        updateCustomerStats(allCustomers);

        renderCustomerTable(allCustomers);
    } catch (error) {
        console.error('Error fetching customers:', error);
        if (window.showCustomAlert) window.showCustomAlert('Network error loading customers. Is the backend running?', 'error');
    }
}

// --- NEW FUNCTION: Calculates and updates the Top Stat Cards ---
function updateCustomerStats(customers) {
    const totalElement = document.getElementById('totalCustomersCount');
    const activeElement = document.getElementById('activeCustomersCount');

    if (totalElement) {
        totalElement.textContent = customers.length;
    }

    if (activeElement) {
        // Count how many users have 'enabled' set to true
        const activeCount = customers.filter(cust => cust.enabled).length;
        activeElement.textContent = activeCount;
    }
}

function renderCustomerTable(customers) {
    const tbody = document.getElementById('customersTableBody');
    if (!tbody) return;
    const esc = window.escapeHtml || (v => String(v ?? ''));

    tbody.innerHTML = customers.map(cust => {
        const safeId = Number(cust.id) || 0;
        return `
        <tr>
            <td>#${safeId}</td>
            <td>
                <div style="font-weight: 600;">${esc(cust.fullName || 'No Name')}</div>
                <div style="font-size: 0.85rem; opacity: 0.7;">${esc(cust.phoneNumber || 'No Phone')}</div>
            </td>
            <td>${esc(cust.email)}</td>
            <td>
                <span class="status-badge ${cust.enabled ? 'status-active' : 'status-inactive'}">
                    ${cust.enabled ? 'Active' : 'Disabled'}
                </span>
            </td>
            <td>
                <div style="display: flex; gap: 0.5rem;">
                    <button class="btn-icon" onclick="openEditModal(${safeId})" title="Edit Customer">
                        <i class="fas fa-edit"></i>
                    </button>
                    <button class="btn-icon" onclick="viewCustomerLogs(${safeId})" title="View Logs">
                        <i class="fas fa-history"></i>
                    </button>
                    <button class="btn-icon" onclick="toggleCustStatus(${safeId})" title="${cust.enabled ? 'Disable' : 'Enable'} Account">
                        <i class="fas ${cust.enabled ? 'fa-user-slash' : 'fa-user-check'}"></i>
                    </button>
                    <button class="btn-icon" onclick="deleteCustomer(${safeId})" style="color: #ef4444; border-color: #ef4444;" title="Delete">
                        <i class="fas fa-trash"></i>
                    </button>
                </div>
            </td>
        </tr>
    `;
    }).join('');
}

// ==========================================
// 2. Create Customer
// ==========================================
async function handleCustomerRegistration(e) {
    e.preventDefault();
    const dto = {
        fullName: document.getElementById('custFullName').value,
        email: document.getElementById('custEmail').value,
        phoneNumber: document.getElementById('custPhone').value,
        password: document.getElementById('custPassword').value
    };

    try {
        // Use the centralized Api object from config.js
        await Api.post('/admin/customers', dto);

        if (window.showCustomAlert) window.showCustomAlert('Customer registered successfully!', 'success');
        e.target.reset();
        loadCustomers(); // This will auto-refresh the table and the stat counts
    } catch (error) {
        console.error('Error:', error);
        if (window.showCustomAlert) window.showCustomAlert(error.message || 'Network error during registration.', 'error');
    }
}

// ==========================================
// 3. Edit / Update Customer
// ==========================================
function openEditModal(id) {
    const customer = allCustomers.find(c => c.id === id);
    if (!customer) return;

    document.getElementById('editCustId').value = customer.id;
    document.getElementById('editCustFullName').value = customer.fullName || '';
    document.getElementById('editCustPhone').value = customer.phoneNumber || '';
    document.getElementById('editCustPassword').value = ''; // Leave blank by default

    document.getElementById('editCustomerModal').classList.add('active');
}

async function handleCustomerUpdate(e) {
    e.preventDefault();
    const id = document.getElementById('editCustId').value;
    const updates = {
        fullName: document.getElementById('editCustFullName').value,
        phoneNumber: document.getElementById('editCustPhone').value,
        password: document.getElementById('editCustPassword').value
    };

    try {
        // Use the centralized Api object from config.js
        await Api.put(`/admin/customers/${id}`, updates);

        if (window.showCustomAlert) window.showCustomAlert('Customer updated successfully!', 'success');
        closeModal('editCustomerModal');
        loadCustomers();
    } catch (error) {
        console.error('Error:', error);
        if (window.showCustomAlert) window.showCustomAlert(error.message || 'Network error during update.', 'error');
    }
}

// ==========================================
// 4. View Logs
// ==========================================
async function viewCustomerLogs(id) {
    try {
        // Use the centralized Api object from config.js
        const logs = await Api.get(`/admin/customers/${id}/logs`);

        const container = document.getElementById('logsContainer');

        const esc = window.escapeHtml || (v => String(v ?? ''));
        if (logs.length === 0) {
            container.innerHTML = '<p>No activity logs found for this user.</p>';
        } else {
            container.innerHTML = logs.map(log => `
                <div class="log-entry">
                    <div>
                        <div class="log-action">${esc(log.action)}</div>
                        <div class="log-date"><i class="far fa-clock"></i> ${esc(log.date)}</div>
                    </div>
                    <span class="log-ip">${esc(log.ip)}</span>
                </div>
            `).join('');
        }

        document.getElementById('customerLogsModal').classList.add('active');
    } catch (error) {
        console.error('Error fetching logs:', error);
        if (window.showCustomAlert) window.showCustomAlert('Failed to load customer logs.', 'error');
    }
}

// ==========================================
// 5. Utility Functions (Status, Delete, UI)
// ==========================================
async function toggleCustStatus(id) {
    try {
        // Use the centralized Api object from config.js
        await Api.patch(`/admin/customers/${id}/status`);

        if (window.showCustomAlert) window.showCustomAlert('Customer status updated!', 'success');
        loadCustomers(); // This triggers updating the tables and the Active user count
    } catch (error) {
        console.error('Error toggling status:', error);
        if (window.showCustomAlert) window.showCustomAlert(error.message || 'Network error while toggling status.', 'error');
    }
}

async function deleteCustomer(id) {
    // Custom Confirm Dialog Replacement
    let isConfirmed = false;
    if (window.showCustomConfirm) {
        isConfirmed = await window.showCustomConfirm('Are you sure you want to delete this customer? This action cannot be undone.');
    } else {
        isConfirmed = confirm('Are you sure you want to delete this customer? This action cannot be undone.');
    }

    if (!isConfirmed) return;

    try {
        // Use the centralized Api object from config.js
        await Api.delete(`/admin/customers/${id}`);

        if (window.showCustomAlert) window.showCustomAlert('Customer deleted successfully.', 'success');
        loadCustomers();
    } catch (error) {
        console.error('Error deleting customer:', error);
        if (window.showCustomAlert) window.showCustomAlert(error.message || 'Network error while deleting customer.', 'error');
    }
}

function filterCustomers(query) {
    const filtered = allCustomers.filter(c =>
        c.email.toLowerCase().includes(query.toLowerCase()) ||
        (c.fullName && c.fullName.toLowerCase().includes(query.toLowerCase())) ||
        (c.phoneNumber && c.phoneNumber.includes(query))
    );
    renderCustomerTable(filtered);
}

function closeModal(modalId) {
    document.getElementById(modalId).classList.remove('active');
}