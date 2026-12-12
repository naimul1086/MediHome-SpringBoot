document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    updateCartBadge,
    resolveImage,
    escapeHtml,
    formatNumber,
    formatCurrency,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);
  const trCat = (c) => (window.MediHomeI18n ? window.MediHomeI18n.translateCategory(c) : c);

  let auth = await initCommonLayout();

  const urlParams = new URLSearchParams(window.location.search);
  const state = {
    category: urlParams.get('category') || '',
    search: urlParams.get('search') || '',
    price_range: urlParams.get('price_range') || 'all',
    availability: urlParams.get('availability') || 'all',
    rating: urlParams.get('rating') || 'all',
    page: Math.max(1, Number(urlParams.get('page') || 1)),
  };

  const searchInput = document.getElementById('searchInput');
  const categorySelect = document.getElementById('categorySelect');
  const priceRangeSelect = document.getElementById('priceRangeSelect');
  const availabilitySelect = document.getElementById('availabilitySelect');
  const ratingSelect = document.getElementById('ratingSelect');
  const filterForm = document.getElementById('filterForm');
  const resetFilterBtn = document.getElementById('resetFilterBtn');
  const medicineGrid = document.getElementById('medicineGrid');
  const paginationContainer = document.getElementById('paginationContainer');

  const loginModal = document.getElementById('loginModal');
  const loginModalClose = document.getElementById('loginModalClose');
  const quickLoginForm = document.getElementById('quickLoginForm');

  let lastData = null;

  function showLoginModal() {
    if (loginModal) loginModal.classList.add('active');
  }
  if (loginModalClose) {
    loginModalClose.addEventListener('click', () => loginModal.classList.remove('active'));
  }
  window.addEventListener('click', (e) => {
    if (e.target === loginModal) loginModal.classList.remove('active');
  });
  if (quickLoginForm) {
    quickLoginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        await apiFetch('/auth/login', {
          method: 'POST',
          body: {
            email: document.getElementById('loginEmail').value.trim(),
            password: document.getElementById('loginPassword').value,
          },
        });
        loginModal.classList.remove('active');
        auth = await initCommonLayout();
        showToast(t('messages.Logged in successfully!', null, 'Logged in successfully!'), 'success');
      } catch (err) {
        showToast(err.message || 'Login failed', 'error');
      }
    });
  }

  function syncUrl() {
    const p = new URLSearchParams();
    if (state.category) p.set('category', state.category);
    if (state.search) p.set('search', state.search);
    if (state.price_range && state.price_range !== 'all') p.set('price_range', state.price_range);
    if (state.availability && state.availability !== 'all') p.set('availability', state.availability);
    if (state.rating && state.rating !== 'all') p.set('rating', state.rating);
    if (state.page > 1) p.set('page', String(state.page));
    const qs = p.toString();
    window.history.replaceState({}, '', qs ? `${window.location.pathname}?${qs}` : window.location.pathname);
  }

  function renderStars(ratingVal) {
    const rating = Number(ratingVal || 0);
    let html = '';
    for (let i = 1; i <= 5; i++) {
      if (i <= rating) html += '<i class="fas fa-star"></i>';
      else if (i - 0.5 <= rating) html += '<i class="fas fa-star-half-alt"></i>';
      else html += '<i class="far fa-star"></i>';
    }
    return html;
  }

  function renderMedicines(data) {
    if (!data) return;

    const currentCats = data.categories || [];
    categorySelect.innerHTML = `<option value="">${escapeHtml(t('medicines.allCategories', null, 'All Categories'))}</option>` +
      currentCats.map((c) => `<option value="${escapeHtml(c)}">${escapeHtml(trCat(c))}</option>`).join('');
    categorySelect.value = state.category;
    searchInput.value = state.search;
    priceRangeSelect.value = state.price_range;
    availabilitySelect.value = state.availability;
    ratingSelect.value = state.rating;

    const list = data.medicines || [];
    if (list.length === 0) {
      medicineGrid.innerHTML = `<p style="text-align:center; width:100%; padding: 40px 0;">${escapeHtml(t('medicines.noMatch', null, 'No medicines matched your filters.'))}</p>`;
    } else {
      medicineGrid.innerHTML = list
        .map((med) => {
          const stockClass =
            med.stockQuantity > 10 ? 'in-stock' : med.stockQuantity > 0 ? 'low-stock' : 'out-of-stock';
          const rawStock =
            med.stockQuantity > 10 ? 'In Stock' : med.stockQuantity > 0 ? 'Low Stock' : 'Out of Stock';
          const stockText = trStatus(rawStock);
          const disabledAttr = med.stockQuantity === 0 ? 'disabled' : '';
          const ratingFormatted = formatNumber(med.ratings || 0, 1);
          const soldFormatted = formatNumber(med.soldQuantity ?? 0);
          return `
            <div class="medicine-card">
              <a href="/pages/view-details.html?id=${med.id}" class="view-details-link">${escapeHtml(t('medicines.viewDetails', null, 'View Details'))}</a>
              <div class="medicine-image">
                <img src="${escapeHtml(resolveImage(med.image, 'defaultMed.png'))}" alt="${escapeHtml(med.name)}" onerror="this.src='/assets/images/defaultMed.png'">
              </div>
              <div class="medicine-info">
                <h3 class="medicine-name">${escapeHtml(med.name)}</h3>
                <div class="medicine-price">${escapeHtml(formatCurrency(med.price))}</div>
                <div class="medicine-rating">
                  <div class="rating-stars">${renderStars(med.ratings)}</div>
                  <div class="rating-value">${escapeHtml(t('medicines.soldCount', { rating: ratingFormatted, sold: soldFormatted }, `${ratingFormatted} (${soldFormatted} sold)`))}</div>
                </div>
                <span class="medicine-status ${stockClass}">${escapeHtml(stockText)}</span>
                <div class="medicine-actions">
                  <button type="button" class="buy-now" data-id="${med.id}" ${disabledAttr}>${escapeHtml(t('medicines.buyNow', null, 'Buy Now'))}</button>
                  <button type="button" class="add-to-cart" data-id="${med.id}" ${disabledAttr}>${escapeHtml(t('medicines.addToCart', null, 'Add to Cart'))}</button>
                </div>
              </div>
            </div>
          `;
        })
        .join('');

      medicineGrid.querySelectorAll('.add-to-cart').forEach((btn) => {
        btn.addEventListener('click', async () => {
          if (!auth || !auth.user) {
            showLoginModal();
            return;
          }
          btn.disabled = true;
          try {
            const res = await apiFetch('/cart/items', {
              method: 'POST',
              body: { medicineId: Number(btn.dataset.id), quantity: 1 },
            });
            updateCartBadge(res.cartCount ?? res.cart_count ?? 0);
            showToast(res.message || t('cart.addedSuccess', null, 'Added to cart!'), 'success');
          } catch (err) {
            showToast(err.message || 'Failed to add to cart', 'error');
          } finally {
            btn.disabled = false;
          }
        });
      });

      medicineGrid.querySelectorAll('.buy-now').forEach((btn) => {
        btn.addEventListener('click', () => {
          if (!auth || !auth.user) {
            showLoginModal();
            return;
          }
          window.location.href = `/pages/checkout.html?medicineId=${btn.dataset.id}&quantity=1`;
        });
      });
    }

    // Render pagination
    const page = data.page || 1;
    const totalPages = data.totalPages || 1;
    const prevLabel = escapeHtml(t('medicines.previous', null, 'Previous'));
    const nextLabel = escapeHtml(t('medicines.next', null, 'Next'));
    let pagHtml = '';
    if (page > 1) {
      pagHtml += `<a href="#" class="page-nav" data-page="${page - 1}">${prevLabel}</a>`;
    } else {
      pagHtml += `<a href="#" class="page-nav disabled">${prevLabel}</a>`;
    }
    const start = Math.max(1, page - 2);
    const end = Math.min(totalPages, page + 2);
    for (let p = start; p <= end; p++) {
      pagHtml += `<a href="#" class="page-number ${p === page ? 'active' : ''}" data-page="${p}">${escapeHtml(formatNumber(p))}</a>`;
    }
    if (page < totalPages) {
      pagHtml += `<a href="#" class="page-nav" data-page="${page + 1}">${nextLabel}</a>`;
    } else {
      pagHtml += `<a href="#" class="page-nav disabled">${nextLabel}</a>`;
    }
    paginationContainer.innerHTML = pagHtml;

    paginationContainer.querySelectorAll('a[data-page]').forEach((a) => {
      a.addEventListener('click', (e) => {
        e.preventDefault();
        const targetPage = Number(a.dataset.page);
        if (targetPage >= 1 && targetPage <= totalPages && targetPage !== state.page) {
          state.page = targetPage;
          loadMedicines();
          window.scrollTo({ top: 0, behavior: 'smooth' });
        }
      });
    });
  }

  async function loadMedicines() {
    syncUrl();
    medicineGrid.innerHTML = `<p style="text-align:center; width:100%;">${escapeHtml(t('medicines.loading', null, 'Loading medicines...'))}</p>`;

    const query = new URLSearchParams({
      category: state.category,
      search: state.search,
      price_range: state.price_range,
      availability: state.availability,
      rating: state.rating,
      page: String(state.page),
      size: '12',
    });

    try {
      lastData = await apiFetch(`/medicines?${query.toString()}`);
      renderMedicines(lastData);
    } catch (err) {
      medicineGrid.innerHTML = `<p style="text-align:center; width:100%; color:#e53e3e;">${escapeHtml(err.message || 'Failed to load medicines')}</p>`;
    }
  }

  window.addEventListener('medihome:langchange', () => {
    renderMedicines(lastData);
  });

  filterForm.addEventListener('submit', (e) => {
    e.preventDefault();
    state.search = searchInput.value.trim();
    state.category = categorySelect.value;
    state.price_range = priceRangeSelect.value;
    state.availability = availabilitySelect.value;
    state.rating = ratingSelect.value;
    state.page = 1;
    loadMedicines();
  });

  resetFilterBtn.addEventListener('click', () => {
    state.category = '';
    state.search = '';
    state.price_range = 'all';
    state.availability = 'all';
    state.rating = 'all';
    state.page = 1;
    loadMedicines();
  });

  await loadMedicines();
});
