document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    requireAuth,
    updateCartBadge,
    resolveImage,
    escapeHtml,
    formatNumber,
    formatCurrency,
    getRecentlyViewed,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));

  await initCommonLayout();
  const auth = await requireAuth();
  if (!auth) return;

  const container = document.getElementById('cartContentContainer');
  const recSection = document.getElementById('recommendationsSection');
  const recGrid = document.getElementById('recommendationGrid');
  const recentSection = document.getElementById('recentlyViewedSection');
  const recentGrid = document.getElementById('recentlyGrid');

  let lastCartData = null;

  function renderCart(data) {
    if (!data) return;
    lastCartData = data;
    updateCartBadge(data.cartCount ?? 0);
    const items = data.items || [];

    if (items.length === 0) {
      container.innerHTML = `
        <div class="empty-cart">
          <div class="empty-cart-icon"><i data-lucide="shopping-cart"></i></div>
          <h2>${escapeHtml(t('cart.emptyTitle', null, 'Your cart is empty'))}</h2>
          <p>${escapeHtml(t('cart.emptySubtitle', null, "Looks like you haven't added any items to your cart yet."))}</p>
          <a href="/pages/medicines.html" class="btn btn-primary">${escapeHtml(t('cart.shopNow', null, 'Shop Now'))}</a>
        </div>
      `;
    } else {
      const itemsHtml = items
        .map((item) => `
          <div class="cart-item" data-id="${item.cartId}">
            <div class="cart-item-image">
              <img src="${escapeHtml(resolveImage(item.image, 'defaultMed.png'))}" alt="${escapeHtml(item.name)}" onerror="this.src='/assets/images/defaultMed.png'">
            </div>
            <div class="cart-item-details">
              <h3 class="cart-item-name">${escapeHtml(item.name)}</h3>
              <div class="cart-item-price">${escapeHtml(formatCurrency(item.price))} &times; ${escapeHtml(formatNumber(item.quantity))} = <strong>${escapeHtml(formatCurrency(item.lineTotal))}</strong></div>
              <div class="cart-item-actions">
                <div class="quantity-control">
                  <button type="button" class="quantity-btn decrease-qty" data-cart-id="${item.cartId}">-</button>
                  <input type="text" class="quantity-input" value="${escapeHtml(formatNumber(item.quantity))}" readonly>
                  <button type="button" class="quantity-btn increase-qty" data-cart-id="${item.cartId}">+</button>
                </div>
                <div class="cart-item-buttons">
                  <button type="button" class="save-later">${escapeHtml(t('cart.saveForLater', null, 'Save for Later'))}</button>
                  <button type="button" class="remove-item" data-cart-id="${item.cartId}">${escapeHtml(t('cart.remove', null, 'Remove'))}</button>
                </div>
              </div>
            </div>
          </div>
        `)
        .join('');

      container.innerHTML = `
        <div class="cart-container">
          <div class="cart-items">
            <div class="cart-header">
              <h2 class="cart-title">${escapeHtml(t('cart.yourItems', { count: formatNumber(items.length) }, `Your Items (${items.length})`))}</h2>
              <button type="button" class="clear-cart" id="clearCartBtn">${escapeHtml(t('cart.clearCart', null, 'Clear Cart'))}</button>
            </div>
            ${itemsHtml}
            <div class="cart-summary-bar">
              <div class="cart-summary-metrics">
                <span><strong>${escapeHtml(t('cart.subtotal', null, 'Subtotal:'))}</strong> ${escapeHtml(formatCurrency(data.subtotal))}</span>
                <span><strong>${escapeHtml(t('cart.delivery', null, 'Delivery:'))}</strong> ${escapeHtml(formatCurrency(data.deliveryFee))}</span>
                <span><strong>${escapeHtml(t('cart.tax', null, 'Tax (10%):'))}</strong> ${escapeHtml(formatCurrency(data.tax))}</span>
                <span><strong>${escapeHtml(t('cart.total', null, 'Total:'))}</strong> <span class="cart-summary-total">${escapeHtml(formatCurrency(data.total))}</span></span>
              </div>
              <a href="/pages/checkout.html" class="btn btn-primary">
                <span>${escapeHtml(t('cart.proceedCheckout', null, 'Proceed to Checkout'))}</span>
                <i data-lucide="arrow-right"></i>
              </a>
            </div>
          </div>
        </div>
      `;

      document.getElementById('clearCartBtn')?.addEventListener('click', async () => {
        try {
          await apiFetch('/cart', { method: 'DELETE' });
          showToast(t('cart.clearedSuccess', null, 'Cart cleared successfully'), 'success');
          await loadCart();
        } catch (err) {
          showToast(err.message || 'Failed to clear cart', 'error');
        }
      });

      container.querySelectorAll('.increase-qty').forEach((btn) => {
        btn.addEventListener('click', async () => {
          try {
            const updated = await apiFetch(`/cart/items/${btn.dataset.cartId}`, {
              method: 'PUT',
              body: { action: 'increase' },
            });
            renderCart(updated);
          } catch (err) {
            showToast(err.message || 'Could not update quantity', 'error');
          }
        });
      });

      container.querySelectorAll('.decrease-qty').forEach((btn) => {
        btn.addEventListener('click', async () => {
          try {
            const updated = await apiFetch(`/cart/items/${btn.dataset.cartId}`, {
              method: 'PUT',
              body: { action: 'decrease' },
            });
            renderCart(updated);
          } catch (err) {
            showToast(err.message || 'Could not update quantity', 'error');
          }
        });
      });

      container.querySelectorAll('.remove-item').forEach((btn) => {
        btn.addEventListener('click', async () => {
          try {
            const updated = await apiFetch(`/cart/items/${btn.dataset.cartId}`, { method: 'DELETE' });
            showToast(t('cart.removedSuccess', null, 'Item removed from cart'), 'success');
            renderCart(updated);
          } catch (err) {
            showToast(err.message || 'Could not remove item', 'error');
          }
        });
      });

      container.querySelectorAll('.save-later').forEach((btn) => {
        btn.addEventListener('click', () => {
          showToast(t('cart.savedSuccess', null, 'Item saved for later'), 'success');
        });
      });
    }

    const recs = data.recommendations || [];
    if (recs.length > 0) {
      recSection.style.display = 'block';
      recGrid.innerHTML = recs
        .map((item) => `
          <div class="recommendation-card">
            <div class="recommendation-image">
              <img src="${escapeHtml(resolveImage(item.image, 'defaultMed.png'))}" alt="${escapeHtml(item.name)}" onerror="this.src='/assets/images/defaultMed.png'">
            </div>
            <div class="recommendation-info">
              <h3 class="recommendation-name">${escapeHtml(item.name)}</h3>
              <div class="recommendation-price">${escapeHtml(formatCurrency(item.price))}</div>
              <button type="button" class="add-to-cart-btn" data-id="${item.id}">${escapeHtml(t('cart.addToCart', null, 'Add to Cart'))}</button>
            </div>
          </div>
        `)
        .join('');
      recGrid.querySelectorAll('.add-to-cart-btn').forEach((btn) => {
        btn.addEventListener('click', async () => {
          try {
            await apiFetch('/cart/items', {
              method: 'POST',
              body: { medicineId: Number(btn.dataset.id), quantity: 1 },
            });
            showToast(t('cart.addedSuccess', null, 'Item added to cart!'), 'success');
            await loadCart();
          } catch (err) {
            showToast(err.message || 'Failed to add item', 'error');
          }
        });
      });
    } else {
      recSection.style.display = 'none';
    }

    const recent = (data.recentlyViewed && data.recentlyViewed.length > 0) ? data.recentlyViewed : getRecentlyViewed();
    if (recent.length > 0) {
      recentSection.style.display = 'block';
      recentGrid.innerHTML = recent
        .map((item) => `
          <a href="/pages/view-details.html?id=${item.id}" class="recently-card" style="text-decoration:none; color:inherit;">
            <div class="recently-image">
              <img src="${escapeHtml(resolveImage(item.image, 'defaultMed.png'))}" alt="${escapeHtml(item.name)}" onerror="this.src='/assets/images/defaultMed.png'">
            </div>
            <div class="recently-info">
              <h3 class="recently-name">${escapeHtml(item.name)}</h3>
              <div class="recently-price">${escapeHtml(formatCurrency(item.price))}</div>
            </div>
          </a>
        `)
        .join('');
    }
  }

  async function loadCart() {
    try {
      const data = await apiFetch('/cart');
      renderCart(data);
    } catch (err) {
      container.innerHTML = `<p style="text-align:center; color:#e53e3e;">${escapeHtml(err.message || 'Failed to load cart')}</p>`;
    }
  }

  window.addEventListener('medihome:langchange', () => {
    renderCart(lastCartData);
  });

  await loadCart();
});
