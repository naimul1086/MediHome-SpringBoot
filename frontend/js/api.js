/**
 * Centralized MediHome REST API & STOMP WebSocket client.
 * Uses HttpOnly JWT cookies (`credentials: 'include'`) and never stores auth tokens in web storage.
 */
(function (global) {
  'use strict';

  const metaApiBase = document.querySelector('meta[name="medihome-api-base"]')?.getAttribute('content');
  const API_BASE_URL =
    global.MEDIHOME_API_BASE_URL ||
    metaApiBase ||
    (['3000', '80', '8080', ''].includes(global.location.port)
      ? `${global.location.origin}/api`
      : `${global.location.protocol}//${global.location.hostname}:8080/api`);

  const WS_URL = (() => {
    try {
      const apiUrl = new URL(API_BASE_URL, global.location.origin);
      const wsProto = apiUrl.protocol === 'https:' ? 'wss:' : 'ws:';
      return `${wsProto}//${apiUrl.host}/ws`;
    } catch {
      const wsProto = global.location.protocol === 'https:' ? 'wss:' : 'ws:';
      return `${wsProto}//${global.location.host}/ws`;
    }
  })();

  let currentUserCache = null;

  function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function resolveImage(imagePath, fallback = 'defaultMed.png') {
    if (!imagePath || String(imagePath).trim() === '') {
      return `/assets/images/${fallback}`;
    }
    const raw = String(imagePath).trim();
    if (
      raw.startsWith('http://') ||
      raw.startsWith('https://') ||
      raw.startsWith('/api/') ||
      raw.startsWith('/assets/') ||
      raw.startsWith('data:')
    ) {
      return raw;
    }
    if (raw.startsWith('uploads/') || raw.startsWith('prescriptions/')) {
      return `${API_BASE_URL}/files/${raw}`;
    }
    if (raw.startsWith('/uploads/') || raw.startsWith('/prescriptions/')) {
      return `${API_BASE_URL}/files${raw}`;
    }
    return `/assets/images/${raw}`;
  }

  function i18nT(key, vars, fallback) {
    if (global.MediHomeI18n && typeof global.MediHomeI18n.t === 'function') {
      return global.MediHomeI18n.t(key, vars, fallback);
    }
    return fallback !== undefined ? fallback : key;
  }

  function translateText(message) {
    if (!message) return '';
    if (global.MediHomeI18n && typeof global.MediHomeI18n.translateMessage === 'function') {
      return global.MediHomeI18n.translateMessage(message);
    }
    return String(message);
  }

  function formatNumber(value, decimals = null) {
    if (global.MediHomeI18n && typeof global.MediHomeI18n.formatNumber === 'function') {
      return global.MediHomeI18n.formatNumber(value, decimals);
    }
    const num = Number(value ?? 0);
    return decimals !== null ? num.toFixed(decimals) : String(num);
  }

  function formatCurrency(value) {
    if (global.MediHomeI18n && typeof global.MediHomeI18n.formatCurrency === 'function') {
      return global.MediHomeI18n.formatCurrency(value);
    }
    const num = Number(value || 0);
    return `৳${num.toFixed(2)}`;
  }

  function formatDate(isoString, includeTime = false) {
    if (global.MediHomeI18n && typeof global.MediHomeI18n.formatDate === 'function') {
      return global.MediHomeI18n.formatDate(isoString, includeTime);
    }
    if (!isoString) return 'N/A';
    const d = new Date(isoString);
    if (Number.isNaN(d.getTime())) return String(isoString);
    return includeTime
      ? d.toLocaleString('en-US', { dateStyle: 'medium', timeStyle: 'short' })
      : d.toLocaleDateString('en-US', { year: 'numeric', month: 'long', day: 'numeric' });
  }

  function showToast(message, type = 'success') {
    let toast = document.getElementById('toast');
    if (!toast) {
      toast = document.createElement('div');
      toast.id = 'toast';
      toast.className = 'toast';
      document.body.appendChild(toast);
    }
    toast.textContent = translateText(message);
    const variant = type === 'error' ? 'error' : type === 'warning' ? 'warning' : type === 'info' ? 'info' : 'success';
    toast.className = `toast show ${variant}`;
    clearTimeout(toast._timer);
    toast._timer = setTimeout(() => {
      toast.classList.remove('show');
    }, 3200);
  }

  function showFlash(message, category = 'success', containerSelector = '.flash-messages') {
    let container = document.querySelector(containerSelector);
    if (!container) {
      container = document.createElement('div');
      container.className = 'flash-messages';
      document.body.prepend(container);
    }
    const alert = document.createElement('div');
    alert.className = `alert alert-${category} show`;
    alert.textContent = translateText(message);
    container.appendChild(alert);
    setTimeout(() => {
      alert.classList.remove('show');
      alert.classList.add('hide');
      setTimeout(() => alert.remove(), 450);
    }, 3200);
  }

  async function apiFetch(path, options = {}) {
    const url = path.startsWith('http') ? path : `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;
    const headers = new Headers(options.headers || {});
    let body = options.body;

    if (body && !(body instanceof FormData) && typeof body === 'object' && !(body instanceof Blob)) {
      if (!headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
      body = JSON.stringify(body);
    }

    const res = await fetch(url, {
      ...options,
      headers,
      body,
      credentials: 'include',
    });

    if (options.rawResponse) {
      if (!res.ok) {
        const text = await res.text();
        let errMsg = `Request failed (${res.status})`;
        try {
          const parsed = JSON.parse(text);
          errMsg = parsed.message || errMsg;
        } catch {}
        const err = new Error(errMsg);
        err.status = res.status;
        throw err;
      }
      return res;
    }

    const contentType = res.headers.get('content-type') || '';
    const payload = contentType.includes('application/json') ? await res.json() : await res.text();

    if (!res.ok) {
      const msg = (payload && typeof payload === 'object' && payload.message) ? payload.message : `Request failed (${res.status})`;
      const err = new Error(msg);
      err.status = res.status;
      err.payload = payload;
      throw err;
    }
    return payload;
  }

  async function getCurrentUser(forceRefresh = false) {
    if (currentUserCache && !forceRefresh) {
      return currentUserCache;
    }
    try {
      const data = await apiFetch('/auth/me');
      currentUserCache = data;
      return data;
    } catch {
      currentUserCache = null;
      return null;
    }
  }

  async function logout() {
    try {
      await apiFetch('/auth/logout', { method: 'POST' });
    } catch {}
    currentUserCache = null;
    global.location.href = '/index.html';
  }

  let lastCartCount = 0;

  function updateCartBadge(count) {
    if (count !== undefined && count !== null) {
      lastCartCount = Number(count) || 0;
    }
    const val = formatNumber(lastCartCount);
    document.querySelectorAll('.cart-count, .mobile-tab-badge').forEach((el) => {
      el.textContent = val;
    });
  }

  function applyTheme(theme) {
    const next = theme === 'dark' ? 'dark' : 'light';
    document.documentElement.setAttribute('data-theme', next);
    document.documentElement.classList.toggle('dark', next === 'dark');
    if (document.body) {
      document.body.setAttribute('data-theme', next);
    }
    const themeToggle = document.getElementById('themeToggle');
    if (themeToggle) {
      const iconName = next === 'dark' ? 'sun' : 'moon';
      themeToggle.setAttribute(
        'aria-label',
        next === 'dark'
          ? i18nT('common.switchToLight', null, 'Switch to light mode')
          : i18nT('common.switchToDark', null, 'Switch to dark mode')
      );
      themeToggle.setAttribute(
        'title',
        next === 'dark'
          ? i18nT('common.lightMode', null, 'Light Mode')
          : i18nT('common.darkMode', null, 'Dark Mode')
      );
      if (global.MediHomeIcons) {
        themeToggle.innerHTML = global.MediHomeIcons.svg(iconName);
      } else {
        themeToggle.innerHTML = `<i data-lucide="${iconName}"></i>`;
      }
    }
    global.dispatchEvent(new CustomEvent('medihome:themechange', { detail: { theme: next } }));
  }

  function initThemeToggle() {
    const savedTheme = global.localStorage.getItem('medihome_theme') || 'light';
    applyTheme(savedTheme);
    const themeToggle = document.getElementById('themeToggle');
    if (!themeToggle || themeToggle.dataset.boundTheme) return;
    themeToggle.dataset.boundTheme = '1';
    themeToggle.addEventListener('click', () => {
      const current = document.documentElement.getAttribute('data-theme') || 'light';
      const next = current === 'dark' ? 'light' : 'dark';
      global.localStorage.setItem('medihome_theme', next);
      applyTheme(next);
    });
  }

  function initMobileMenu() {
    const mobileMenuToggle = document.getElementById('mobileMenuToggle');
    const navLinks = document.getElementById('navLinks');
    if (!mobileMenuToggle || !navLinks || mobileMenuToggle.dataset.boundMenu) return;
    mobileMenuToggle.dataset.boundMenu = '1';
    const syncIcon = (open) => {
      const name = open ? 'x' : 'menu';
      if (global.MediHomeIcons) {
        mobileMenuToggle.innerHTML = global.MediHomeIcons.svg(name);
      } else {
        mobileMenuToggle.innerHTML = `<i data-lucide="${name}"></i>`;
      }
    };
    syncIcon(false);
    mobileMenuToggle.addEventListener('click', (e) => {
      e.stopPropagation();
      const open = navLinks.classList.toggle('active');
      syncIcon(open);
    });
    document.addEventListener('click', (e) => {
      if (navLinks.classList.contains('active') && !navLinks.contains(e.target) && !mobileMenuToggle.contains(e.target)) {
        navLinks.classList.remove('active');
        syncIcon(false);
      }
    });
  }

  function initMobileBottomNav(user) {
    if (!document.querySelector('header') || document.querySelector('.admin-container')) return;
    if (document.getElementById('mobileBottomNav')) return;
    document.body.classList.add('has-bottom-nav');

    const path = global.location.pathname;
    const isHome = path === '/' || path.endsWith('/index.html');
    const isMed = path.includes('medicines') || path.includes('view-details');
    const isCart = path.includes('cart') || path.includes('checkout');
    const isRx = path.includes('upload-prescription');
    const isAccount = path.includes('dashboard') || path.includes('login') || path.includes('signup');
    const accountHref = user
      ? (String(user.role || '').toLowerCase() === 'admin' ? '/pages/admin-dashboard.html' : '/pages/dashboard.html')
      : '/pages/login.html';

    const iconHtml = (name) => (global.MediHomeIcons ? global.MediHomeIcons.svg(name) : `<i data-lucide="${name}"></i>`);
    const nav = document.createElement('nav');
    nav.id = 'mobileBottomNav';
    nav.className = 'mobile-bottom-nav';
    nav.setAttribute('data-i18n-aria', 'nav.mobileNavLabel');
    nav.setAttribute('aria-label', i18nT('nav.mobileNavLabel', null, 'Mobile navigation'));
    nav.innerHTML = `
      <a href="/index.html" class="mobile-tab-item ${isHome ? 'active' : ''}">${iconHtml('home')}<span data-i18n="nav.home">${escapeHtml(i18nT('nav.home', null, 'Home'))}</span></a>
      <a href="/pages/medicines.html" class="mobile-tab-item ${isMed ? 'active' : ''}">${iconHtml('pill')}<span data-i18n="nav.medicines">${escapeHtml(i18nT('nav.medicines', null, 'Medicines'))}</span></a>
      <a href="/pages/cart.html" class="mobile-tab-item ${isCart ? 'active' : ''}">${iconHtml('shopping-cart')}<span class="mobile-tab-badge">${escapeHtml(formatNumber(lastCartCount))}</span><span data-i18n="nav.cartShort">${escapeHtml(i18nT('nav.cartShort', null, 'Cart'))}</span></a>
      <a href="/pages/upload-prescription.html" class="mobile-tab-item ${isRx ? 'active' : ''}">${iconHtml('file-up')}<span data-i18n="nav.uploadRxShort">${escapeHtml(i18nT('nav.uploadRxShort', null, 'Upload Rx'))}</span></a>
      <a href="${accountHref}" class="mobile-tab-item ${isAccount ? 'active' : ''}">${iconHtml('user')}<span data-i18n="${user ? 'nav.account' : 'nav.login'}">${escapeHtml(i18nT(user ? 'nav.account' : 'nav.login', null, user ? 'Account' : 'Login'))}</span></a>
    `;
    document.body.appendChild(nav);
  }

  function mountLanguageSwitchers() {
    if (!global.MediHomeI18n) return;
    const { createSwitcherElement, syncAllSwitchers, applyTranslations } = global.MediHomeI18n;

    const headerActions = document.querySelector('.header-actions');
    if (headerActions && !headerActions.querySelector('.lang-switcher')) {
      const sw = createSwitcherElement(false);
      const themeBtn = headerActions.querySelector('#themeToggle');
      if (themeBtn) {
        headerActions.insertBefore(sw, themeBtn);
      } else {
        headerActions.prepend(sw);
      }
    }

    const navLinks = document.getElementById('navLinks');
    if (navLinks && !navLinks.querySelector('.mobile-nav-lang-row')) {
      const row = document.createElement('div');
      row.className = 'mobile-nav-lang-row';
      const label = document.createElement('span');
      label.setAttribute('data-i18n', 'common.languageLabel');
      label.style.fontSize = '0.85rem';
      label.style.fontWeight = '600';
      label.style.color = 'var(--text-secondary)';
      label.textContent = i18nT('common.languageLabel', null, 'Language');
      row.appendChild(label);
      row.appendChild(createSwitcherElement(true));
      navLinks.appendChild(row);
    }

    const secondaryContainer =
      document.querySelector('.auth-top-actions') ||
      document.querySelector('.top-bar-actions') ||
      document.querySelector('.chat-header-actions');

    if (secondaryContainer && !secondaryContainer.querySelector('.lang-switcher')) {
      const sw = createSwitcherElement(true);
      const themeBtn = secondaryContainer.querySelector('#themeToggle');
      if (themeBtn) {
        secondaryContainer.insertBefore(sw, themeBtn);
      } else {
        secondaryContainer.prepend(sw);
      }
    } else if (!headerActions && !secondaryContainer) {
      const themeToggle = document.getElementById('themeToggle');
      if (themeToggle && themeToggle.parentElement && !themeToggle.parentElement.querySelector('.lang-switcher')) {
        themeToggle.parentElement.insertBefore(createSwitcherElement(true), themeToggle);
      } else if (!themeToggle && !document.querySelector('.floating-page-controls')) {
        const floating = document.createElement('div');
        floating.className = 'floating-page-controls';
        floating.appendChild(createSwitcherElement(true));
        document.body.appendChild(floating);
      }
    }

    applyTranslations(document);
    syncAllSwitchers();
  }

  function initUserDropdown() {
    const userProfile = document.getElementById('userProfile');
    const dropdownMenu = document.getElementById('dropdownMenu');
    if (!userProfile || !dropdownMenu || userProfile.dataset.boundDrop) return;
    userProfile.dataset.boundDrop = '1';
    userProfile.addEventListener('click', (e) => {
      e.stopPropagation();
      dropdownMenu.classList.toggle('active');
    });
    document.addEventListener('click', (e) => {
      if (!userProfile.contains(e.target) && !dropdownMenu.contains(e.target)) {
        dropdownMenu.classList.remove('active');
      }
    });
  }

  function renderUserDropdown(user) {
    const dropdownMenu = document.getElementById('dropdownMenu');
    if (!dropdownMenu) return;
    if (user) {
      const isAdmin = String(user.role || '').toLowerCase() === 'admin';
      dropdownMenu.innerHTML = isAdmin
        ? `
          <a href="/pages/admin-dashboard.html" data-i18n="nav.adminDashboard">${escapeHtml(i18nT('nav.adminDashboard', null, 'Admin Dashboard'))}</a>
          <a href="/pages/dashboard.html" data-i18n="nav.customerDashboard">${escapeHtml(i18nT('nav.customerDashboard', null, 'Customer Dashboard'))}</a>
          <a href="#" id="globalLogoutLink" data-i18n="nav.logout">${escapeHtml(i18nT('nav.logout', null, 'Logout'))}</a>
        `
        : `
          <a href="/pages/dashboard.html" data-i18n="nav.profile">${escapeHtml(i18nT('nav.profile', null, 'Profile'))}</a>
          <a href="/pages/cart.html" data-i18n="nav.myCart">${escapeHtml(i18nT('nav.myCart', null, 'My Cart'))}</a>
          <a href="#" id="globalLogoutLink" data-i18n="nav.logout">${escapeHtml(i18nT('nav.logout', null, 'Logout'))}</a>
        `;
      const logoutEl = document.getElementById('globalLogoutLink');
      if (logoutEl) {
        logoutEl.addEventListener('click', (e) => {
          e.preventDefault();
          logout();
        });
      }
    } else {
      dropdownMenu.innerHTML = `
        <a href="/pages/login.html" data-i18n="nav.login">${escapeHtml(i18nT('nav.login', null, 'Login'))}</a>
        <a href="/pages/signup.html" data-i18n="nav.signup">${escapeHtml(i18nT('nav.signup', null, 'Signup'))}</a>
      `;
    }
  }

  function initNewsletterForms() {
    document.querySelectorAll('.newsletter-form').forEach((form) => {
      if (form.dataset.boundNewsletter) return;
      form.dataset.boundNewsletter = '1';
      form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const input = form.querySelector('input[type="email"]');
        const email = input ? input.value.trim() : '';
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
          showToast(i18nT('messages.Please enter a valid email address', null, 'Please enter a valid email address'), 'error');
          return;
        }
        try {
          const res = await apiFetch('/newsletter/subscribe', {
            method: 'POST',
            body: { email },
          });
          showToast(res.message || 'Subscribed to newsletter!', 'success');
          if (input) input.value = '';
        } catch (err) {
          showToast(err.message || 'Subscription failed', 'error');
        }
      });
    });
  }

  async function initCommonLayout() {
    if (global.MediHomeI18n?.ready) {
      await global.MediHomeI18n.ready;
    }
    initThemeToggle();
    initMobileMenu();
    initUserDropdown();
    initNewsletterForms();
    mountLanguageSwitchers();

    const auth = await getCurrentUser(true);
    const user = auth?.user || null;
    updateCartBadge(auth?.cartCount || 0);
    initMobileBottomNav(user);

    const userProfile = document.getElementById('userProfile');
    if (userProfile && user) {
      userProfile.src = resolveImage(user.image, 'defaultUser.png');
      userProfile.alt = user.name || i18nT('common.userFallback', null, 'User Profile');
      userProfile.onerror = () => {
        userProfile.src = '/assets/images/defaultUser.png';
      };
    }

    renderUserDropdown(user);
    if (global.MediHomeI18n) {
      global.MediHomeI18n.applyTranslations(document);
    }

    return auth;
  }

  async function requireAuth(requiredRole = null) {
    const auth = await getCurrentUser(true);
    if (!auth || !auth.user) {
      const next = encodeURIComponent(global.location.pathname + global.location.search);
      global.location.href = `/pages/login.html?redirect=${next}`;
      return null;
    }
    if (requiredRole && String(auth.user.role || '').toLowerCase() !== requiredRole.toLowerCase()) {
      global.location.href = '/pages/dashboard.html';
      return null;
    }
    return auth;
  }

  function recordRecentlyViewed(medicine) {
    if (!medicine || !medicine.id) return;
    try {
      const list = JSON.parse(global.localStorage.getItem('medihome_recent_medicines') || '[]');
      const filtered = list.filter((m) => Number(m.id) !== Number(medicine.id));
      filtered.unshift({
        id: medicine.id,
        name: medicine.name,
        price: medicine.price,
        image: medicine.image,
        ratings: medicine.ratings,
      });
      global.localStorage.setItem('medihome_recent_medicines', JSON.stringify(filtered.slice(0, 6)));
    } catch {}
  }

  function getRecentlyViewed() {
    try {
      return JSON.parse(global.localStorage.getItem('medihome_recent_medicines') || '[]');
    } catch {
      return [];
    }
  }

  async function downloadWithAuth(path, fallbackFilename) {
    const res = await apiFetch(path, { rawResponse: true });
    const blob = await res.blob();
    const disposition = res.headers.get('content-disposition') || '';
    const match = disposition.match(/filename="?([^"]+)"?/i);
    const filename = match ? match[1] : fallbackFilename;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }

  /**
   * Minimal STOMP 1.2 WebSocket client over native WebSocket.
   * Connects to Spring Boot /ws using short-lived token from GET /api/auth/ws-token.
   */
  async function connectStomp({ onConnect, onError } = {}) {
    const tokenRes = await apiFetch('/auth/ws-token');
    const token = tokenRes.token;
    const ws = new WebSocket(WS_URL);
    let connected = false;
    let subCounter = 1;
    const subscriptions = new Map();
    let buffer = '';

    function encodeFrame(command, headers = {}, body = '') {
      let frame = `${command}\n`;
      for (const [k, v] of Object.entries(headers)) {
        frame += `${k}:${v}\n`;
      }
      frame += `\n${body}\u0000`;
      return frame;
    }

    function parseFrame(raw) {
      const clean = raw.replace(/\r\n/g, '\n');
      const splitIdx = clean.indexOf('\n\n');
      if (splitIdx === -1) return null;
      const headLines = clean.slice(0, splitIdx).split('\n');
      const command = headLines[0].trim();
      const headers = {};
      for (let i = 1; i < headLines.length; i++) {
        const line = headLines[i];
        const colon = line.indexOf(':');
        if (colon > 0) {
          headers[line.slice(0, colon)] = line.slice(colon + 1);
        }
      }
      const body = clean.slice(splitIdx + 2);
      return { command, headers, body };
    }

    const client = {
      subscribe(destination, callback) {
        const id = `sub-${subCounter++}`;
        subscriptions.set(id, callback);
        if (connected) {
          ws.send(encodeFrame('SUBSCRIBE', { id, destination }));
        } else {
          client._pendingSubs.push({ id, destination });
        }
        return id;
      },
      send(destination, payloadObj) {
        const body = typeof payloadObj === 'string' ? payloadObj : JSON.stringify(payloadObj);
        ws.send(
          encodeFrame('SEND', {
            destination,
            'content-type': 'application/json',
          }, body)
        );
      },
      disconnect() {
        try {
          if (ws.readyState === WebSocket.OPEN) {
            ws.send(encodeFrame('DISCONNECT'));
          }
          ws.close();
        } catch {}
      },
      _pendingSubs: [],
    };

    ws.onopen = () => {
      ws.send(
        encodeFrame('CONNECT', {
          'accept-version': '1.2,1.1,1.0',
          'heart-beat': '10000,10000',
          Authorization: `Bearer ${token}`,
        })
      );
    };

    ws.onmessage = (event) => {
      buffer += typeof event.data === 'string' ? event.data : '';
      let nullIdx;
      while ((nullIdx = buffer.indexOf('\u0000')) !== -1) {
        const rawFrame = buffer.slice(0, nullIdx);
        buffer = buffer.slice(nullIdx + 1);
        if (!rawFrame.trim()) continue;
        const frame = parseFrame(rawFrame);
        if (!frame) continue;
        if (frame.command === 'CONNECTED') {
          connected = true;
          client._pendingSubs.forEach((s) => {
            ws.send(encodeFrame('SUBSCRIBE', { id: s.id, destination: s.destination }));
          });
          client._pendingSubs = [];
          if (onConnect) onConnect(client);
        } else if (frame.command === 'MESSAGE') {
          const cb = subscriptions.get(frame.headers.subscription);
          if (cb) {
            let parsed = frame.body;
            try {
              parsed = JSON.parse(frame.body);
            } catch {}
            cb(parsed, frame);
          }
        } else if (frame.command === 'ERROR') {
          if (onError) onError(new Error(frame.headers.message || frame.body || 'STOMP Error'));
        }
      }
    };

    ws.onerror = (err) => {
      if (onError) onError(err);
    };

    return client;
  }

  try {
    applyTheme(global.localStorage.getItem('medihome_theme') || 'light');
    document.addEventListener('DOMContentLoaded', () => {
      initThemeToggle();
      mountLanguageSwitchers();
      initNewsletterForms();
    });
    global.addEventListener('medihome:langchange', () => {
      applyTheme(document.documentElement.getAttribute('data-theme') || 'light');
      updateCartBadge();
    });
  } catch {}

  global.MediHomeAPI = {
    API_BASE_URL,
    WS_URL,
    apiFetch,
    getCurrentUser,
    logout,
    requireAuth,
    initCommonLayout,
    mountLanguageSwitchers,
    updateCartBadge,
    resolveImage,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    showToast,
    showFlash,
    recordRecentlyViewed,
    getRecentlyViewed,
    downloadWithAuth,
    connectStomp,
  };
})(window);
