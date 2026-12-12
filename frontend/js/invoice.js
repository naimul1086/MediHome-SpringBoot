document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    requireAuth,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);
  const trPayment = (p) => (window.MediHomeI18n ? window.MediHomeI18n.translatePayment(p) : p);

  const auth = await requireAuth();
  if (!auth) return;

  const params = new URLSearchParams(window.location.search);
  const orderIds = params.get('orderIds');
  if (!orderIds) {
    window.location.href = '/pages/dashboard.html';
    return;
  }

  let invoiceData = null;

  function renderInvoice(data) {
    if (!data) return;
    const orders = data.orders || [];
    if (orders.length === 0) return;

    const first = orders[0];
    const created = first.createdAt ? new Date(first.createdAt) : new Date();
    const mmdd = `${String(created.getMonth() + 1).padStart(2, '0')}${String(created.getDate()).padStart(2, '0')}`;
    const lang = window.MediHomeI18n ? window.MediHomeI18n.getLang() : 'en';
    const locale = lang === 'bn' ? 'bn-BD' : 'en-US';

    document.getElementById('invNumber').textContent = `#MH-${created.getFullYear()}-${first.id}`;
    document.getElementById('invDate').textContent = formatDate(first.createdAt);
    document.getElementById('invTime').textContent = created.toLocaleTimeString(locale, { hour: '2-digit', minute: '2-digit' });

    const comp = data.companyInfo || {};
    document.getElementById('compAddress').textContent = comp.address || t('app.location', null, 'Dhaka, Bangladesh');
    document.getElementById('compPhone').textContent = comp.phone || '+880 1410485621';
    document.getElementById('compEmail').textContent = comp.email || 'info@medihome.com';
    document.getElementById('compLicense').textContent = comp.license || 'DL-12345-DHAKA';

    document.getElementById('custName').textContent = first.orderedBy || '-';
    document.getElementById('custPhone').textContent = first.phone || '-';
    document.getElementById('custEmail').textContent = first.email || '-';
    document.getElementById('custAddress').textContent = first.address || '-';

    document.getElementById('ordId').textContent = `ORD-${first.id}`;
    document.getElementById('ordPayment').textContent = first.paymentMethod ? trPayment(first.paymentMethod) : '-';
    document.getElementById('ordTrx').textContent = `TRX${first.id}${mmdd}`;
    document.getElementById('ordStatus').textContent = trStatus(first.status || 'Pending');

    document.getElementById('invSubtotal').textContent = formatCurrency(data.subtotal);
    document.getElementById('invDelivery').textContent = formatCurrency(data.deliveryFee);
    document.getElementById('invDiscount').textContent = formatCurrency(data.discount);
    document.getElementById('invTax').textContent = formatCurrency(data.taxAmount);
    document.getElementById('invTotal').textContent = formatCurrency(data.totalAmount);
    document.getElementById('invAmountWords').textContent = Number(data.totalAmount || 0) === 0
      ? t('invoice.zeroTaka', null, data.amountInWords || 'Zero Taka Only')
      : (data.amountInWords || '');

    document.getElementById('invNotes').textContent =
      first.specialInstruction || t('invoice.noInstructions', null, 'No special instructions provided.');
    document.getElementById('qrOrderId').textContent = `ORD-${first.id}`;
    document.getElementById('invEstDelivery').textContent =
      data.estimatedDelivery || first.estimatedDelivery || t('common.defaultEstDelivery', null, '2-3 business days');

    document.getElementById('invoiceProductsBody').innerHTML = orders
      .map((o) => `
        <tr>
          <td>
            <div class="product-info">
              <div class="product-icon"><i class="fas fa-tablets"></i></div>
              <div class="product-details">
                <h4>${escapeHtml(o.product)}</h4>
                <div class="product-sku">MED-${o.id}</div>
              </div>
            </div>
          </td>
          <td>MED-${o.id}</td>
          <td><span class="quantity-badge">${escapeHtml(formatNumber(o.quantity))}</span></td>
          <td class="price">${escapeHtml(formatCurrency(o.unitPrice))}</td>
          <td class="price">${escapeHtml(formatCurrency(o.price))}</td>
        </tr>
      `)
      .join('');

    document.getElementById('backConfirmationBtn').href = `/pages/order-confirmation.html?orderIds=${encodeURIComponent(orderIds)}`;
  }

  window.addEventListener('medihome:langchange', () => {
    renderInvoice(invoiceData);
  });

  try {
    invoiceData = await apiFetch(`/orders/invoice?orderIds=${encodeURIComponent(orderIds)}`);
    renderInvoice(invoiceData);
  } catch (err) {
    showToast(err.message || 'Could not load invoice', 'error');
  }

  document.getElementById('printBtn').addEventListener('click', () => window.print());

  document.getElementById('downloadBtn').addEventListener('click', () => {
    if (!invoiceData || !invoiceData.orders?.length) return;
    const first = invoiceData.orders[0];
    const lines = [
      t('invoice.textTitle', null, 'MEDIHOME OFFICIAL INVOICE'),
      '=========================',
      `${t('invoice.invoiceNum', null, 'Invoice #:')} #MH-${first.id}`,
      `${t('invoice.orderedBy', null, 'Ordered By')}: ${first.orderedBy} (${first.email}, ${first.phone})`,
      `${t('invoice.address', null, 'Address:')} ${first.address}`,
      `${t('invoice.payment', null, 'Payment:')} ${trPayment(first.paymentMethod)}`,
      '',
      `${t('confirmation.orderedItems', null, 'Items')}:`,
      ...invoiceData.orders.map((o) => ` - ${o.product} x ${formatNumber(o.quantity)} @ ${formatCurrency(o.unitPrice)} = ${formatCurrency(o.price)}`),
      '',
      `${t('invoice.subtotal', null, 'Subtotal:')} ${formatCurrency(invoiceData.subtotal)}`,
      `${t('invoice.delivery', null, 'Delivery:')} ${formatCurrency(invoiceData.deliveryFee)}`,
      `${t('invoice.discount', null, 'Discount:')} -${formatCurrency(invoiceData.discount)}`,
      `${t('invoice.vat', null, 'VAT (5%):')} ${formatCurrency(invoiceData.taxAmount)}`,
      `${t('invoice.total', null, 'Total:')} ${formatCurrency(invoiceData.totalAmount)}`,
      `${t('invoice.amountWords', null, 'Amount in Words:')} ${invoiceData.amountInWords}`,
    ].join('\n');

    const blob = new Blob([lines], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `invoice-MH-${first.id}.txt`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    showToast(t('invoice.downloadedToast', null, 'Invoice downloaded!'), 'success');
  });

  document.getElementById('emailBtn').addEventListener('click', () => {
    const recipient = invoiceData?.orders?.[0]?.email || auth.user?.email || 'your email';
    showToast(t('invoice.emailedToast', { email: recipient }, `Order invoice confirmation sent to ${recipient}`), 'success');
  });
});
