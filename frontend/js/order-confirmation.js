document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    requireAuth,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trPayment = (p) => (window.MediHomeI18n ? window.MediHomeI18n.translatePayment(p) : p);

  await initCommonLayout();
  const auth = await requireAuth();
  if (!auth) return;

  const params = new URLSearchParams(window.location.search);
  const orderIds = params.get('orderIds');
  if (!orderIds) {
    window.location.href = '/pages/dashboard.html';
    return;
  }

  let confirmationData = null;

  function renderConfirmation(data) {
    if (!data) return;
    const orders = data.orders || [];
    if (orders.length === 0) {
      document.getElementById('orderDetailsBox').innerHTML = `<p>${escapeHtml(t('confirmation.noDetails', null, 'No order details found.'))}</p>`;
      return;
    }

    const first = orders[0];
    const idRows = orders
      .map((o) => `
        <div class="detail-row">
          <span class="detail-label">${escapeHtml(t('confirmation.orderId', null, 'Order ID:'))}</span>
          <span class="detail-value">ORD-${o.id}</span>
        </div>
      `)
      .join('');

    document.getElementById('orderDetailsBox').innerHTML = `
      <h3>${escapeHtml(t('confirmation.orderDetails', null, 'Order Details'))}</h3>
      ${idRows}
      <div class="detail-row">
        <span class="detail-label">${escapeHtml(t('confirmation.orderDate', null, 'Order Date:'))}</span>
        <span class="detail-value">${escapeHtml(formatDate(first.createdAt))}</span>
      </div>
      <div class="detail-row">
        <span class="detail-label">${escapeHtml(t('confirmation.totalAmount', null, 'Total Amount:'))}</span>
        <span class="detail-value">${escapeHtml(formatCurrency(data.totalAmount))}</span>
      </div>
      <div class="detail-row">
        <span class="detail-label">${escapeHtml(t('confirmation.paymentMethod', null, 'Payment Method:'))}</span>
        <span class="detail-value">${escapeHtml(trPayment(first.paymentMethod))}</span>
      </div>
      <div class="detail-row">
        <span class="detail-label">${escapeHtml(t('confirmation.estDelivery', null, 'Estimated Delivery:'))}</span>
        <span class="detail-value">${escapeHtml(first.estimatedDelivery || t('common.defaultEstDelivery', null, '2-3 business days'))}</span>
      </div>
      <div class="detail-row">
        <span class="detail-label">${escapeHtml(t('confirmation.deliveryAddress', null, 'Delivery Address:'))}</span>
        <span class="detail-value">${escapeHtml(first.address)}</span>
      </div>
    `;

    document.getElementById('orderedItemsBody').innerHTML = orders
      .map((o) => `
        <tr>
          <td>${escapeHtml(o.product)}</td>
          <td>${escapeHtml(formatNumber(o.quantity))}</td>
          <td>${escapeHtml(formatCurrency(o.unitPrice))}</td>
          <td>${escapeHtml(formatCurrency(o.price))}</td>
        </tr>
      `)
      .join('');

    const invoiceLink = document.getElementById('downloadInvoiceBtn');
    invoiceLink.href = `/pages/invoice.html?orderIds=${encodeURIComponent(data.orderIds || orderIds)}`;
  }

  window.addEventListener('medihome:langchange', () => {
    renderConfirmation(confirmationData);
  });

  try {
    confirmationData = await apiFetch(`/orders/confirmation?orderIds=${encodeURIComponent(orderIds)}`);
    renderConfirmation(confirmationData);
  } catch (err) {
    showToast(err.message || 'Could not load order confirmation', 'error');
  }
});
