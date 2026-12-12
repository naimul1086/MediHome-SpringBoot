document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    requireAuth,
    escapeHtml,
    formatNumber,
    formatCurrency,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trDelivery = (d) => (window.MediHomeI18n ? window.MediHomeI18n.translateDelivery(d) : d);
  const trPayment = (p) => (window.MediHomeI18n ? window.MediHomeI18n.translatePayment(p) : p);

  await initCommonLayout();
  const auth = await requireAuth();
  if (!auth) return;

  const params = new URLSearchParams(window.location.search);
  const medicineId = params.get('medicineId');
  const quantity = params.get('quantity') || '1';

  const checkoutState = {
    source: 'cart',
    items: [],
    deliveryOptions: { standard: 70, express: 100, sameday: 150 },
    selectedDelivery: 'standard',
    selectedPayment: 'cod',
    settings: {},
    subtotal: 0,
    deliveryFee: 70,
    tax: 0,
    discount: 0,
    promoCodeId: null,
    promoCodeName: '',
  };

  function recomputeTotals() {
    checkoutState.deliveryFee = Number(checkoutState.deliveryOptions[checkoutState.selectedDelivery] ?? 70);
    checkoutState.tax = Number((checkoutState.subtotal * 0.05).toFixed(2));
    const total = Math.max(0, checkoutState.subtotal + checkoutState.deliveryFee + checkoutState.tax - checkoutState.discount);

    document.getElementById('order-subtotal').textContent = formatCurrency(checkoutState.subtotal);
    document.getElementById('order-delivery').textContent = formatCurrency(checkoutState.deliveryFee);
    document.getElementById('order-tax').textContent = formatCurrency(checkoutState.tax);
    document.getElementById('order-total').textContent = formatCurrency(total);

    const discountRow = document.getElementById('discountRow');
    if (checkoutState.discount > 0) {
      discountRow.style.display = 'flex';
      document.getElementById('appliedPromoLabel').textContent = checkoutState.promoCodeName;
      document.getElementById('order-discount-amount').textContent = `-${formatCurrency(checkoutState.discount)}`;
    } else {
      discountRow.style.display = 'none';
    }
  }

  function renderOrderItemsList() {
    const listEl = document.getElementById('orderItemsList');
    if (!listEl) return;
    listEl.innerHTML = checkoutState.items
      .map((item) => `
        <div class="order-item">
          <div class="order-item-name">${escapeHtml(item.name)} &times; ${escapeHtml(formatNumber(item.quantity))}</div>
          <div class="order-item-price">${escapeHtml(formatCurrency(Number(item.price) * Number(item.quantity)))}</div>
        </div>
      `)
      .join('');
  }

  function renderDeliveryOptions() {
    const container = document.getElementById('deliveryOptionsContainer');
    const entries = Object.entries(checkoutState.deliveryOptions || {});
    container.innerHTML = entries
      .map(([key, price]) => {
        const label = trDelivery(key);
        const selected = key === checkoutState.selectedDelivery;
        const priceText = Number(price) === 0 ? t('delivery.free', null, 'Free') : formatCurrency(price);
        return `
          <div class="delivery-option ${selected ? 'selected' : ''}" data-delivery="${escapeHtml(key)}">
            <input type="radio" name="deliveryOption" class="delivery-radio" value="${escapeHtml(key)}" ${selected ? 'checked' : ''}>
            <div class="delivery-info">
              <div class="delivery-name">${escapeHtml(label)}</div>
              <div class="delivery-price">${escapeHtml(priceText)}</div>
            </div>
          </div>
        `;
      })
      .join('');

    container.querySelectorAll('.delivery-option').forEach((opt) => {
      opt.addEventListener('click', () => {
        const key = opt.dataset.delivery;
        checkoutState.selectedDelivery = key;
        container.querySelectorAll('.delivery-option').forEach((o) => {
          o.classList.toggle('selected', o.dataset.delivery === key);
          const radio = o.querySelector('input[type="radio"]');
          if (radio) radio.checked = o.dataset.delivery === key;
        });
        recomputeTotals();
      });
    });
  }

  function renderPaymentOptions(settings = {}, preserveSelection = false) {
    const methods = [];
    if (settings.cod_enabled !== '0') methods.push({ id: 'cod', name: trPayment('cod'), icon: 'fa-money-bill-wave' });
    if (settings.bkash_enabled === '1') methods.push({ id: 'bkash', name: trPayment('bkash'), icon: 'fa-mobile-alt' });
    if (settings.nagad_enabled === '1') methods.push({ id: 'nagad', name: trPayment('nagad'), icon: 'fa-wallet' });
    if (settings.rocket_enabled === '1') methods.push({ id: 'rocket', name: trPayment('rocket'), icon: 'fa-credit-card' });
    if (methods.length === 0) {
      methods.push({ id: 'cod', name: trPayment('cod'), icon: 'fa-money-bill-wave' });
    }
    if (!preserveSelection || !methods.some((m) => m.id === checkoutState.selectedPayment)) {
      checkoutState.selectedPayment = methods[0].id;
    }

    const container = document.getElementById('paymentOptionsContainer');
    container.innerHTML = methods
      .map((m) => {
        const selected = m.id === checkoutState.selectedPayment;
        return `
          <div class="payment-option ${selected ? 'selected' : ''}" data-payment="${m.id}">
            <input type="radio" name="paymentMethod" class="payment-radio" value="${m.id}" ${selected ? 'checked' : ''}>
            <i class="fas ${m.icon} payment-icon"></i>
            <div class="payment-info"><div class="payment-name">${escapeHtml(m.name)}</div></div>
          </div>
        `;
      })
      .join('');

    container.querySelectorAll('.payment-option').forEach((opt) => {
      opt.addEventListener('click', () => {
        checkoutState.selectedPayment = opt.dataset.payment;
        container.querySelectorAll('.payment-option').forEach((o) => {
          o.classList.toggle('selected', o.dataset.payment === checkoutState.selectedPayment);
          const radio = o.querySelector('input[type="radio"]');
          if (radio) radio.checked = o.dataset.payment === checkoutState.selectedPayment;
        });
      });
    });
  }

  window.addEventListener('medihome:langchange', () => {
    if (checkoutState.items.length > 0) {
      renderOrderItemsList();
      renderDeliveryOptions();
      renderPaymentOptions(checkoutState.settings, true);
      recomputeTotals();
    }
  });

  try {
    const query = medicineId
      ? `?medicineId=${encodeURIComponent(medicineId)}&quantity=${encodeURIComponent(quantity)}`
      : '';
    const data = await apiFetch(`/checkout/preview${query}`);

    checkoutState.source = data.source || 'cart';
    checkoutState.items = data.items || [];
    checkoutState.deliveryOptions = data.deliveryOptions || { standard: 70, express: 100, sameday: 150 };
    checkoutState.selectedDelivery = Object.keys(checkoutState.deliveryOptions)[0] || 'standard';
    checkoutState.settings = data.settings || {};
    checkoutState.subtotal = Number(data.subtotal || 0);

    if (checkoutState.items.length === 0) {
      showToast(t('checkout.emptyRedirect', null, 'Your cart is empty! Add items before checkout.'), 'warning');
      setTimeout(() => {
        window.location.href = '/pages/cart.html';
      }, 900);
      return;
    }

    const user = data.user || auth.user;
    const parts = String(user.name || '').trim().split(/\s+/);
    document.getElementById('firstName').value = parts[0] || '';
    document.getElementById('lastName').value = parts.slice(1).join(' ') || 'Customer';
    document.getElementById('email').value = user.email || '';
    document.getElementById('phone').value = user.phone || '';
    document.getElementById('address').value = user.address || '';
    if ((user.address || '').toLowerCase().includes('dhaka')) {
      document.getElementById('city').value = 'Dhaka';
    }

    renderOrderItemsList();
    renderDeliveryOptions();
    renderPaymentOptions(checkoutState.settings);
    recomputeTotals();
  } catch (err) {
    showToast(err.message || 'Unable to load checkout', 'error');
    if (err.message && err.message.toLowerCase().includes('empty')) {
      setTimeout(() => {
        window.location.href = '/pages/cart.html';
      }, 900);
    }
    return;
  }

  // Promo validation
  const promoForm = document.getElementById('promoForm');
  promoForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const promoCode = document.getElementById('promoInput').value.trim();
    if (!promoCode) {
      showToast(t('checkout.enterPromo', null, 'Please enter a promo code'), 'warning');
      return;
    }
    try {
      const res = await apiFetch('/checkout/promo', {
        method: 'POST',
        body: {
          promoCode,
          subtotal: checkoutState.subtotal,
          deliveryFee: checkoutState.deliveryFee,
        },
      });
      if (res.valid) {
        checkoutState.promoCodeId = res.promoCodeId;
        checkoutState.promoCodeName = res.code;
        checkoutState.discount = Number(res.discountAmount || 0);
        showToast(res.message || t('messages.Promo code applied!', null, 'Promo code applied!'), 'success');
        recomputeTotals();
      } else {
        showToast(res.message || t('messages.Invalid promo code', null, 'Invalid promo code'), 'error');
      }
    } catch (err) {
      showToast(err.message || 'Could not apply promo code', 'error');
    }
  });

  // Order placement
  const checkoutForm = document.getElementById('checkoutForm');
  const placeOrderBtn = document.getElementById('placeOrderBtn');

  checkoutForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    placeOrderBtn.disabled = true;
    placeOrderBtn.textContent = t('checkout.placingOrder', null, 'Placing Order...');

    try {
      const payload = {
        firstName: document.getElementById('firstName').value.trim(),
        lastName: document.getElementById('lastName').value.trim(),
        email: document.getElementById('email').value.trim(),
        phone: document.getElementById('phone').value.trim(),
        address: document.getElementById('address').value.trim(),
        city: document.getElementById('city').value.trim(),
        postalCode: document.getElementById('postalCode').value.trim(),
        instructions: document.getElementById('instructions').value.trim(),
        paymentMethod: checkoutState.selectedPayment,
        deliveryOption: checkoutState.selectedDelivery,
        source: checkoutState.source,
        promoCodeId: checkoutState.promoCodeId,
        items: checkoutState.items.map((i) => ({
          id: i.id,
          name: i.name,
          price: i.price,
          quantity: i.quantity,
        })),
      };

      const res = await apiFetch('/orders', {
        method: 'POST',
        body: payload,
      });
      showToast(res.message || t('messages.Order placed successfully!', null, 'Order placed successfully!'), 'success');
      setTimeout(() => {
        window.location.href = `/pages/order-confirmation.html?orderIds=${encodeURIComponent(res.orderIdsParam)}`;
      }, 600);
    } catch (err) {
      showToast(err.message || 'Failed to place order', 'error');
      placeOrderBtn.disabled = false;
      placeOrderBtn.textContent = t('checkout.placeOrder', null, 'Place Order');
    }
  });
});
