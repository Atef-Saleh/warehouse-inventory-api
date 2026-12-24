'use strict';

/*
 * Minimal UI for the Warehouse Inventory API. No framework, no build step.
 * Security note: all data from the API is inserted with textContent (never innerHTML),
 * so names like "<script>" are shown as text and cannot run (no XSS).
 */

const PAGE_SIZE = 10;

const state = {
    token: sessionStorage.getItem('token'),
    email: sessionStorage.getItem('email'),
    warehouse: null, // {id, name}
    product: null,   // full product response
    page: 0,
    totalPages: 0,
};

const $ = (selector) => document.querySelector(selector);

/** Creates an element; children may be strings (inserted as text) or nodes. */
function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    Object.assign(node, props);
    for (const child of children) {
        node.append(child instanceof Node ? child : document.createTextNode(String(child ?? '')));
    }
    return node;
}

// ---------- API ----------

class ApiError extends Error {
    constructor(status, problem) {
        const fieldErrors = problem?.errors
            ? Object.entries(problem.errors).map(([field, msg]) => `${field}: ${msg}`).join('\n')
            : '';
        super([problem?.detail || `Request failed (${status})`, fieldErrors].filter(Boolean).join('\n'));
        this.status = status;
    }
}

async function api(method, path, body) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (state.token) headers['Authorization'] = `Bearer ${state.token}`;

    const response = await fetch(path, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
    });

    const isJson = (response.headers.get('Content-Type') || '').includes('json');
    const data = isJson ? await response.json() : null;

    if (!response.ok) {
        if (response.status === 401 && state.token) {
            logout();
            throw new ApiError(401, {detail: 'Your session has expired. Please log in again.'});
        }
        throw new ApiError(response.status, data);
    }
    return data;
}

// ---------- UI helpers ----------

let toastTimer;

function toast(message, isError = false) {
    const box = $('#toast');
    box.textContent = message;
    box.classList.toggle('error', isError);
    box.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => (box.hidden = true), isError ? 6000 : 3000);
}

/** Runs an async action and shows any error as a toast. */
async function attempt(action) {
    try {
        await action();
    } catch (error) {
        toast(error.message, true);
    }
}

function formData(form) {
    return Object.fromEntries(new FormData(form).entries());
}

const money = (value) => Number(value).toFixed(2);
const dateTime = (iso) => new Date(iso).toLocaleString();

// ---------- Auth ----------

function showView() {
    const loggedIn = Boolean(state.token);
    $('#auth-view').hidden = loggedIn;
    $('#app-view').hidden = !loggedIn;
    $('#session').hidden = !loggedIn;
    $('#user-email').textContent = state.email || '';
    if (loggedIn) attempt(loadWarehouses);
}

async function login(email, password) {
    const result = await api('POST', '/api/auth/login', {email, password});
    state.token = result.accessToken;
    state.email = email.trim().toLowerCase();
    // sessionStorage: cleared when the tab is closed; kept on page refresh.
    sessionStorage.setItem('token', state.token);
    sessionStorage.setItem('email', state.email);
    showView();
}

function logout() {
    sessionStorage.clear();
    Object.assign(state, {token: null, email: null, page: 0});
    clearSelection();
    showView();
}

$('#auth-form').addEventListener('submit', (event) => {
    event.preventDefault();
    const action = event.submitter?.dataset.action || 'login';
    const {email, password} = formData(event.target);
    attempt(async () => {
        if (action === 'register') {
            await api('POST', '/api/auth/register', {email, password});
            toast('Account created');
        }
        await login(email, password);
        event.target.reset();
    });
});

$('#logout').addEventListener('click', logout);

// ---------- Warehouses ----------

async function loadWarehouses() {
    const page = await api('GET', '/api/warehouses?size=100&sort=name,asc');
    const list = $('#warehouse-list');
    list.replaceChildren();
    if (page.content.length === 0) {
        list.append(el('li', {className: 'muted'}, 'No warehouses yet. Add one below.'));
    }
    for (const warehouse of page.content) {
        const item = el('li', {className: state.warehouse?.id === warehouse.id ? 'active' : ''},
            warehouse.name,
            el('small', {}, warehouse.location || ''));
        item.addEventListener('click', () => selectWarehouse(warehouse));
        list.append(item);
    }
}

function selectWarehouse(warehouse) {
    state.warehouse = warehouse;
    state.product = null;
    state.page = 0;
    $('#products-title').textContent = warehouse.name;
    $('#products-body').hidden = false;
    $('#delete-warehouse').hidden = false;
    $('#stock-panel').hidden = true;
    attempt(async () => {
        await loadWarehouses();
        await loadProducts();
    });
}

$('#warehouse-form').addEventListener('submit', (event) => {
    event.preventDefault();
    const {name, location} = formData(event.target);
    attempt(async () => {
        const created = await api('POST', '/api/warehouses', {name, location: location || null});
        event.target.reset();
        toast(`Warehouse "${created.name}" created`);
        selectWarehouse(created);
    });
});

$('#delete-warehouse').addEventListener('click', () => {
    if (!confirm(`Delete warehouse "${state.warehouse.name}" and all its products?`)) return;
    attempt(async () => {
        await api('DELETE', `/api/warehouses/${state.warehouse.id}`);
        toast('Warehouse deleted');
        clearSelection();
        await loadWarehouses();
    });
});

function clearSelection() {
    state.warehouse = null;
    state.product = null;
    $('#products-title').textContent = 'Select a warehouse';
    $('#products-body').hidden = true;
    $('#delete-warehouse').hidden = true;
    $('#stock-panel').hidden = true;
}

// ---------- Products ----------

function productQuery() {
    const filters = formData($('#filter-form'));
    const params = new URLSearchParams({page: state.page, size: PAGE_SIZE, sort: filters.sort});
    for (const key of ['q', 'category', 'lowStock']) {
        if (filters[key]) params.set(key, filters[key]);
    }
    return params;
}

async function loadProducts() {
    if (!state.warehouse) return;
    const page = await api('GET', `/api/warehouses/${state.warehouse.id}/products?${productQuery()}`);
    state.totalPages = page.totalPages;

    const rows = $('#product-rows');
    rows.replaceChildren();
    for (const product of page.content) {
        const nameCell = el('td', {}, product.name);
        if (product.lowStock) nameCell.append(' ', el('span', {className: 'badge low'}, 'low'));
        const row = el('tr', {className: 'clickable' + (state.product?.id === product.id ? ' active' : '')},
            el('td', {}, product.sku),
            nameCell,
            el('td', {}, product.category),
            el('td', {className: 'num'}, product.quantity),
            el('td', {className: 'num'}, money(product.unitPrice)));
        row.addEventListener('click', () => selectProduct(product));
        rows.append(row);
    }
    $('#no-products').hidden = page.content.length > 0;
    $('#page-info').textContent = page.totalPages > 0
        ? `Page ${page.page + 1} of ${page.totalPages} · ${page.totalElements} products`
        : '';
    $('#prev-page').disabled = page.page === 0;
    $('#next-page').disabled = page.page + 1 >= page.totalPages;
}

$('#filter-form').addEventListener('submit', (event) => {
    event.preventDefault();
    state.page = 0;
    attempt(loadProducts);
});

$('#prev-page').addEventListener('click', () => {
    state.page = Math.max(0, state.page - 1);
    attempt(loadProducts);
});

$('#next-page').addEventListener('click', () => {
    state.page += 1;
    attempt(loadProducts);
});

$('#product-form').addEventListener('submit', (event) => {
    event.preventDefault();
    const data = formData(event.target);
    const body = {
        sku: data.sku,
        name: data.name,
        category: data.category,
        minQuantity: Number(data.minQuantity),
        unitPrice: Number(data.unitPrice),
        description: data.description || null,
    };
    attempt(async () => {
        const created = await api('POST', `/api/warehouses/${state.warehouse.id}/products`, body);
        event.target.reset();
        toast(`Product ${created.sku} added`);
        await loadProducts();
        selectProduct(created);
    });
});

// ---------- Stock ----------

function selectProduct(product) {
    state.product = product;
    $('#stock-panel').hidden = false;
    renderProductSummary();
    attempt(async () => {
        await loadProducts();
        await loadHistory();
    });
}

function renderProductSummary() {
    const p = state.product;
    $('#stock-title').textContent = `${p.sku} · ${p.name}`;
    const summary = $('#stock-summary');
    summary.replaceChildren(
        `In stock: ${p.quantity} · Minimum: ${p.minQuantity} · Price: ${money(p.unitPrice)} `);
    if (p.lowStock) summary.append(el('span', {className: 'badge low'}, 'low stock'));
}

async function loadHistory() {
    const base = `/api/warehouses/${state.warehouse.id}/products/${state.product.id}`;
    const page = await api('GET', `${base}/movements?size=50`);
    const rows = $('#history-rows');
    rows.replaceChildren();
    for (const movement of page.content) {
        rows.append(el('tr', {},
            el('td', {}, dateTime(movement.createdAt)),
            el('td', {}, el('span', {className: `badge ${movement.type.toLowerCase()}`}, movement.type)),
            el('td', {className: 'num'}, movement.quantity),
            el('td', {className: 'num'}, movement.balanceAfter),
            el('td', {}, movement.note || '')));
    }
    $('#no-history').hidden = page.content.length > 0;
}

$('#movement-form').addEventListener('submit', (event) => {
    event.preventDefault();
    const {type, quantity, note} = formData(event.target);
    const base = `/api/warehouses/${state.warehouse.id}/products/${state.product.id}`;
    attempt(async () => {
        const movement = await api('POST', `${base}/movements`,
            {type, quantity: Number(quantity), note: note || null});
        event.target.reset();
        toast(`${type} ${movement.quantity} recorded. New balance: ${movement.balanceAfter}`);
        state.product = await api('GET', base);
        renderProductSummary();
        await loadProducts();
        await loadHistory();
    });
});

$('#delete-product').addEventListener('click', () => {
    if (!confirm(`Delete product ${state.product.sku} and its history?`)) return;
    attempt(async () => {
        await api('DELETE', `/api/warehouses/${state.warehouse.id}/products/${state.product.id}`);
        toast('Product deleted');
        state.product = null;
        $('#stock-panel').hidden = true;
        await loadProducts();
    });
});

// ---------- Start ----------
showView();
