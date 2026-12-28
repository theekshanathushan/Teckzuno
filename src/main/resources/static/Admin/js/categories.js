document.addEventListener('DOMContentLoaded', () => {
    // Load categories when the page loads
    loadManageCategories();

    const categoryForm = document.getElementById('manageCategoryForm');
    const cancelEditBtn = document.getElementById('cancelEditCategoryBtn');

    // Handle Add / Edit Category Form Submission
    if (categoryForm) {
        categoryForm.addEventListener('submit', async (e) => {
            e.preventDefault();

            const id = document.getElementById('manageCategoryId').value;
            const name = document.getElementById('manageCategoryName').value.trim();

            if (!name) return;

            const categoryData = { name: name };

            try {
                // Use the centralized Api object from config.js
                if (id) {
                    // Update existing category
                    await Api.put(`/categories/${id}`, categoryData);
                } else {
                    // Create new category
                    await Api.post('/categories', categoryData);
                }

                if (window.showCustomAlert) {
                    window.showCustomAlert(`Category ${id ? 'updated' : 'added'} successfully!`, 'success');
                }

                resetCategoryForm();
                loadManageCategories();

                // If the products.js loadCategories function exists globally, call it to refresh dropdowns
                if (typeof window.loadCategories === 'function') {
                    window.loadCategories();
                }

            } catch (error) {
                console.error(error);
                if (window.showCustomAlert) {
                    window.showCustomAlert('Error saving category. The name might already exist.', 'error');
                }
            }
        });
    }

    // Handle Cancel Edit Button
    if (cancelEditBtn) {
        cancelEditBtn.addEventListener('click', resetCategoryForm);
    }
});

// Fetch and display categories in the table
async function loadManageCategories() {
    const tbody = document.getElementById('manageCategoryTableBody');
    if (!tbody) return;

    try {
        // Use the centralized Api object from config.js
        const categories = await Api.get('/categories');
        tbody.innerHTML = '';

        if (categories.length === 0) {
            tbody.innerHTML = '<tr><td colspan="3" style="text-align: center; padding: 2rem;">No categories found. Add one above.</td></tr>';
            return;
        }

        const esc = window.escapeHtml || (v => String(v ?? ''));
        categories.forEach(cat => {
            const tr = document.createElement('tr');
            const safeId = Number(cat.id) || 0;

            tr.innerHTML = `
                <td><strong>#${safeId}</strong></td>
                <td><i class="fas fa-tag" style="color: var(--primary-color); margin-right: 8px;"></i> ${esc(cat.name)}</td>
                <td style="display: flex; gap: 10px;">
                    <button type="button" class="btn-icon edit-cat-btn" title="Edit Category">
                        <i class="fas fa-edit"></i>
                    </button>
                    <button type="button" onclick="deleteCategory(${safeId})" class="btn-icon" style="color: #ef4444; border-color: #ef4444;" title="Delete Category">
                        <i class="fas fa-trash"></i>
                    </button>
                </td>
            `;
            const editBtn = tr.querySelector('.edit-cat-btn');
            if (editBtn) {
                editBtn.addEventListener('click', () => window.editCategory(safeId, cat.name));
            }
            tbody.appendChild(tr);
        });

    } catch (error) {
        console.error(error);
        tbody.innerHTML = '<tr><td colspan="3" style="text-align: center; color: #ef4444; padding: 2rem;">Failed to load categories. Check server connection.</td></tr>';
    }
}

// Populate form for editing
window.editCategory = function(id, name) {
    document.getElementById('manageCategoryId').value = id;
    document.getElementById('manageCategoryName').value = name;

    const cancelBtn = document.getElementById('cancelEditCategoryBtn');
    if (cancelBtn) cancelBtn.style.display = 'inline-flex'; // Show cancel button

    // Scroll to form and focus input
    const form = document.getElementById('manageCategoryForm');
    if(form) form.scrollIntoView({ behavior: 'smooth', block: 'center' });
    document.getElementById('manageCategoryName').focus();
};

// Clear the form
function resetCategoryForm() {
    document.getElementById('manageCategoryId').value = '';
    document.getElementById('manageCategoryName').value = '';

    const cancelBtn = document.getElementById('cancelEditCategoryBtn');
    if (cancelBtn) cancelBtn.style.display = 'none'; // Hide cancel button
}

// Delete category
window.deleteCategory = async function(id) {
    let isConfirmed = false;

    // Use custom confirm dialog if available, else fallback to standard browser confirm
    if (window.showCustomConfirm) {
        isConfirmed = await window.showCustomConfirm('Are you sure you want to delete this category? Any products linked to it will lose their category association.');
    } else {
        isConfirmed = confirm('Are you sure you want to delete this category?');
    }

    if (!isConfirmed) return;

    try {
        // Use the centralized Api object from config.js
        await Api.delete(`/categories/${id}`);

        if (window.showCustomAlert) {
            window.showCustomAlert('Category deleted successfully.', 'success');
        }

        resetCategoryForm();
        loadManageCategories();

        // If products.js loadCategories exists globally, call it to refresh the product dropdown
        if (typeof window.loadCategories === 'function') {
            window.loadCategories();
        }

    } catch (error) {
        console.error(error);
        if (window.showCustomAlert) {
            window.showCustomAlert('Error deleting category. It might currently be in use by existing products.', 'error');
        }
    }
};