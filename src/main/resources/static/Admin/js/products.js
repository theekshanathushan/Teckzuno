// Initialize events on page load
document.addEventListener('DOMContentLoaded', function() {

    // --- 1. Theme Toggle Logic ---
    const themeToggle = document.getElementById('themeToggle');
    if(themeToggle) {
        const themeIcon = themeToggle.querySelector('i');
        const savedTheme = localStorage.getItem('admin-theme');
        const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;

        if (savedTheme === 'dark' || (!savedTheme && prefersDark)) {
            document.documentElement.classList.add('dark-mode');
            if (themeIcon) {
                themeIcon.classList.remove('fa-moon');
                themeIcon.classList.add('fa-sun');
            }
        }

        themeToggle.addEventListener('click', function() {
            document.documentElement.classList.toggle('dark-mode');
            const isDark = document.documentElement.classList.contains('dark-mode');

            if (isDark) {
                if(themeIcon) {
                    themeIcon.classList.remove('fa-moon');
                    themeIcon.classList.add('fa-sun');
                }
                localStorage.setItem('admin-theme', 'dark');
            } else {
                if(themeIcon) {
                    themeIcon.classList.remove('fa-sun');
                    themeIcon.classList.add('fa-moon');
                }
                localStorage.setItem('admin-theme', 'light');
            }
        });
    }

    // --- 2. Image File Preview Logic (Main Image Only) ---
    const imageFileInput = document.getElementById('productImageFile');
    const imagePreview = document.getElementById('imagePreview');
    const previewImg = document.getElementById('previewImg');

    if(imageFileInput) {
        imageFileInput.addEventListener('change', function() {
            if (this.files && this.files[0]) {
                const reader = new FileReader();
                reader.onload = function(e) {
                    if(previewImg) previewImg.src = e.target.result;
                    if(imagePreview) imagePreview.style.display = 'block';
                }
                reader.readAsDataURL(this.files[0]);
            } else {
                if(imagePreview) imagePreview.style.display = 'none';
            }
        });
    }

    // --- 3. Form Submit Logic (Upload Files + Save Data) ---
    const productForm = document.getElementById('productForm');
    if(productForm) {
        productForm.addEventListener('submit', async function(e) {
            e.preventDefault();
            const productId = document.getElementById('productId').value;

            // Helper function to upload any image file to Spring Boot
            async function uploadImage(fileInputId, hiddenInputId) {
                const fileInput = document.getElementById(fileInputId);
                const hiddenInput = document.getElementById(hiddenInputId);
                let finalUrl = hiddenInput ? hiddenInput.value : '';

                if (fileInput && fileInput.files.length > 0) {
                    const formData = new FormData();
                    formData.append('file', fileInput.files[0]);

                    try {
                        // Using direct fetch here because Api.post stringifies JSON and sets Content-Type to application/json,
                        // which breaks FormData (multipart/form-data) file uploads.
                        const token = Auth.getToken();
                        const uploadHeaders = {};
                        if (token) uploadHeaders['Authorization'] = `Bearer ${token}`;

                        const uploadRes = await fetch(`${CONFIG.API_BASE_URL}/products/upload`, {
                            method: 'POST',
                            headers: uploadHeaders, // Browser auto-sets Content-Type with boundary for FormData
                            body: formData
                        });

                        if (!uploadRes.ok) throw new Error('Image upload failed');

                        const uploadData = await uploadRes.json();
                        finalUrl = uploadData.imageUrl;
                    } catch (error) {
                        console.error(`Error uploading ${fileInputId}:`, error);
                        if (window.showCustomAlert) window.showCustomAlert(`Failed to upload one of the images. Check connection.`, 'error');
                    }
                }
                return finalUrl;
            }

            try {
                // Step A: Upload ALL 4 possible images (if they were selected)
                const mainImageUrl = await uploadImage('productImageFile', 'productImage');
                const image2Url = await uploadImage('productImage2File', 'productImage2');
                const image3Url = await uploadImage('productImage3File', 'productImage3');
                const image4Url = await uploadImage('productImage4File', 'productImage4');

                const keyFeaturesInput = document.getElementById('productKeyFeatures');
                const specsInput = document.getElementById('productSpecifications');

                // Step B: Save everything to the Database
                const productData = {
                    name: document.getElementById('productName').value,
                    price: parseFloat(document.getElementById('productPrice').value) || 0,
                    category: document.getElementById('productCategory').value,
                    stockQuantity: parseInt(document.getElementById('productStock').value) || 0,
                    description: document.getElementById('productDescription').value,
                    imageUrl: mainImageUrl,
                    image2Url: image2Url,     // NEW: Sending extra images to DB
                    image3Url: image3Url,     // NEW
                    image4Url: image4Url,     // NEW
                    keyFeatures: keyFeaturesInput ? keyFeaturesInput.value : '',
                    specifications: specsInput ? specsInput.value : ''
                };

                // Use the centralized Api object for JSON saving
                if (productId) {
                    await Api.put(`/products/${productId}`, productData);
                } else {
                    await Api.post('/products', productData);
                }

                if (window.showCustomAlert) window.showCustomAlert('Product saved successfully!', 'success');
                productForm.reset();
                document.getElementById('productId').value = '';

                if(imagePreview) imagePreview.style.display = 'none';

                loadProducts(); // Refresh table
            } catch (error) {
                console.error('Error saving product:', error);
                if (window.showCustomAlert) window.showCustomAlert(error.message || 'Error saving product', 'error');
            }
        });
    }

    // --- 4. Dynamic Category Form Submission ---
    const addCategoryForm = document.getElementById('addCategoryForm');
    if (addCategoryForm) {
        addCategoryForm.addEventListener('submit', async function(e) {
            e.preventDefault();
            const name = document.getElementById('newCategoryName').value;
            try {
                // Use the centralized Api object
                await Api.post('/categories', { name: name });

                if (window.showCustomAlert) window.showCustomAlert('Category added successfully!', 'success');
                document.getElementById('newCategoryName').value = '';
                closeModal('addCategoryModal');
                loadCategories(); // Refresh the select dropdown automatically
            } catch (error) {
                console.error(error);
                if (window.showCustomAlert) window.showCustomAlert(error.message || 'Error adding category. It might already exist.', 'error');
            }
        });
    }

    loadCategories(); // Fetch categories for the dropdown
    loadProducts();   // Fetch product list
});

// --- GLOBAL EXPORTS FOR HTML ONCLICK ATTRIBUTES ---
window.openCategoryModal = function() {
    const modal = document.getElementById('addCategoryModal');
    if (modal) modal.classList.add('active');
};

window.closeModal = function(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.classList.remove('active');
};


// --- HELPER FUNCTIONS ---
async function loadCategories() {
    try {
        // Use the centralized Api object
        const categories = await Api.get('/categories');
        const select = document.getElementById('productCategory');

        if (select) {
            const currentVal = select.value; // Remember if editing a product
            select.innerHTML = '<option value="" disabled selected>Select Category...</option>';
            categories.forEach(cat => {
                const opt = document.createElement('option');
                opt.value = cat.name;
                opt.textContent = cat.name;
                select.appendChild(opt);
            });
            // Re-apply previous value if it exists in the new list
            if (currentVal && Array.from(select.options).some(o => o.value === currentVal)) {
                select.value = currentVal;
            }
        }
    } catch(e) {
        console.error('Could not load categories', e);
    }
}

async function loadProducts() {
    try {
        // Use the centralized Api object
        const products = await Api.get('/products');
        renderProductsTable(products);
    } catch (error) {
        console.error('Error loading products:', error);
        if (window.showCustomAlert) window.showCustomAlert('Could not load products. Please check your connection.', 'error');
    }
}

function renderProductsTable(products) {
    const tableBody = document.getElementById('productsTableBody');
    if(!tableBody) return;
    tableBody.innerHTML = '';
    const esc = window.escapeHtml || (v => String(v ?? ''));

    products.forEach(product => {
        const tr = document.createElement('tr');
        const price = product.price != null ? Number(product.price) : 0;
        const stock = product.stockQuantity != null ? Number(product.stockQuantity) : 0;
        const safeId = Number(product.id) || 0;
        const img = window.sanitizeImageUrl
            ? window.sanitizeImageUrl(product.imageUrl, 'https://via.placeholder.com/50')
            : 'https://via.placeholder.com/50';

        tr.innerHTML = `
            <td>${safeId}</td>
            <td><img src="${esc(img)}" width="50" height="50" style="object-fit: cover; border-radius: 8px;" alt="${esc(product.name || 'Product')}"></td>
            <td>${esc(product.name || 'Unnamed')}</td>
            <td>${esc(product.category || 'N/A')}</td>
            <td>Rs. ${price.toFixed(2)}</td>
            <td>${stock}</td>
            <td>
                <button onclick="editProduct(${safeId})" class="btn-icon"><i class="fas fa-edit"></i></button>
                <button onclick="deleteProduct(${safeId})" class="btn-icon" style="color: #ef4444;"><i class="fas fa-trash"></i></button>
            </td>
        `;
        tableBody.appendChild(tr);
    });
}

// Edit Product - Fetches data and populates the form
async function editProduct(id) {
    try {
        // Use the centralized Api object
        const product = await Api.get(`/products/${id}`);

        // Populate standard form fields
        document.getElementById('productId').value = product.id;
        document.getElementById('productName').value = product.name;
        document.getElementById('productPrice').value = product.price != null ? product.price : '';

        // Ensure category exists in dropdown before setting
        const categorySelect = document.getElementById('productCategory');
        const hasCategoryOption = Array.from(categorySelect.options).some(opt => opt.value === product.category);

        if (!hasCategoryOption && product.category) {
            // Add it dynamically if it was deleted but still attached to a product
            const opt = document.createElement('option');
            opt.value = product.category;
            opt.textContent = product.category + " (Legacy)";
            categorySelect.appendChild(opt);
        }
        categorySelect.value = product.category || '';

        document.getElementById('productStock').value = product.stockQuantity != null ? product.stockQuantity : '';
        document.getElementById('productDescription').value = product.description || '';

        const keyFeaturesInput = document.getElementById('productKeyFeatures');
        if (keyFeaturesInput) keyFeaturesInput.value = product.keyFeatures || '';

        const specsInput = document.getElementById('productSpecifications');
        if (specsInput) specsInput.value = product.specifications || '';

        // --- NEW: Populate all 4 image hidden fields ---
        if(document.getElementById('productImage')) document.getElementById('productImage').value = product.imageUrl || '';
        if(document.getElementById('productImageFile')) document.getElementById('productImageFile').value = '';

        if(document.getElementById('productImage2')) document.getElementById('productImage2').value = product.image2Url || '';
        if(document.getElementById('productImage2File')) document.getElementById('productImage2File').value = '';

        if(document.getElementById('productImage3')) document.getElementById('productImage3').value = product.image3Url || '';
        if(document.getElementById('productImage3File')) document.getElementById('productImage3File').value = '';

        if(document.getElementById('productImage4')) document.getElementById('productImage4').value = product.image4Url || '';
        if(document.getElementById('productImage4File')) document.getElementById('productImage4File').value = '';

        // Show Main Image Preview
        const imagePreview = document.getElementById('imagePreview');
        const previewImg = document.getElementById('previewImg');
        if (product.imageUrl && imagePreview && previewImg) {
            previewImg.src = product.imageUrl;
            imagePreview.style.display = 'block';
        } else if (imagePreview) {
            imagePreview.style.display = 'none';
        }

        const formEl = document.getElementById('productForm');
        if(formEl) formEl.scrollIntoView({ behavior: 'smooth' });

    } catch (error) {
        console.error('Error fetching product details:', error);
    }
}

// Replaced window.confirm with Custom Confirm Modal
async function deleteProduct(id) {
    let isConfirmed = false;

    // Check if the global custom confirm function exists
    if (window.showCustomConfirm) {
        isConfirmed = await window.showCustomConfirm('Are you sure you want to delete this product?');
    } else {
        isConfirmed = confirm('Are you sure you want to delete this product?');
    }

    if (!isConfirmed) return;

    try {
        // Use the centralized Api object
        await Api.delete(`/products/${id}`);

        if (window.showCustomAlert) window.showCustomAlert('Product deleted successfully', 'success');
        loadProducts();
    } catch (error) {
        console.error('Error deleting product:', error);
        if (window.showCustomAlert) window.showCustomAlert(error.message || 'Error deleting product', 'error');
    }
}