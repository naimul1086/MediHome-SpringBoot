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
    recordRecentlyViewed,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);

  const auth = await initCommonLayout();
  const params = new URLSearchParams(window.location.search);
  const medicineId = Number(params.get('id'));

  if (!medicineId) {
    window.location.href = '/pages/medicines.html';
    return;
  }

  const qtyInput = document.getElementById('medQuantityInput');
  const qtyDecrease = document.getElementById('qtyDecrease');
  const qtyIncrease = document.getElementById('qtyIncrease');
  const addToCartBtn = document.getElementById('addToCartBtn');
  const buyNowBtn = document.getElementById('buyNowBtn');

  let currentMedicine = null;
  let lastData = null;
  let loadFailed = false;

  function renderStars(val) {
    const r = Number(val || 0);
    let html = '';
    for (let i = 1; i <= 5; i++) {
      if (i <= r) html += '<i class="fas fa-star"></i>';
      else if (i - 0.5 <= r) html += '<i class="fas fa-star-half-alt"></i>';
      else html += '<i class="far fa-star"></i>';
    }
    return html;
  }

  function renderDetails(data) {
    if (!data || !data.medicine) return;
    const med = data.medicine;

    document.title = t('details.pageTitleNamed', { name: med.name }, `${med.name} - MediHome`);
    const imgEl = document.getElementById('medImage');
    imgEl.src = resolveImage(med.image, 'defaultMed.png');
    imgEl.alt = med.name;
    imgEl.onerror = () => {
      imgEl.src = '/assets/images/defaultMed.png';
    };

    document.getElementById('medName').textContent = med.name;
    document.getElementById('medPrice').textContent = formatCurrency(med.price);
    document.getElementById('medStars').innerHTML = renderStars(med.ratings);

    const ratingStr = formatNumber(med.ratings || 0, 1);
    const soldStr = formatNumber(med.soldQuantity ?? 0);
    document.getElementById('medRatingText').textContent = t(
      'medicines.soldCount',
      { rating: ratingStr, sold: soldStr },
      `${ratingStr} (${soldStr} sold)`
    );
    document.getElementById('medDescription').textContent =
      med.details || t('details.defaultDescription', null, 'Genuine pharmaceutical product sourced from authorized distributors.');

    const stockInfo = document.getElementById('medStockInfo');
    if (med.stockQuantity > 0) {
      const lowNote = med.stockQuantity <= 10
        ? ` <span>${escapeHtml(t('details.lowStockNote', { count: formatNumber(med.stockQuantity) }, `Only ${med.stockQuantity} left in stock - order soon`))}</span>`
        : '';
      stockInfo.innerHTML = `<span class="stock-badge in-stock">${escapeHtml(trStatus('In Stock'))}</span>${lowNote}`;
      qtyInput.max = String(med.stockQuantity);
    } else {
      stockInfo.innerHTML = `<span class="stock-badge out-of-stock">${escapeHtml(trStatus('Out of Stock'))}</span>`;
      addToCartBtn.disabled = true;
      buyNowBtn.disabled = true;
    }

    const recGrid = document.getElementById('recommendedGrid');
    const recs = data.recommendedMedicines || [];
    if (recs.length === 0) {
      recGrid.innerHTML = `<p>${escapeHtml(t('details.noRecommended', null, 'No recommended medicines available at the moment.'))}</p>`;
    } else {
      recGrid.innerHTML = recs
        .map((r) => {
          const rRating = formatNumber(r.ratings || 0, 1);
          const rSold = formatNumber(r.soldQuantity ?? 0);
          return `
            <div class="medicine-card">
              <div class="medicine-card-image">
                <img src="${escapeHtml(resolveImage(r.image, 'defaultMed.png'))}" alt="${escapeHtml(r.name)}" onerror="this.src='/assets/images/defaultMed.png'">
              </div>
              <div class="medicine-card-content">
                <h3 class="medicine-card-title">${escapeHtml(r.name)}</h3>
                <div class="medicine-card-price">${escapeHtml(formatCurrency(r.price))}</div>
                <div class="medicine-card-rating">
                  <div class="stars">${renderStars(r.ratings)}</div>
                  <div class="rating-text">${escapeHtml(t('medicines.soldCount', { rating: rRating, sold: rSold }, `${rRating} (${rSold} sold)`))}</div>
                </div>
                <a href="/pages/view-details.html?id=${r.id}" class="view-details-link">${escapeHtml(t('medicines.viewDetails', null, 'View Details'))}</a>
                <button type="button" class="add-to-cart-btn" data-id="${r.id}" ${r.stockQuantity === 0 ? 'disabled' : ''}>${escapeHtml(t('details.addToCart', null, 'Add to Cart'))}</button>
              </div>
            </div>
          `;
        })
        .join('');

      recGrid.querySelectorAll('.add-to-cart-btn').forEach((btn) => {
        btn.addEventListener('click', async () => {
          if (!auth || !auth.user) {
            window.location.href = '/pages/login.html';
            return;
          }
          try {
            const res = await apiFetch('/cart/items', {
              method: 'POST',
              body: { medicineId: Number(btn.dataset.id), quantity: 1 },
            });
            updateCartBadge(res.cartCount ?? res.cart_count ?? 0);
            showToast(t('cart.addedSuccess', null, 'Item added to cart!'), 'success');
          } catch (err) {
            showToast(err.message || 'Could not add item', 'error');
          }
        });
      });
    }
  }

  qtyDecrease.addEventListener('click', () => {
    const val = Math.max(1, Number(qtyInput.value || 1) - 1);
    qtyInput.value = String(val);
  });
  qtyIncrease.addEventListener('click', () => {
    const maxStock = currentMedicine ? currentMedicine.stockQuantity : 99;
    const val = Math.min(maxStock, Number(qtyInput.value || 1) + 1);
    qtyInput.value = String(val);
  });

  addToCartBtn.addEventListener('click', async () => {
    if (!auth || !auth.user) {
      window.location.href = `/pages/login.html?redirect=${encodeURIComponent(window.location.pathname + window.location.search)}`;
      return;
    }
    const quantity = Math.max(1, Number(qtyInput.value || 1));
    addToCartBtn.disabled = true;
    try {
      const res = await apiFetch('/cart/items', {
        method: 'POST',
        body: { medicineId, quantity },
      });
      updateCartBadge(res.cartCount ?? res.cart_count ?? 0);
      showToast(res.message || t('cart.addedSuccess', null, 'Added to cart!'), 'success');
    } catch (err) {
      showToast(err.message || 'Could not add to cart', 'error');
    } finally {
      addToCartBtn.disabled = false;
    }
  });

  buyNowBtn.addEventListener('click', () => {
    const quantity = Math.max(1, Number(qtyInput.value || 1));
    if (!auth || !auth.user) {
      window.location.href = `/pages/login.html?redirect=${encodeURIComponent(`/pages/checkout.html?medicineId=${medicineId}&quantity=${quantity}`)}`;
      return;
    }
    window.location.href = `/pages/checkout.html?medicineId=${medicineId}&quantity=${quantity}`;
  });

  window.addEventListener('medihome:langchange', () => {
    if (loadFailed) {
      document.getElementById('medName').textContent = t('details.notFound', null, 'Medicine not found');
      return;
    }
    renderDetails(lastData);
  });

  try {
    const data = await apiFetch(`/medicines/${medicineId}`);
    lastData = data;
    currentMedicine = data.medicine;
    recordRecentlyViewed(currentMedicine);
    renderDetails(data);
  } catch (err) {
    loadFailed = true;
    showToast(err.message || t('details.notFound', null, 'Medicine not found'), 'error');
    document.getElementById('medName').textContent = t('details.notFound', null, 'Medicine not found');
  }
});
