/**
 * MediHome Centralized Bilingual Localization Engine (English & Bengali / বাংলা)
 * Loads /translations/{en,bn}.json, translates DOM nodes declaratively & dynamically,
 * and formats numbers, currency, dates, statuses, and server notifications.
 */
(function (global) {
  'use strict';

  const STORAGE_KEY = 'medihome_lang';
  const SUPPORTED = ['en', 'bn'];
  const cache = {};
  const inflight = {};

  function normalizeLang(raw) {
    return raw === 'bn' ? 'bn' : 'en';
  }

  let currentLang = 'en';
  try {
    currentLang = normalizeLang(global.localStorage.getItem(STORAGE_KEY));
  } catch {
    currentLang = 'en';
  }

  function applyDocumentLangAttr(lang) {
    const html = document.documentElement;
    if (html) {
      html.setAttribute('lang', lang);
      html.setAttribute('data-lang', lang);
    }
  }

  applyDocumentLangAttr(currentLang);

  async function loadDictionary(lang) {
    const code = normalizeLang(lang);
    if (cache[code]) return cache[code];
    if (inflight[code]) return inflight[code];

    inflight[code] = fetch(`/translations/${code}.json`, { cache: 'no-cache' })
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((data) => {
        cache[code] = data || {};
        return cache[code];
      })
      .catch(() => cache[code] || {});

    return inflight[code];
  }

  const ready = (async () => {
    await Promise.all([loadDictionary('en'), loadDictionary(currentLang)]);
    applyTranslations(document);
    syncAllSwitchers();
    return currentLang;
  })();

  function getByPath(obj, path) {
    if (!obj || !path) return undefined;
    const parts = String(path).split('.');
    let cur = obj;
    for (const part of parts) {
      if (cur && typeof cur === 'object' && Object.prototype.hasOwnProperty.call(cur, part)) {
        cur = cur[part];
      } else {
        return undefined;
      }
    }
    return cur;
  }

  function interpolate(str, vars) {
    if (typeof str !== 'string') return str;
    if (!vars || typeof vars !== 'object') return str;
    return str.replace(/\{\{(\w+)\}\}/g, (_, k) => {
      return Object.prototype.hasOwnProperty.call(vars, k) && vars[k] !== undefined && vars[k] !== null
        ? String(vars[k])
        : '';
    });
  }

  function t(key, vars = null, fallback = null) {
    if (!key) return fallback || '';
    const dict = cache[currentLang];
    const enDict = cache.en;
    let val = getByPath(dict, key);
    if (val === undefined) {
      val = getByPath(enDict, key);
    }
    if (typeof val === 'string') {
      return interpolate(val, vars);
    }
    return fallback !== null ? interpolate(String(fallback), vars) : key;
  }

  function parseVars(el) {
    const raw = el.getAttribute('data-i18n-vars');
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch {
      return null;
    }
  }

  function syncAllSwitchers() {
    document.querySelectorAll('.lang-switcher').forEach((sw) => {
      sw.setAttribute('aria-label', t('common.languageLabel', null, 'Language'));
      sw.querySelectorAll('.lang-btn').forEach((btn) => {
        const active = btn.dataset.lang === currentLang;
        btn.classList.toggle('active', active);
        btn.setAttribute('aria-pressed', active ? 'true' : 'false');
      });
    });
  }

  function applyTranslations(root = document) {
    if (!root || !root.querySelectorAll) return;

    root.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (!key) return;
      const val = t(key, parseVars(el));
      if (el.tagName === 'TITLE') {
        document.title = val;
      } else if (val !== key || cache[currentLang] || cache.en) {
        el.textContent = val;
      }
    });

    root.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
      const key = el.getAttribute('data-i18n-placeholder');
      if (key) el.setAttribute('placeholder', t(key, parseVars(el)));
    });

    root.querySelectorAll('[data-i18n-title]').forEach((el) => {
      const key = el.getAttribute('data-i18n-title');
      if (key) el.setAttribute('title', t(key, parseVars(el)));
    });

    root.querySelectorAll('[data-i18n-aria]').forEach((el) => {
      const key = el.getAttribute('data-i18n-aria');
      if (key) el.setAttribute('aria-label', t(key, parseVars(el)));
    });

    const titleMeta = document.querySelector('title[data-i18n]');
    if (titleMeta) {
      const key = titleMeta.getAttribute('data-i18n');
      const translatedTitle = t(key, parseVars(titleMeta));
      if (translatedTitle !== key) {
        document.title = translatedTitle;
      }
    }

    syncAllSwitchers();
  }

  async function setLanguage(lang) {
    const next = normalizeLang(lang);
    currentLang = next;
    try {
      global.localStorage.setItem(STORAGE_KEY, next);
    } catch {}
    applyDocumentLangAttr(next);
    await Promise.all([loadDictionary('en'), loadDictionary(next)]);
    applyTranslations(document);
    syncAllSwitchers();
    global.dispatchEvent(new CustomEvent('medihome:langchange', { detail: { lang: next } }));
    return next;
  }

  function getLang() {
    return currentLang;
  }

  function formatNumber(value, decimals = null) {
    const num = Number(value ?? 0);
    if (!Number.isFinite(num)) return String(value ?? '');
    const locale = currentLang === 'bn' ? 'bn-BD' : 'en-US';
    const opts = decimals !== null
      ? { minimumFractionDigits: decimals, maximumFractionDigits: decimals }
      : {};
    try {
      return new Intl.NumberFormat(locale, opts).format(num);
    } catch {
      return decimals !== null ? num.toFixed(decimals) : String(num);
    }
  }

  function formatCurrency(value) {
    const num = Number(value || 0);
    return `৳${formatNumber(num, 2)}`;
  }

  function formatDate(isoString, includeTime = false) {
    if (!isoString) return t('common.na', null, 'N/A');
    const d = new Date(isoString);
    if (Number.isNaN(d.getTime())) return String(isoString);
    const locale = currentLang === 'bn' ? 'bn-BD' : 'en-US';
    try {
      return includeTime
        ? d.toLocaleString(locale, { dateStyle: 'medium', timeStyle: 'short' })
        : d.toLocaleDateString(locale, { year: 'numeric', month: 'long', day: 'numeric' });
    } catch {
      return String(isoString);
    }
  }

  function translateStatus(status) {
    if (!status) return '';
    const raw = String(status).trim();
    const map = {
      'in stock': 'status.inStock',
      'low stock': 'status.lowStock',
      'out of stock': 'status.outOfStock',
      'paid & confirmed': 'status.paidConfirmed',
    };
    const mapped = map[raw.toLowerCase()];
    if (mapped) return t(mapped, null, raw);
    const direct = getByPath(cache[currentLang], `status.${raw}`) ?? getByPath(cache.en, `status.${raw}`);
    if (typeof direct === 'string') return direct;
    const cap = raw.charAt(0).toUpperCase() + raw.slice(1).toLowerCase();
    return t(`status.${cap}`, null, raw);
  }

  function translatePayment(method) {
    if (!method) return '';
    const raw = String(method).trim();
    const norm = raw.toLowerCase();
    if (norm === 'cod' || norm === 'cash on delivery') return t('payment.cod', null, raw);
    if (norm === 'bkash') return t('payment.bkash', null, raw);
    if (norm === 'nagad') return t('payment.nagad', null, raw);
    if (norm === 'rocket') return t('payment.rocket', null, raw);
    return raw;
  }

  function translateDelivery(nameOrId) {
    if (!nameOrId) return '';
    const raw = String(nameOrId).trim();
    const norm = raw.toLowerCase();
    if (norm === 'standard' || norm.includes('standard')) return t('delivery.standard', null, raw);
    if (norm === 'express' || norm.includes('express')) return t('delivery.express', null, raw);
    if (norm === 'sameday' || norm.includes('same-day') || norm.includes('same day')) {
      return t('delivery.sameday', null, raw);
    }
    if (norm === 'free') return t('delivery.free', null, raw);
    return raw;
  }

  function translateCategory(category) {
    if (!category) return '';
    const raw = String(category).trim();
    const val = getByPath(cache[currentLang], `categories.${raw}`) ?? getByPath(cache.en, `categories.${raw}`);
    return typeof val === 'string' ? val : raw;
  }

  function translateMessage(msg) {
    if (!msg) return '';
    const raw = String(msg).trim();
    const direct = getByPath(cache[currentLang], `messages.${raw}`);
    if (typeof direct === 'string') return direct;

    // Handle common dynamic backend error templates gracefully in Bengali
    if (currentLang === 'bn') {
      let m;
      if ((m = raw.match(/^Not enough stock for (.+?)\. Available:\s*(\d+)$/i))) {
        return `${m[1]}-এর পর্যাপ্ত স্টক নেই। অবশিষ্ট: ${formatNumber(Number(m[2]))}`;
      }
      if ((m = raw.match(/^(.+?) added to cart!?$/i))) {
        return `${m[1]} কার্টে যোগ করা হয়েছে!`;
      }
      if ((m = raw.match(/^(.+?) added to cart$/i))) {
        return `${m[1]} কার্টে যোগ করা হয়েছে!`;
      }
      if ((m = raw.match(/^Failed to send verification email:\s*(.+)$/i))) {
        return `যাচাইকরণ ইমেইল পাঠানো যায়নি: ${m[1]}`;
      }
    }
    return raw;
  }

  function createSwitcherElement(compact = false) {
    const wrap = document.createElement('div');
    wrap.className = `lang-switcher${compact ? ' lang-switcher--compact' : ''}`;
    wrap.setAttribute('role', 'group');
    wrap.setAttribute('aria-label', t('common.languageLabel', null, 'Language'));

    const globeSvg = global.MediHomeIcons ? global.MediHomeIcons.svg('globe') : '';
    const iconSpan = document.createElement('span');
    iconSpan.className = 'lang-switcher-icon';
    iconSpan.setAttribute('aria-hidden', 'true');
    iconSpan.innerHTML = globeSvg;
    wrap.appendChild(iconSpan);

    const options = compact
      ? [
          { lang: 'en', label: 'EN' },
          { lang: 'bn', label: 'বাংলা' },
        ]
      : [
          { lang: 'en', label: 'English' },
          { lang: 'bn', label: 'বাংলা' },
        ];

    options.forEach((opt) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = `lang-btn${currentLang === opt.lang ? ' active' : ''}`;
      btn.dataset.lang = opt.lang;
      btn.textContent = opt.label;
      btn.setAttribute('aria-pressed', currentLang === opt.lang ? 'true' : 'false');
      btn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        if (currentLang !== opt.lang) {
          setLanguage(opt.lang);
        }
      });
      wrap.appendChild(btn);
    });

    return wrap;
  }

  document.addEventListener('DOMContentLoaded', () => {
    ready.then(() => {
      applyTranslations(document);
      syncAllSwitchers();
    });
  });

  global.MediHomeI18n = {
    SUPPORTED,
    ready,
    getLang,
    setLanguage,
    t,
    applyTranslations,
    syncAllSwitchers,
    createSwitcherElement,
    formatNumber,
    formatCurrency,
    formatDate,
    translateStatus,
    translatePayment,
    translateDelivery,
    translateCategory,
    translateMessage,
  };
})(window);
