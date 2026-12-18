const state = {
    token: localStorage.getItem('pmops_token') || null,
    user: JSON.parse(localStorage.getItem('pmops_user') || 'null'),
    categories: []
};

function showToast(message, isError = false) {
    const toast = document.getElementById('toast');
    toast.textContent = message;
    toast.className = `toast ${isError ? 'error' : 'success'}`;
    setTimeout(() => toast.classList.add('hidden'), 4500);
}

async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (state.token) {
        headers['Authorization'] = `Bearer ${state.token}`;
    }
    const res = await fetch(path, { ...options, headers });
    if (res.status === 204) return null;

    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        const details = data.validationErrors
            ? ' (' + Object.entries(data.validationErrors).map(([k, v]) => `${k}: ${v}`).join(', ') + ')'
            : '';
        throw new Error((data.message || `Request failed (${res.status})`) + details);
    }
    return data;
}

function fillLogin(username, password) {
    document.getElementById('login-username').value = username;
    document.getElementById('login-password').value = password;
}

function saveAuth(auth) {
    state.token = auth.accessToken;
    state.user = { userId: auth.userId, username: auth.username, email: auth.email, role: auth.role };
    localStorage.setItem('pmops_token', state.token);
    localStorage.setItem('pmops_user', JSON.stringify(state.user));
    renderSession();
}

function logout() {
    state.token = null;
    state.user = null;
    localStorage.removeItem('pmops_token');
    localStorage.removeItem('pmops_user');
    renderSession();
}

function switchTab(tabId, btn) {
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.add('hidden'));
    document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
    document.getElementById(tabId).classList.remove('hidden');
    btn.classList.add('active');
}

async function renderSession() {
    const authSec = document.getElementById('auth-section');
    const appSec = document.getElementById('app-section');
    const badge = document.getElementById('user-badge');

    if (!state.token || !state.user) {
        authSec.classList.remove('hidden');
        appSec.classList.add('hidden');
        badge.classList.add('hidden');
        return;
    }

    authSec.classList.add('hidden');
    appSec.classList.remove('hidden');
    badge.classList.remove('hidden');
    document.getElementById('badge-username').textContent = state.user.username;
    document.getElementById('badge-role').textContent = state.user.role;

    const isAdmin = state.user.role === 'ADMIN' || state.user.role === 'SUPER_ADMIN';
    const isSuper = state.user.role === 'SUPER_ADMIN';
    document.getElementById('btn-tab-admin').classList.toggle('hidden', !isAdmin);
    document.getElementById('btn-tab-super').classList.toggle('hidden', !isSuper);

    await loadCategories();
    await Promise.all([loadUserProducts(), loadCart(), loadAddresses(), loadMyOrders()]);
    if (isAdmin) await loadAdminProducts();
    if (isSuper) await Promise.all([loadSuperCategories(), loadSuperUsers(), loadAllOrders()]);
}

async function loadCategories() {
    state.categories = await api('/api/categories');
    const filterSel = document.getElementById('shop-category-filter');
    const prodCatSel = document.getElementById('prod-category');

    filterSel.innerHTML = '<option value="">All Categories</option>' +
        state.categories.map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    prodCatSel.innerHTML = '<option value="">-- No Category --</option>' +
        state.categories.map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
}

async function loadUserProducts() {
    const catId = document.getElementById('shop-category-filter').value;
    const url = catId ? `/api/products/category/${catId}` : '/api/products';
    const products = await api(url);
    const el = document.getElementById('shop-products');
    if (!products.length) {
        el.innerHTML = '<p class="muted">No enabled products available.</p>';
        return;
    }
    el.innerHTML = products.map(p => `
        <div class="item-row">
            <div>
                <strong>${escapeHtml(p.name)}</strong> <span class="muted">(${escapeHtml(p.sku)})</span>
                <div class="item-meta">
                    $${Number(p.price).toFixed(2)} &bull; Stock: ${p.availableQuantity}
                    ${p.categoryName ? '&bull; ' + escapeHtml(p.categoryName) : ''}
                </div>
            </div>
            <div class="inline-actions">
                <input type="number" min="1" value="1" id="add-qty-${p.id}" class="qty-input">
                <button class="btn btn-primary btn-sm" onclick="addToCart(${p.id})">Add</button>
            </div>
        </div>
    `).join('');
}

async function loadCart() {
    const cart = await api('/api/cart');
    document.getElementById('cart-total').textContent = Number(cart.totalAmount).toFixed(2);
    const badge = document.getElementById('cart-valid-badge');
    badge.textContent = cart.validated ? 'Validated' : 'Not Validated';
    badge.className = `status-pill ${cart.validated ? 'ok' : 'warn'}`;

    const el = document.getElementById('cart-items');
    if (!cart.items.length) {
        el.innerHTML = '<p class="muted">Your cart is empty.</p>';
        return;
    }
    el.innerHTML = cart.items.map(item => `
        <div class="item-row">
            <div>
                <strong>${escapeHtml(item.productName)}</strong>
                <div class="item-meta">$${Number(item.unitPrice).toFixed(2)} &times; ${item.quantity} = $${Number(item.lineTotal).toFixed(2)} (Stock: ${item.availableInventory})</div>
            </div>
            <div class="inline-actions">
                <input type="number" min="1" value="${item.quantity}" id="cart-qty-${item.productId}" class="qty-input">
                <button class="btn btn-outline btn-sm" onclick="updateCartItem(${item.productId})">Update</button>
                <button class="btn btn-danger btn-sm" onclick="removeCartItem(${item.productId})">Remove</button>
            </div>
        </div>
    `).join('');
}

async function addToCart(productId) {
    try {
        const qty = Number(document.getElementById(`add-qty-${productId}`).value || 1);
        await api('/api/cart/items', { method: 'POST', body: JSON.stringify({ productId, quantity: qty }) });
        showToast('Added item to cart');
        await loadCart();
    } catch (e) { showToast(e.message, true); }
}

async function updateCartItem(productId) {
    try {
        const qty = Number(document.getElementById(`cart-qty-${productId}`).value || 1);
        await api(`/api/cart/items/${productId}`, { method: 'PUT', body: JSON.stringify({ quantity: qty }) });
        showToast('Cart updated');
        await loadCart();
    } catch (e) { showToast(e.message, true); }
}

async function removeCartItem(productId) {
    try {
        await api(`/api/cart/items/${productId}`, { method: 'DELETE' });
        showToast('Item removed from cart');
        await loadCart();
    } catch (e) { showToast(e.message, true); }
}

async function validateCart() {
    try {
        const res = await api('/api/cart/validate', { method: 'POST' });
        showToast(`${res.message} ($${Number(res.totalAmount).toFixed(2)})`);
        await loadCart();
    } catch (e) { showToast(e.message, true); }
}

async function loadAddresses() {
    const addrs = await api('/api/addresses');
    const sel = document.getElementById('checkout-address');
    sel.innerHTML = addrs.length
        ? addrs.map(a => `<option value="${a.id}">${escapeHtml(a.recipientName)} - ${escapeHtml(a.street)}, ${escapeHtml(a.city)}</option>`).join('')
        : '<option value="">-- Add an address first --</option>';
}

async function checkoutOrder() {
    try {
        const addressId = Number(document.getElementById('checkout-address').value);
        if (!addressId) throw new Error('Please add and select a shipping address');
        const paymentMethod = document.getElementById('checkout-payment').value;
        const order = await api('/api/orders/checkout', {
            method: 'POST',
            body: JSON.stringify({ addressId, paymentMethod })
        });
        showToast(`Order ${order.orderNumber} placed! Total: $${Number(order.totalAmount).toFixed(2)}`);
        await Promise.all([loadCart(), loadUserProducts(), loadMyOrders()]);
        if (state.user.role !== 'USER') await loadAdminProducts();
        if (state.user.role === 'SUPER_ADMIN') await loadAllOrders();
    } catch (e) { showToast(e.message, true); }
}

async function loadMyOrders() {
    const orders = await api('/api/orders/my');
    document.getElementById('my-orders').innerHTML = renderOrdersTable(orders);
}

async function loadAdminProducts() {
    const products = await api('/api/admin/products');
    const el = document.getElementById('admin-products');
    if (!products.length) {
        el.innerHTML = '<p class="muted">No products yet.</p>';
        return;
    }
    el.innerHTML = `<table>
        <thead><tr><th>ID</th><th>Name / SKU</th><th>Category</th><th>Price</th><th>Inventory</th><th>Status</th></tr></thead>
        <tbody>${products.map(p => `<tr>
            <td>${p.id}</td>
            <td><strong>${escapeHtml(p.name)}</strong><div class="item-meta">${escapeHtml(p.sku)}</div></td>
            <td>
                <select onchange="assignCategory(${p.id}, this.value)">
                    <option value="">-- None --</option>
                    ${state.categories.map(c => `<option value="${c.id}" ${p.categoryId === c.id ? 'selected' : ''}>${escapeHtml(c.name)}</option>`).join('')}
                </select>
            </td>
            <td class="inline-actions">
                <input type="number" step="0.01" min="0.01" value="${p.price}" id="adm-price-${p.id}" class="qty-input">
                <button class="btn btn-outline btn-sm" onclick="updatePrice(${p.id})">Save</button>
            </td>
            <td class="inline-actions">
                <input type="number" min="0" value="${p.availableQuantity}" id="adm-qty-${p.id}" class="qty-input">
                <button class="btn btn-outline btn-sm" onclick="updateInventory(${p.id})">Save</button>
            </td>
            <td>
                <button class="btn btn-sm ${p.enabled ? 'btn-secondary' : 'btn-danger'}" onclick="toggleProductStatus(${p.id}, ${!p.enabled})">
                    ${p.enabled ? 'Enabled' : 'Disabled'}
                </button>
            </td>
        </tr>`).join('')}</tbody>
    </table>`;
}

async function updatePrice(id) {
    try {
        const price = Number(document.getElementById(`adm-price-${id}`).value);
        await api(`/api/admin/products/${id}/price`, { method: 'PATCH', body: JSON.stringify({ price }) });
        showToast('Price updated');
        await Promise.all([loadAdminProducts(), loadUserProducts()]);
    } catch (e) { showToast(e.message, true); }
}

async function updateInventory(id) {
    try {
        const quantity = Number(document.getElementById(`adm-qty-${id}`).value);
        await api(`/api/admin/products/${id}/inventory`, { method: 'PUT', body: JSON.stringify({ quantity }) });
        showToast('Inventory updated');
        await Promise.all([loadAdminProducts(), loadUserProducts()]);
    } catch (e) { showToast(e.message, true); }
}

async function toggleProductStatus(id, enabled) {
    try {
        await api(`/api/admin/products/${id}/status`, { method: 'PATCH', body: JSON.stringify({ enabled }) });
        showToast(`Product ${enabled ? 'enabled' : 'disabled'}`);
        await Promise.all([loadAdminProducts(), loadUserProducts()]);
    } catch (e) { showToast(e.message, true); }
}

async function assignCategory(id, categoryId) {
    if (!categoryId) return;
    try {
        await api(`/api/admin/products/${id}/category`, { method: 'PATCH', body: JSON.stringify({ categoryId: Number(categoryId) }) });
        showToast('Category assigned');
        await Promise.all([loadAdminProducts(), loadUserProducts()]);
    } catch (e) { showToast(e.message, true); }
}

async function loadSuperCategories() {
    const cats = await api('/api/super-admin/categories');
    document.getElementById('super-categories').innerHTML = cats.map(c => `
        <div class="item-row">
            <div><strong>${escapeHtml(c.name)}</strong><div class="item-meta">${escapeHtml(c.description || '')}</div></div>
            <button class="btn btn-danger btn-sm" onclick="deleteCategory(${c.id})">Delete</button>
        </div>
    `).join('');
}

async function deleteCategory(id) {
    try {
        await api(`/api/super-admin/categories/${id}`, { method: 'DELETE' });
        showToast('Category deleted');
        await Promise.all([loadCategories(), loadSuperCategories()]);
    } catch (e) { showToast(e.message, true); }
}

async function loadSuperUsers() {
    const users = await api('/api/super-admin/users');
    document.getElementById('super-users').innerHTML = `<table>
        <thead><tr><th>ID</th><th>User</th><th>Role</th><th>Status</th></tr></thead>
        <tbody>${users.map(u => `<tr>
            <td>${u.id}</td>
            <td><strong>${escapeHtml(u.username)}</strong><div class="item-meta">${escapeHtml(u.email)}</div></td>
            <td>
                <select onchange="changeUserRole(${u.id}, this.value)">
                    ${['USER', 'ADMIN', 'SUPER_ADMIN'].map(r => `<option value="${r}" ${u.role === r ? 'selected' : ''}>${r}</option>`).join('')}
                </select>
            </td>
            <td>
                <button class="btn btn-sm ${u.enabled ? 'btn-secondary' : 'btn-danger'}" onclick="toggleUserStatus(${u.id}, ${!u.enabled})">
                    ${u.enabled ? 'Active' : 'Disabled'}
                </button>
            </td>
        </tr>`).join('')}</tbody>
    </table>`;
}

async function changeUserRole(id, role) {
    try {
        await api(`/api/super-admin/users/${id}/role`, { method: 'PATCH', body: JSON.stringify({ role }) });
        showToast('User role updated');
        await loadSuperUsers();
    } catch (e) { showToast(e.message, true); }
}

async function toggleUserStatus(id, enabled) {
    try {
        await api(`/api/super-admin/users/${id}/status`, { method: 'PATCH', body: JSON.stringify({ enabled }) });
        showToast('User status updated');
        await loadSuperUsers();
    } catch (e) { showToast(e.message, true); }
}

async function loadAllOrders() {
    const orders = await api('/api/super-admin/orders');
    document.getElementById('super-orders').innerHTML = renderOrdersTable(orders, true);
}

function renderOrdersTable(orders, showUser = false) {
    if (!orders.length) return '<p class="muted">No orders yet.</p>';
    return `<table>
        <thead><tr><th>Order #</th>${showUser ? '<th>User</th>' : ''}<th>Status</th><th>Items</th><th>Total</th><th>Payment Ref</th></tr></thead>
        <tbody>${orders.map(o => `<tr>
            <td><strong>${escapeHtml(o.orderNumber)}</strong></td>
            ${showUser ? `<td>${escapeHtml(o.username)}</td>` : ''}
            <td><span class="status-pill ok">${escapeHtml(o.status)}</span></td>
            <td>${o.items.map(i => `${escapeHtml(i.productName)} &times;${i.quantity}`).join(', ')}</td>
            <td>$${Number(o.totalAmount).toFixed(2)}</td>
            <td class="muted">${escapeHtml(o.paymentReference || '')}</td>
        </tr>`).join('')}</tbody>
    </table>`;
}

function escapeHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
}

// Form handlers
document.getElementById('login-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        const auth = await api('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                username: document.getElementById('login-username').value,
                password: document.getElementById('login-password').value
            })
        });
        saveAuth(auth);
        showToast(`Logged in as ${auth.username} (${auth.role})`);
    } catch (err) { showToast(err.message, true); }
});

document.getElementById('register-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        const auth = await api('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                fullName: document.getElementById('reg-fullname').value,
                username: document.getElementById('reg-username').value,
                email: document.getElementById('reg-email').value,
                password: document.getElementById('reg-password').value
            })
        });
        saveAuth(auth);
        showToast(`Registered & logged in as ${auth.username}`);
    } catch (err) { showToast(err.message, true); }
});

document.getElementById('address-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        await api('/api/addresses', {
            method: 'POST',
            body: JSON.stringify({
                recipientName: document.getElementById('addr-name').value,
                phone: document.getElementById('addr-phone').value,
                street: document.getElementById('addr-street').value,
                city: document.getElementById('addr-city').value,
                state: document.getElementById('addr-state').value,
                postalCode: document.getElementById('addr-zip').value,
                country: document.getElementById('addr-country').value,
                isDefault: true
            })
        });
        e.target.reset();
        document.getElementById('addr-country').value = 'USA';
        showToast('Shipping address saved');
        await loadAddresses();
    } catch (err) { showToast(err.message, true); }
});

document.getElementById('admin-product-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        const catVal = document.getElementById('prod-category').value;
        await api('/api/admin/products', {
            method: 'POST',
            body: JSON.stringify({
                name: document.getElementById('prod-name').value,
                sku: document.getElementById('prod-sku').value,
                price: Number(document.getElementById('prod-price').value),
                quantity: Number(document.getElementById('prod-qty').value),
                categoryId: catVal ? Number(catVal) : null,
                description: document.getElementById('prod-desc').value,
                enabled: true
            })
        });
        e.target.reset();
        showToast('Product created');
        await Promise.all([loadAdminProducts(), loadUserProducts()]);
    } catch (err) { showToast(err.message, true); }
});

document.getElementById('category-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        await api('/api/super-admin/categories', {
            method: 'POST',
            body: JSON.stringify({
                name: document.getElementById('cat-name').value,
                description: document.getElementById('cat-desc').value,
                active: true
            })
        });
        e.target.reset();
        showToast('Category created');
        await Promise.all([loadCategories(), loadSuperCategories(), loadAdminProducts()]);
    } catch (err) { showToast(err.message, true); }
});

document.getElementById('create-user-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        await api('/api/super-admin/users', {
            method: 'POST',
            body: JSON.stringify({
                fullName: document.getElementById('new-user-fullname').value,
                username: document.getElementById('new-user-username').value,
                email: document.getElementById('new-user-email').value,
                password: document.getElementById('new-user-password').value,
                role: document.getElementById('new-user-role').value
            })
        });
        e.target.reset();
        showToast('User created');
        await loadSuperUsers();
    } catch (err) { showToast(err.message, true); }
});

renderSession();
