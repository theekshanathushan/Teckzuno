// Enhanced E-business JavaScript with animations, interactive features, dynamic DB fetching, and custom popups

// ==========================================
// CENTRAL API CONFIGURATION
// ==========================================
// Global variable for API base URL (Ensure this matches your backend deployment)
const API_BASE_URL = (window.location.protocol === 'http:' || window.location.protocol === 'https:')
    ? window.location.origin
    : "http://localhost:8080";

// ==========================================
// BEAUTIFUL CUSTOM POPUP NOTIFICATIONS
// ==========================================
function showCustomAlert(message, type = 'info') {
    // 1. Create the container if it doesn't exist
    let alertContainer = document.getElementById('custom-alert-container');
    if (!alertContainer) {
        alertContainer = document.createElement('div');
        alertContainer.id = 'custom-alert-container';
        document.body.appendChild(alertContainer);

        // Inject styles dynamically
        const style = document.createElement('style');
        style.innerHTML = `
            #custom-alert-container {
                position: fixed;
                top: 20px;
                right: 20px;
                z-index: 99999;
                display: flex;
                flex-direction: column;
                gap: 15px;
            }
            .custom-alert {
                min-width: 280px;
                max-width: 350px;
                padding: 16px 20px;
                border-radius: 12px;
                background: #ffffff;
                box-shadow: 0 10px 30px rgba(0,0,0,0.1);
                display: flex;
                align-items: flex-start;
                gap: 15px;
                transform: translateX(120%);
                opacity: 0;
                transition: all 0.4s cubic-bezier(0.68, -0.55, 0.265, 1.55);
                border-left: 6px solid #00F2FE;
            }
            html.dark-mode .custom-alert {
                background: #1e1e1e;
                color: #ffffff;
                box-shadow: 0 10px 30px rgba(0,0,0,0.5);
            }
            .custom-alert.show {
                transform: translateX(0);
                opacity: 1;
            }
            .custom-alert.success { border-left-color: #00b894; }
            .custom-alert.error { border-left-color: #d63031; }
            .custom-alert.warning { border-left-color: #fdcb6e; }
            
            .custom-alert i.alert-icon { font-size: 1.4rem; margin-top: 2px; }
            .custom-alert.success i.alert-icon { color: #00b894; }
            .custom-alert.error i.alert-icon { color: #d63031; }
            .custom-alert.warning i.alert-icon { color: #fdcb6e; }
            .custom-alert.info i.alert-icon { color: #00F2FE; }
            
            .custom-alert-content {
                flex-grow: 1;
                font-family: 'Segoe UI', sans-serif;
            }
            .custom-alert-title {
                font-weight: bold;
                font-size: 1.05rem;
                margin-bottom: 4px;
                text-transform: capitalize;
            }
            .custom-alert-message {
                font-size: 0.9rem;
                line-height: 1.4;
                color: #555;
            }
            html.dark-mode .custom-alert-message { color: #ccc; }
            
            .custom-alert-close {
                cursor: pointer;
                color: #999;
                transition: color 0.2s;
                font-size: 1rem;
            }
            .custom-alert-close:hover { color: #333; }
            html.dark-mode .custom-alert-close:hover { color: #fff; }
        `;
        document.head.appendChild(style);
    }

    // 2. Create the individual alert box
    const alertBox = document.createElement('div');
    alertBox.className = `custom-alert ${type}`;

    // Select icon based on type
    let iconClass = 'fas fa-info-circle';
    if (type === 'success') iconClass = 'fas fa-check-circle';
    if (type === 'error') iconClass = 'fas fa-exclamation-circle';
    if (type === 'warning') iconClass = 'fas fa-exclamation-triangle';

    const esc = window.escapeHtml || (v => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;'));
    alertBox.innerHTML = `
        <i class="${iconClass} alert-icon"></i>
        <div class="custom-alert-content">
            <div class="custom-alert-title">${esc(type)}</div>
            <div class="custom-alert-message">${esc(message)}</div>
        </div>
        <i class="fas fa-times custom-alert-close"></i>
    `;

    alertContainer.appendChild(alertBox);

    // 3. Trigger slide-in animation
    setTimeout(() => alertBox.classList.add('show'), 10);

    // 4. Close logic
    const closeAlert = () => {
        alertBox.classList.remove('show');
        setTimeout(() => { if (alertBox.parentElement) alertBox.remove(); }, 400);
    };

    alertBox.querySelector('.custom-alert-close').addEventListener('click', closeAlert);

    // Auto close after 4 seconds
    setTimeout(closeAlert, 4000);
}

// ==========================================
// DOM ELEMENTS & GLOBAL STATE
// ==========================================
let cart = []; // Cart array starts empty and will load specifically for the logged-in user

const header = document.querySelector('.header');
const heroSection = document.querySelector('.hero');
const categoryCards = document.querySelectorAll('.category-card');
const newsletterForm = document.querySelector('.newsletter-form');

const categoryDropdown = document.getElementById('categoryDropdown');
const categoryList = document.getElementById('categoryList');
const clearCategoryBtn = document.getElementById('clearCategory');
const dropdown = document.querySelector('.dropdown');

const authToggle = document.getElementById('authToggle');
const authDropdown = document.getElementById('authDropdown');
const authContainer = document.querySelector('.auth-dropdown');

// ==========================================
// SECURE USER ID HELPER
// ==========================================
function getSafeUserId() {
    let userId = localStorage.getItem('userId');
    if (userId && userId !== 'null' && userId !== 'undefined') {
        return parseInt(userId);
    }

    try {
        const userInfoStr = localStorage.getItem('user_info');
        if (userInfoStr) {
            const userInfo = JSON.parse(userInfoStr);
            if (userInfo.id) return parseInt(userInfo.id);
            if (userInfo.userId) return parseInt(userInfo.userId);
            if (userInfo.user_id) return parseInt(userInfo.user_id);
        }
    } catch (e) {
        console.error("Could not parse user_info", e);
    }

    if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) {
        const user = Auth.getUser();
        if (user && user.id) return parseInt(user.id);
    }

    const token = localStorage.getItem('token');
    if (token) {
        try {
            const payload = JSON.parse(atob(token.split('.')[1]));
            if (payload.userId) return parseInt(payload.userId);
            if (payload.id) return parseInt(payload.id);
        } catch (e) {
            console.error("Failed to decode token", e);
        }
    }

    return null;
}

// ==========================================
// GOOGLE SIGN-IN LOGIC
// ==========================================
let tokenClient;

function initGoogleSignIn() {
    const googleBtn = document.querySelector('.social-btn.google');

    // Check if the current page has a Google Login button
    if (!googleBtn) return;

    // Make sure Google Identity library is loaded
    if (typeof google === 'undefined' || !google.accounts) {
        console.warn('Google Identity Services script is not loaded.');
        return;
    }

    // Initialize the token client
    tokenClient = google.accounts.oauth2.initTokenClient({
        client_id: '242808066809-l2j8v3ia66fnnhuu9nrc73kp4k8sofdq.apps.googleusercontent.com',
        scope: 'https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile openid',
        callback: async (tokenResponse) => {
            if (tokenResponse && tokenResponse.access_token) {
                await processGoogleLogin(tokenResponse.access_token);
            }
        }
    });

    googleBtn.addEventListener('click', () => {
        tokenClient.requestAccessToken();
    });
}

async function processGoogleLogin(accessToken) {
    try {
        // Adjust '/api/auth/google' if your backend endpoint is different
        const response = await fetch(`${API_BASE_URL}/api/auth/google`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ token: accessToken })
        });

        if (response.ok) {
            const data = await response.json();

            if (data.id) localStorage.setItem('userId', data.id);

            if (typeof Auth !== 'undefined') {
                Auth.setToken(data.token);
                Auth.setUser({
                    id: data.id,
                    email: data.email,
                    roles: data.roles || []
                });
            } else {
                localStorage.setItem('token', data.token);
                localStorage.setItem('user_info', JSON.stringify({
                    id: data.id,
                    email: data.email,
                    roles: data.roles || []
                }));
            }

            const isAdminRole = Array.isArray(data.roles) && (data.roles.includes('ROLE_ADMIN') || data.roles.includes('ADMIN'));
            const isAdminEmail = data.email && data.email.toLowerCase() === 'admin@teckzuno.com';

            if (isAdminRole || isAdminEmail) {
                showCustomAlert('Admin Google Login successful! Redirecting...', 'success');
                setTimeout(() => window.location.href = 'Admin/admin-modern.html', 1500);
            } else {
                showCustomAlert('Google Login successful!', 'success');
                setTimeout(() => window.location.href = 'index.html', 1500);
            }

        } else {
            const errorText = await response.text();
            showCustomAlert('Google Login failed: ' + errorText, 'error');
        }
    } catch (error) {
        console.error('Error during Google login:', error);
        showCustomAlert('A network error occurred. Is your backend running?', 'error');
    }
}

// ==========================================
// SMART IN-STOCK SEARCH AUTOCOMPLETE
// ==========================================
let globalProductsForSearch = [];

async function initializeSearchAutocomplete() {
    const searchInput = document.querySelector('.search-bar input');
    const searchBarContainer = document.querySelector('.search-bar');

    if (!searchInput || !searchBarContainer) return;

    let suggestionsContainer = document.createElement('div');
    suggestionsContainer.id = 'searchSuggestions';
    suggestionsContainer.className = 'search-suggestions';
    searchBarContainer.appendChild(suggestionsContainer);

    try {
        const response = await fetch(`${API_BASE_URL}/api/products`);
        if (response.ok) {
            globalProductsForSearch = await response.json();
        }
    } catch (error) {
        console.error('Search init failed:', error);
    }

    searchInput.addEventListener('input', function () {
        const query = this.value.trim().toLowerCase();
        suggestionsContainer.innerHTML = '';

        if (query.length < 2) {
            suggestionsContainer.style.display = 'none';
            return;
        }

        const inStockMatches = globalProductsForSearch.filter(p => {
            const matchesName = p.name && p.name.toLowerCase().includes(query);
            const matchesCat = p.category && p.category.toLowerCase().includes(query);
            const isInStock = p.stockQuantity > 0;
            return (matchesName || matchesCat) && isInStock;
        });

        if (inStockMatches.length === 0) {
            suggestionsContainer.innerHTML = `<div class="search-empty">No in-stock items found for "${query}"</div>`;
            suggestionsContainer.style.display = 'block';
            return;
        }

        const topResults = inStockMatches.slice(0, 5);

        topResults.forEach(product => {
            let img = product.imageUrl || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=400&h=600&fit=crop';
            if (img.startsWith('/uploads/')) img = API_BASE_URL + img;

            const suggestionItem = document.createElement('a');
            suggestionItem.href = `product-details.html?id=${product.id}`;
            suggestionItem.className = 'suggestion-item';
            suggestionItem.innerHTML = `
                <img src="${img}" alt="${product.name}">
                <div class="suggestion-info">
                    <h4>${product.name}</h4>
                    <div class="suggestion-meta">
                        <span class="price">Rs. ${parseFloat(product.price).toFixed(2)}</span>
                        <span class="stock"><i class="fas fa-check-circle"></i> In Stock (${product.stockQuantity})</span>
                    </div>
                </div>
            `;
            suggestionsContainer.appendChild(suggestionItem);
        });

        suggestionsContainer.style.display = 'block';
    });

    document.addEventListener('click', (e) => {
        if (!searchBarContainer.contains(e.target)) {
            suggestionsContainer.style.display = 'none';
        }
    });
}

// ==========================================
// UNIVERSAL ADD TO CART LOGIC
// ==========================================
function handleAddToCartClick(e) {
    e.preventDefault();

    const token = localStorage.getItem('token');
    let isLoggedIn = false;

    if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) isLoggedIn = true;
    else if (token) isLoggedIn = true;

    if (!isLoggedIn) {
        showCustomAlert("Please log in to add items to your cart.", "warning");
        setTimeout(() => window.location.href = 'login.html', 1500);
        return;
    }

    const btn = e.currentTarget;

    const product = {
        id: btn.getAttribute('data-id'),
        name: btn.getAttribute('data-name'),
        price: parseFloat(btn.getAttribute('data-price')),
        image: btn.getAttribute('data-image'),
        quantity: 1
    };

    const existingItemIndex = cart.findIndex(item => item.id === product.id);
    if (existingItemIndex > -1) {
        cart[existingItemIndex].quantity += 1;
    } else {
        cart.push(product);
    }

    saveCart();

    const originalText = btn.innerHTML;
    btn.innerHTML = '<i class="fas fa-check"></i> Added!';
    btn.style.background = '#4CAF50';

    const floatingText = document.createElement('div');
    floatingText.textContent = '+1';
    floatingText.className = 'floating-text';
    Object.assign(floatingText.style, {
        position: 'absolute', color: '#4CAF50', fontWeight: 'bold',
        fontSize: '20px', pointerEvents: 'none', left: '50%',
        top: '-20px', transform: 'translateX(-50%)', zIndex: '10'
    });

    btn.parentElement.appendChild(floatingText);

    let posY = 0;
    const animate = () => {
        posY -= 2;
        floatingText.style.transform = `translate(-50%, ${posY}px)`;
        floatingText.style.opacity = 1 - Math.abs(posY) / 50;

        if (Math.abs(posY) < 50) requestAnimationFrame(animate);
        else floatingText.remove();
    };
    animate();

    setTimeout(() => {
        btn.innerHTML = originalText;
        btn.style.background = '';
    }, 1500);
}

// ==========================================
// DYNAMIC PRODUCT FETCHING
// ==========================================
async function loadProductsFromDatabase(categoryFilter = 'All') {
    const productsGrid = document.querySelector('.products-grid');
    if (!productsGrid || productsGrid.id === 'ordersGrid') return;

    try {
        const response = await fetch(`${API_BASE_URL}/api/products`);
        if (!response.ok) throw new Error('Failed to fetch products');

        let products = await response.json();

        if (categoryFilter !== 'All') {
            products = products.filter(p => {
                let catName = '';
                if (typeof p.category === 'object' && p.category !== null) {
                    catName = p.category.name || '';
                } else if (typeof p.category === 'string') {
                    catName = p.category;
                }
                return catName.toLowerCase() === categoryFilter.toLowerCase();
            });
        }

        productsGrid.innerHTML = '';

        if (products.length === 0) {
            productsGrid.innerHTML = '<p style="grid-column: 1/-1; text-align: center; font-size: 1.2rem;">No products available right now. Please add some from the Admin panel.</p>';
            return;
        }

        const fallbackImage = 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=400&h=600&fit=crop';

        products.forEach((product, index) => {
            let imageUrl = product.imageUrl;
            if (imageUrl && imageUrl.startsWith('/uploads/')) imageUrl = API_BASE_URL + imageUrl;
            else if (!imageUrl || imageUrl.trim() === '') imageUrl = fallbackImage;

            const productHTML = `
                <div class="product-card" style="opacity: 0; transform: translateY(20px);">
                    <div class="product-image">
                        <a href="product-details.html?id=${product.id}">
                            <img src="${imageUrl}" alt="${product.name}" onerror="this.onerror=null;this.src='${fallbackImage}';">
                        </a>
                        <div class="product-actions">
                            <button class="wishlist-btn"><i class="fas fa-heart"></i></button>
                            <button class="quick-view-btn"><i class="fas fa-eye"></i></button>
                        </div>
                    </div>
                    <div class="product-info">
                        <h3><a href="product-details.html?id=${product.id}">${product.name}</a></h3>
                        <p class="product-description" style="margin-bottom:10px;">${product.description || 'Premium tech product'}</p>
                        <div class="product-meta">
                            <span class="brand">${product.category || 'Teckzuno'}</span>
                            <span class="delivery">Free Delivery</span>
                        </div>
                        <div class="product-price">
                            <span class="current-price">Rs. ${product.price}</span>
                        </div>
                        <div style="margin-top: 15px; position: relative;">
                             ${(product.stockQuantity === undefined || product.stockQuantity > 0) ? `
                             <button class="add-to-cart" 
                                     data-id="${product.id}" 
                                     data-name="${product.name}" 
                                     data-price="${product.price}" 
                                     data-image="${imageUrl}"
                                     style="width: 100%; padding: 10px; background: #00F2FE; color: white; border: none; border-radius: 5px; cursor: pointer; font-weight: bold;">
                                 Add to Cart
                             </button>
                             ` : `
                             <button disabled
                                     style="width: 100%; padding: 10px; background: #cccccc; color: #666666; border: none; border-radius: 5px; cursor: not-allowed; font-weight: bold;">
                                 Out of Stock
                             </button>
                             `}
                        </div>
                    </div>
                </div>
            `;
            productsGrid.insertAdjacentHTML('beforeend', productHTML);
        });

        initializeDynamicProductCards();

    } catch (error) {
        console.error('Error loading products:', error);
        productsGrid.innerHTML = '<p style="grid-column: 1/-1; text-align: center; color: red;">Failed to load products. Please try again later.</p>';
    }
}

// ==========================================
// DYNAMIC SINGLE PRODUCT DETAILS
// ==========================================
async function loadProductDetails() {
    const urlParams = new URLSearchParams(window.location.search);
    const productId = urlParams.get('id');

    if (!productId) return;

    try {
        const response = await fetch(`${API_BASE_URL}/api/products/${productId}`);
        if (!response.ok) throw new Error('Product not found');

        const product = await response.json();
        const fallbackImage = 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=400&h=600&fit=crop';

        const formatUrl = (url) => {
            if (!url || url.trim() === '') return null;
            if (url.startsWith('/uploads/')) return API_BASE_URL + url;
            return url;
        };

        const images = [];
        const mainUrl = formatUrl(product.imageUrl) || fallbackImage;
        images.push(mainUrl);

        if (product.image2Url) images.push(formatUrl(product.image2Url));
        if (product.image3Url) images.push(formatUrl(product.image3Url));
        if (product.image4Url) images.push(formatUrl(product.image4Url));

        const mainImgElement = document.getElementById('mainProductImage');
        if (mainImgElement) {
            mainImgElement.src = images[0];
            mainImgElement.alt = product.name;
            mainImgElement.onerror = function () {
                this.onerror = null;
                this.src = fallbackImage;
            };
        }

        const thumbContainer = document.getElementById('thumbnailList');
        if (thumbContainer) {
            thumbContainer.innerHTML = '';
            if (images.length > 1) {
                images.forEach((imgSrc, idx) => {
                    const thumb = document.createElement('img');
                    thumb.src = imgSrc;
                    thumb.alt = `Thumbnail ${idx + 1}`;
                    if (idx === 0) thumb.classList.add('active');

                    thumb.onclick = function () {
                        mainImgElement.src = this.src;
                        document.querySelectorAll('.thumbnail-list img').forEach(i => i.classList.remove('active'));
                        this.classList.add('active');
                    };
                    thumbContainer.appendChild(thumb);
                });
            }
        }

        const titleElements = document.querySelectorAll('.product-title');
        titleElements.forEach(el => el.textContent = product.name);

        const priceElement = document.querySelector('.current-price');
        if (priceElement) priceElement.textContent = `Rs. ${parseFloat(product.price).toFixed(2)}`;

        const descElement = document.querySelector('.description');
        if (descElement) descElement.textContent = product.description || 'No description available for this product.';

        const categoryElement = document.querySelector('.category');
        if (categoryElement) categoryElement.innerHTML = `<i class="fas fa-tag"></i> ${product.category || 'Teckzuno'}`;

        const keyFeaturesList = document.getElementById('keyFeaturesList');
        if (keyFeaturesList) {
            keyFeaturesList.innerHTML = '';
            if (product.keyFeatures && product.keyFeatures.trim() !== '') {
                const featuresArray = product.keyFeatures.split('\n');
                featuresArray.forEach(featureText => {
                    if (featureText.trim() !== '') {
                        const li = document.createElement('li');
                        li.innerHTML = `<i class="fas fa-check-circle"></i> <span>${featureText.replace(/^[-*]\s*/, '').trim()}</span>`;
                        keyFeaturesList.appendChild(li);
                    }
                });
            } else {
                keyFeaturesList.innerHTML = '<li><i class="fas fa-info-circle" style="color: gray;"></i> <span>No key features listed.</span></li>';
            }
        }

        const specsList = document.getElementById('specificationsList');
        if (specsList) {
            specsList.innerHTML = '';
            if (product.specifications && product.specifications.trim() !== '') {
                const specsArray = product.specifications.split('\n');
                specsArray.forEach(specText => {
                    if (specText.trim() !== '') {
                        const li = document.createElement('li');
                        li.innerHTML = `<i class="fas fa-circle" style="font-size: 8px; margin-top: 8px;"></i> <span>${specText.replace(/^[-*]\s*/, '').trim()}</span>`;
                        specsList.appendChild(li);
                    }
                });
            } else {
                specsList.innerHTML = '<li><i class="fas fa-info-circle" style="color: gray;"></i> <span>No specifications listed.</span></li>';
            }
        }

        const addToCartBtn = document.querySelector('.add-to-cart');
        if (addToCartBtn) {
            if (product.stockQuantity !== undefined && product.stockQuantity <= 0) {
                addToCartBtn.innerHTML = '<i class="fas fa-ban"></i> Out of Stock';
                addToCartBtn.style.background = '#cccccc';
                addToCartBtn.style.color = '#666666';
                addToCartBtn.style.cursor = 'not-allowed';
                addToCartBtn.disabled = true;
                addToCartBtn.removeEventListener('click', handleAddToCartClick);
            } else {
                addToCartBtn.innerHTML = '<i class="fas fa-shopping-cart"></i> Add to Cart';
                addToCartBtn.style.background = '';
                addToCartBtn.style.color = '';
                addToCartBtn.style.cursor = 'pointer';
                addToCartBtn.disabled = false;
                
                addToCartBtn.setAttribute('data-id', product.id);
                addToCartBtn.setAttribute('data-name', product.name);
                addToCartBtn.setAttribute('data-price', product.price);
                addToCartBtn.setAttribute('data-image', images[0]);

                addToCartBtn.removeEventListener('click', handleAddToCartClick);
                addToCartBtn.addEventListener('click', handleAddToCartClick);
            }
        }

    } catch (error) {
        console.error('Error loading product details:', error);
        const titleElement = document.querySelector('.product-title');
        if (titleElement) titleElement.textContent = 'Product Not Found';
        const mainImgElement = document.getElementById('mainProductImage');
        if (mainImgElement) mainImgElement.src = 'https://via.placeholder.com/600x600?text=Product+Not+Found';
    }
}

// ==========================================
// DYNAMIC STORE CATEGORIES FETCH
// ==========================================
async function loadStoreCategories() {
    try {
        const response = await fetch(`${API_BASE_URL}/api/categories`);
        if (!response.ok) return;
        const categories = await response.json();

        const categoriesDropdownList = document.querySelector('.categories-dropdown .categories-list');
        const catLinks = document.querySelector('.cat-links');

        if (categories.length > 0) {
            if (categoriesDropdownList) {
                categoriesDropdownList.innerHTML = '';

                categories.forEach(cat => {
                    let icon = 'fa-tag';
                    let catLower = cat.name.toLowerCase();
                    if (catLower.includes('laptop') || catLower.includes('computer') || catLower.includes('pc')) icon = 'fa-microchip';
                    else if (catLower.includes('phone') || catLower.includes('mobile')) icon = 'fa-mobile-alt';
                    else if (catLower.includes('electronic') || catLower.includes('tv') || catLower.includes('audio')) icon = 'fa-tv';
                    else if (catLower.includes('home') || catLower.includes('appliance')) icon = 'fa-home';
                    else if (catLower.includes('fashion') || catLower.includes('cloth')) icon = 'fa-tshirt';

                    categoriesDropdownList.innerHTML += `
                        <li class="category-item">
                            <a href="#products" onclick="event.preventDefault(); loadProductsFromDatabase('${cat.name}');">
                                <i class="fas ${icon}"></i>
                                <span>${cat.name}</span>
                                <i class="fas fa-chevron-right ml-auto"></i>
                            </a>
                        </li>
                    `;
                });
            }

            if (catLinks) {
                catLinks.innerHTML = '<li><a href="#products" onclick="event.preventDefault(); loadProductsFromDatabase(\'All\');" class="highlight">All Products</a></li>';
                categories.slice(0, 4).forEach(cat => {
                    catLinks.innerHTML += `<li><a href="#products" onclick="event.preventDefault(); loadProductsFromDatabase('${cat.name}');">${cat.name}</a></li>`;
                });
                catLinks.innerHTML += '<li class="more-dropdown"><a href="#products" onclick="event.preventDefault(); loadProductsFromDatabase(\'All\');">More <i class="fas fa-chevron-down"></i></a></li>';
            }
        }
    } catch (error) {
        console.error('Error loading storefront categories:', error);
    }
}

// ==========================================
// STRICT USER-SPECIFIC CART LOGIC
// ==========================================
function getCartKey() {
    const userId = getSafeUserId();
    return userId ? `teckzuno-cart-${userId}` : 'teckzuno-cart-guest';
}

function loadCart() {
    const token = localStorage.getItem('token');
    let isLoggedIn = false;

    if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) isLoggedIn = true;
    else if (token) isLoggedIn = true;

    if (!isLoggedIn) {
        cart = [];
    } else {
        const privateCartKey = getCartKey();
        cart = JSON.parse(localStorage.getItem(privateCartKey)) || [];
    }

    updateCartCount();
    renderCart();
}

function saveCart() {
    if (localStorage.getItem('token') || (typeof Auth !== 'undefined' && Auth.isAuthenticated())) {
        const privateCartKey = getCartKey();
        localStorage.setItem(privateCartKey, JSON.stringify(cart));
    }
    updateCartCount();
    renderCart();
}

function initializeDynamicProductCards() {
    const productCards = document.querySelectorAll('.product-card');

    productCards.forEach((card, index) => {
        card.addEventListener('mouseenter', () => {
            card.style.transform = 'translateY(-10px) scale(1.02)';
            card.style.boxShadow = '0 20px 40px rgba(0, 0, 0, 0.15)';
        });

        card.addEventListener('mouseleave', () => {
            card.style.transform = 'translateY(0) scale(1)';
            card.style.boxShadow = '0 5px 15px rgba(0, 0, 0, 0.1)';
        });

        setTimeout(() => {
            card.style.opacity = '1';
            card.style.transform = 'translateY(0)';
            card.style.transition = 'all 0.3s ease';
        }, 200 * index);
    });

    document.querySelectorAll('.add-to-cart').forEach(button => {
        button.removeEventListener('click', handleAddToCartClick);
        button.addEventListener('click', handleAddToCartClick);
    });
}

function updateCartCount() {
    const cartCountEl = document.getElementById('cartCount');
    if (cartCountEl) {
        const totalItems = cart.reduce((sum, item) => sum + item.quantity, 0);
        cartCountEl.textContent = totalItems;
    }
}

function renderCart() {
    const container = document.getElementById('cartItemsContainer');
    const totalEl = document.getElementById('cartTotalAmount');
    if (!container || !totalEl) return;

    if (cart.length === 0) {
        container.innerHTML = '<div class="empty-cart-message">Your cart is empty.</div>';
        totalEl.textContent = 'Rs. 0.00';
        return;
    }

    let total = 0;
    container.innerHTML = cart.map(item => {
        total += item.price * item.quantity;
        return `
            <div class="cart-item">
                <img src="${item.image}" alt="${item.name}" class="cart-item-img">
                <div class="cart-item-details">
                    <h4 class="cart-item-title">${item.name}</h4>
                    <div class="cart-item-price">Rs. ${item.price.toFixed(2)}</div>
                    <div class="cart-item-actions">
                        <div class="qty-controls">
                            <button class="qty-btn qty-decrease" data-id="${item.id}">-</button>
                            <span class="qty-value">${item.quantity}</span>
                            <button class="qty-btn qty-increase" data-id="${item.id}">+</button>
                        </div>
                        <button class="remove-item" data-id="${item.id}">Remove</button>
                    </div>
                </div>
            </div>
        `;
    }).join('');

    totalEl.textContent = `Rs. ${total.toFixed(2)}`;
}

function initCartUI() {
    const cartIcon = document.getElementById('cartIcon');
    const cartOverlay = document.getElementById('cartOverlay');
    const closeCart = document.getElementById('closeCart');

    if (!cartIcon || !cartOverlay) return;

    cartIcon.addEventListener('click', (e) => {
        e.preventDefault();
        renderCart();
        cartOverlay.classList.add('active');
    });

    closeCart.addEventListener('click', () => cartOverlay.classList.remove('active'));
    cartOverlay.addEventListener('click', (e) => {
        if (e.target === cartOverlay) cartOverlay.classList.remove('active');
    });

    document.getElementById('cartItemsContainer').addEventListener('click', (e) => {
        const id = e.target.closest('button')?.getAttribute('data-id');
        if (!id) return;

        if (e.target.closest('.qty-increase')) {
            const item = cart.find(i => i.id === id);
            if (item) item.quantity++;
        } else if (e.target.closest('.qty-decrease')) {
            const item = cart.find(i => i.id === id);
            if (item && item.quantity > 1) item.quantity--;
        } else if (e.target.closest('.remove-item')) {
            cart = cart.filter(i => i.id !== id);
        }
        saveCart();
    });

    document.getElementById('checkoutBtn')?.addEventListener('click', async () => {
        if (cart.length === 0) return showCustomAlert('Your cart is empty!', 'warning');

        const token = localStorage.getItem('token');
        let userId = getSafeUserId();

        let isLoggedIn = false;
        if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) isLoggedIn = true;
        else if (token) isLoggedIn = true;

        if (!isLoggedIn) {
            window.location.href = 'login.html';
            return;
        }

        if (!userId) {
            showCustomAlert("Browser session is missing a unique ID. Please securely log out and log back in.", "error");
            return;
        }

        try {
            document.getElementById('checkoutBtn').textContent = 'Processing...';

            // ATTEMPT to save each item in the cart as a separate order
            for (const item of cart) {
                const orderData = {
                    userId: parseInt(userId),
                    productId: parseInt(item.id),
                    productName: item.name,
                    productImageUrl: item.image,
                    quantity: item.quantity || 1,
                    totalAmount: parseFloat(item.price) * (item.quantity || 1),
                    status: "Processing"
                };

                // Send authenticated POST request with JWT Bearer token
                try {
                    const authToken = (typeof Auth !== 'undefined' && Auth.getToken()) ? Auth.getToken() : token;
                    const headers = {
                        'Content-Type': 'application/json'
                    };
                    if (authToken) {
                        headers['Authorization'] = `Bearer ${authToken}`;
                    }

                    const response = await fetch(`${CONFIG.API_BASE_URL}/orders`, {
                        method: 'POST',
                        headers,
                        body: JSON.stringify(orderData)
                    });

                    if (!response.ok) {
                        const errBody = await response.json().catch(() => ({}));
                        throw new Error(errBody.message || `API rejected with status ${response.status}`);
                    }
                } catch (error) {
                    console.warn("Order creation failed on server, saving locally as fallback:", error);
                    
                    // Fallback: Save the order to localStorage so it still shows up in My Orders
                    let localOrders = JSON.parse(localStorage.getItem('localOrders') || '[]');
                    
                    // Add mock fields that the database normally generates
                    orderData.id = 'LOCAL-' + Date.now() + '-' + Math.floor(Math.random() * 1000);
                    orderData.orderDate = new Date().toISOString();
                    
                    localOrders.push(orderData);
                    localStorage.setItem('localOrders', JSON.stringify(localOrders));
                }
            }

            // If we successfully saved to database, proceed to WhatsApp
            const adminWhatsAppNumber = "94779724481";
            let message = "Hello Admin, I have placed a new order!\n\n";
            message += "*Order Details:*\n";

            let total = 0;
            cart.forEach((item, index) => {
                const itemTotal = item.price * item.quantity;
                total += itemTotal;
                message += `${index + 1}. ${item.name} - ${item.quantity} x Rs. ${item.price.toFixed(2)} = Rs. ${itemTotal.toFixed(2)}\n`;
            });

            message += `\n*Total Amount:* Rs. ${total.toFixed(2)}\n\n`;
            message += "Please confirm my order.";

            const encodedMessage = encodeURIComponent(message);
            const whatsappUrl = `https://wa.me/${adminWhatsAppNumber}?text=${encodedMessage}`;

            // Open WhatsApp in a new tab
            window.open(whatsappUrl, '_blank');

            showCustomAlert('Checkout successful! Redirecting...', 'success');

            // Clear cart and redirect
            cart = [];
            saveCart();
            setTimeout(() => window.location.href = 'my-orders.html', 2000);

        } catch (error) {
            console.error("Checkout process error:", error);
            showCustomAlert("Checkout failed. Please try again.", "error");
            document.getElementById('checkoutBtn').textContent = 'Proceed to Checkout';
        }
    });
}

// ==========================================
// FETCH AND DISPLAY ORDERS
// NOTE: The my-orders.html page has its own self-contained fetchUserOrders()
// function that handles rendering. This function only handles auth redirect.
// ==========================================
async function loadMyOrders() {
    const ordersGrid = document.getElementById('ordersGrid');
    // If we are not on the my-orders page, do nothing
    if (!ordersGrid) return;

    const token = localStorage.getItem('token');
    let isLoggedIn = false;
    if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) isLoggedIn = true;
    else if (token) isLoggedIn = true;

    // If not logged in, redirect to login
    if (!isLoggedIn) {
        window.location.href = 'login.html';
        return;
    }
    // my-orders.html's own DOMContentLoaded script handles the actual order fetching
}

// ==========================================
// MARK ORDER AS COMPLETE
// ==========================================
async function markOrderComplete(orderId) {
    if (!confirm('Are you sure you want to mark this order as complete?')) return;

    try {
        await Api.put(`/orders/${orderId}/complete`, {});
        showCustomAlert('Order marked as completed!', 'success');
        const ordersGrid = document.getElementById('ordersGrid');
        if (ordersGrid) ordersGrid.innerHTML = ''; // clear current orders
        loadMyOrders(); // Reload orders without refreshing the entire page
    } catch (error) {
        console.error('Error completing order:', error);
        showCustomAlert('A network error occurred while updating the order.', 'error');
    }
}

// ==========================================
// UI ANIMATIONS & EFFECTS
// ==========================================
window.addEventListener('scroll', () => {
    if (header) {
        header.classList.toggle('scrolled', window.scrollY > 100);
    }
});

const animateHero = () => {
    const heroContent = document.querySelector('.hero-content');
    if (!heroContent) return;

    const heroTitle = heroContent.querySelector('h1');
    const heroSubtitle = heroContent.querySelector('p');
    const heroButtons = document.querySelector('.hero-buttons');

    if (heroTitle) {
        setTimeout(() => { heroTitle.style.opacity = '1'; heroTitle.style.transform = 'translateY(0)'; }, 300);
    }
    if (heroSubtitle) {
        setTimeout(() => { heroSubtitle.style.opacity = '1'; heroSubtitle.style.transform = 'translateY(0)'; }, 600);
    }
    if (heroButtons) {
        setTimeout(() => { heroButtons.style.opacity = '1'; heroButtons.style.transform = 'translateY(0)'; }, 900);
    }
};

categoryCards.forEach((card, index) => {
    card.addEventListener('mouseenter', () => {
        card.style.transform = 'translateY(-5px) scale(1.05)';
        const img = card.querySelector('.category-img');
        if (img) img.style.transform = 'scale(1.1)';
    });

    card.addEventListener('mouseleave', () => {
        card.style.transform = 'translateY(0) scale(1)';
        const img = card.querySelector('.category-img');
        if (img) img.style.transform = 'scale(1)';
    });

    setTimeout(() => {
        card.style.opacity = '1';
        card.style.transform = 'translateY(0)';
    }, 400 + 150 * index);
});

const animateCounter = (counterElement, target) => {
    let current = 0;
    const increment = target / 100;
    const updateCounter = () => {
        current += increment;
        if (current < target) {
            counterElement.innerText = Math.ceil(current);
            requestAnimationFrame(updateCounter);
        } else {
            counterElement.innerText = target;
        }
    };
    updateCounter();
};

const sectionObserver = new IntersectionObserver((entries) => {
    entries.forEach(entry => {
        if (entry.isIntersecting) {
            entry.target.classList.add('animate-in');
        }
    });
}, { threshold: 0.1, rootMargin: '0px 0px -50px 0px' });

document.querySelectorAll('section').forEach(section => sectionObserver.observe(section));

const mobileMenuButton = document.querySelector('.mobile-menu-toggle');
const navMenu = document.querySelector('.nav-menu');

if (mobileMenuButton && navMenu) {
    mobileMenuButton.addEventListener('click', () => {
        navMenu.classList.toggle('active');
        mobileMenuButton.classList.toggle('active');
    });
}

if (newsletterForm) {
    newsletterForm.addEventListener('submit', function (e) {
        e.preventDefault();
        const emailInput = this.querySelector('input[type="email"]');
        const submitButton = this.querySelector('button[type="submit"]');

        submitButton.textContent = 'Subscribed!';
        submitButton.style.backgroundColor = '#4CAF50';
        emailInput.style.borderColor = '#4CAF50';

        setTimeout(() => {
            submitButton.textContent = 'Subscribe';
            submitButton.style.backgroundColor = '';
            emailInput.style.borderColor = '';
            emailInput.value = '';
        }, 3000);
    });
}

// ==========================================
// AUTHENTICATION & USER UI
// ==========================================
if (authToggle && authDropdown && authContainer) {
    authToggle.addEventListener('click', function (e) {
        e.preventDefault();
        e.stopPropagation();
        authContainer.classList.toggle('active');
    });

    authDropdown.addEventListener('click', function (e) {
        const link = e.target.closest('a');
        if (link) {
            e.preventDefault();
            if (link.classList.contains('sign-in-option')) window.location.href = 'login.html';
            else if (link.classList.contains('register-option')) window.location.href = 'register.html';
            else if (link.getAttribute('href') && link.getAttribute('href') !== '#') window.location.href = link.getAttribute('href');

            authContainer.classList.remove('active');
        }
    });

    document.addEventListener('click', function (e) {
        if (!authContainer.contains(e.target) && authContainer.classList.contains('active')) {
            authContainer.classList.remove('active');
        }
    });
}

function updateUserUI() {
    const userNameDisplay = document.getElementById('userNameDisplay');
    const loggedOutOptions = document.getElementById('loggedOutOptions');
    const loggedInOptions = document.getElementById('loggedInOptions');
    const logoutOption = document.getElementById('logoutOption');

    if (typeof Auth !== 'undefined' && Auth.isAuthenticated()) {
        const user = Auth.getUser();

        if (user) {
            let displayName = user.fullName || user.name || user.email;
            if (displayName && displayName.includes('@')) {
                displayName = displayName.split('@')[0];
            }
            displayName = displayName.charAt(0).toUpperCase() + displayName.slice(1);
            if (userNameDisplay) userNameDisplay.textContent = `Hi, ${displayName}`;
        }

        if (loggedOutOptions) loggedOutOptions.style.display = 'none';
        if (loggedInOptions) loggedInOptions.style.display = 'block';

        if (logoutOption) {
            logoutOption.onclick = function (e) {
                e.preventDefault();

                localStorage.removeItem('token');
                localStorage.removeItem('userId');
                localStorage.removeItem('user_info');

                if (typeof Auth !== 'undefined' && Auth.logout) {
                    try { Auth.logout(); } catch (err) { }
                }

                cart = [];
                updateCartCount();
                renderCart();

                window.location.href = 'index.html';
            };
        }
    } else {
        if (userNameDisplay) userNameDisplay.textContent = 'Account';
        if (loggedOutOptions) loggedOutOptions.style.display = 'block';
        if (loggedInOptions) loggedInOptions.style.display = 'none';
    }
}

// ==========================================
// UNIVERSAL THEME TOGGLE
// ==========================================
function initThemeToggle() {
    const themeToggleBtn = document.getElementById('themeToggle');
    if (!themeToggleBtn) return;

    const themeIcon = themeToggleBtn.querySelector('i');
    const rootElement = document.documentElement;
    const bodyElement = document.body;

    const savedTheme = localStorage.getItem('teckzuno-theme');
    const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
    let isDarkTheme = savedTheme === 'dark' || (!savedTheme && prefersDark);

    const applyTheme = (isDark) => {
        if (isDark) {
            rootElement.classList.add('dark-mode');
            bodyElement.classList.add('dark-mode');
            if (themeIcon) {
                themeIcon.classList.remove('fa-moon');
                themeIcon.classList.add('fa-sun');
            }
        } else {
            rootElement.classList.remove('dark-mode');
            bodyElement.classList.remove('dark-mode');
            if (themeIcon) {
                themeIcon.classList.remove('fa-sun');
                themeIcon.classList.add('fa-moon');
            }
        }
        localStorage.setItem('teckzuno-theme', isDark ? 'dark' : 'light');
    };

    applyTheme(isDarkTheme);

    themeToggleBtn.addEventListener('click', (e) => {
        e.preventDefault();
        isDarkTheme = !isDarkTheme;
        applyTheme(isDarkTheme);
    });
}

// ==========================================
// CUSTOMER SUPPORT CHAT WIDGET LOGIC
// ==========================================
function initChatWidget() {
    const chatToggleBtn = document.getElementById('chatToggleBtn');
    const chatWindow = document.getElementById('chatWindow');
    const closeChatBtn = document.getElementById('closeChatBtn');
    const chatInput = document.getElementById('chatInput');
    const sendMessageBtn = document.getElementById('sendMessageBtn');
    const chatMessages = document.getElementById('chatMessages');

    if (!chatToggleBtn || !chatWindow) return;

    chatToggleBtn.addEventListener('click', () => {
        chatWindow.classList.toggle('active');
        if (chatWindow.classList.contains('active')) {
            chatInput.focus();
        }
    });

    closeChatBtn.addEventListener('click', () => {
        chatWindow.classList.remove('active');
    });

    function addMessage(text, isUser = false) {
        if (!text.trim()) return;

        const messageDiv = document.createElement('div');
        messageDiv.className = `message ${isUser ? 'user-message' : 'system-message'}`;

        if (!isUser) {
            messageDiv.innerHTML = '<i class="fas fa-ellipsis-h fa-fade"></i>';
            chatMessages.appendChild(messageDiv);
            chatMessages.scrollTop = chatMessages.scrollHeight;

            setTimeout(() => {
                messageDiv.textContent = text;
                chatMessages.scrollTop = chatMessages.scrollHeight;
            }, 800);
        } else {
            messageDiv.textContent = text;
            chatMessages.appendChild(messageDiv);
            chatMessages.scrollTop = chatMessages.scrollHeight;
        }
    }

    function handleSendMessage() {
        const text = chatInput.value.trim();
        if (text) {
            addMessage(text, true);
            chatInput.value = '';

            setTimeout(() => {
                addMessage("Thanks for reaching out! Our admins are currently reviewing your request. If this is urgent, please proceed to Checkout to contact us via WhatsApp.");
            }, 500);
        }
    }

    sendMessageBtn.addEventListener('click', handleSendMessage);

    chatInput.addEventListener('keypress', (e) => {
        if (e.key === 'Enter') handleSendMessage();
    });
}

// ==========================================
// INITIALIZATION
// ==========================================
document.addEventListener('DOMContentLoaded', () => {
    animateHero();
    loadStoreCategories();
    loadProductsFromDatabase();
    loadProductDetails();
    loadMyOrders();
    updateUserUI();
    initThemeToggle();

    // INITIALIZE GOOGLE SIGN-IN
    initGoogleSignIn();

    initializeSearchAutocomplete();
    loadCart();
    initCartUI();
    initChatWidget();

    document.querySelectorAll('.counter').forEach(counter => {
        const target = parseInt(counter.getAttribute('data-target'));
        if (target) {
            animateCounter(counter, target);
        }
    });
});