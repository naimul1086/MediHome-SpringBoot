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
    formatDate,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);

  await initCommonLayout();
  const auth = await requireAuth();
  if (!auth) return;

  let dashboardData = null;
  let selectedRxFile = null;
  let lastTrackedOrderId = null;

  // Tab switching
  const menuItems = document.querySelectorAll('.sidebar-menu .menu-item');
  const tabContents = document.querySelectorAll('.tab-content');

  function activateTab(tabName) {
    menuItems.forEach((m) => m.classList.toggle('active', m.dataset.tab === tabName));
    tabContents.forEach((el) => el.classList.toggle('active', el.id === tabName));
  }

  menuItems.forEach((item) => {
    item.addEventListener('click', () => {
      activateTab(item.dataset.tab);
    });
  });

  if (window.location.hash) {
    const hashTab = window.location.hash.replace('#', '');
    if (document.getElementById(hashTab)) {
      activateTab(hashTab);
    }
  }

  document.getElementById('viewAllOrdersBtn')?.addEventListener('click', () => activateTab('orders'));
  document.querySelector('[data-action="upload-rx"]')?.addEventListener('click', () => activateTab('prescription'));

  // Reorder helper
  async function handleReorder(orderId) {
    try {
      const path = orderId ? `/dashboard/reorder/${orderId}` : '/dashboard/reorder/latest';
      const res = await apiFetch(path, { method: 'POST' });
      if (res.medicineId) {
        window.location.href = `/pages/checkout.html?medicineId=${res.medicineId}&quantity=${res.quantity || 1}`;
      } else {
        showToast(res.message || 'Medicine not available for reorder', 'warning');
      }
    } catch (err) {
      showToast(err.message || 'Unable to reorder', 'error');
    }
  }

  document.getElementById('reorderLatestBtn')?.addEventListener('click', () => handleReorder(null));

  function renderTrackingResult(idNum) {
    if (!idNum) return;
    const trackingResult = document.getElementById('trackingResult');
    if (!trackingResult) return;
    const found = (dashboardData?.allOrders || []).find((o) => Number(o.id) === idNum);
    if (!found) {
      trackingResult.innerHTML = `<p class="tracking-error">${escapeHtml(t('dashboard.trackNotFound', { id: idNum }, `Order #ORD-${idNum} was not found in your account.`))}</p>`;
      trackingResult.classList.add('active');
      return;
    }
    const status = found.status || 'Pending';
    trackingResult.innerHTML = `
      <div class="glass-subcard">
        <h3 style="margin-bottom:10px;">#ORD-${found.id}</h3>
        <p><strong>${escapeHtml(t('dashboard.trackProduct', null, 'Product:'))}</strong> ${escapeHtml(found.product)} (&times; ${escapeHtml(formatNumber(found.quantity))})</p>
        <p><strong>${escapeHtml(t('dashboard.trackTotal', null, 'Total:'))}</strong> ${escapeHtml(formatCurrency(found.price))}</p>
        <p><strong>${escapeHtml(t('dashboard.trackCurrentStatus', null, 'Current Status:'))}</strong> <span class="order-status status-${escapeHtml(status.toLowerCase())}">${escapeHtml(trStatus(status))}</span></p>
        <p><strong>${escapeHtml(t('dashboard.trackEstDelivery', null, 'Estimated Delivery:'))}</strong> ${escapeHtml(found.estimatedDelivery || t('common.defaultEstDelivery', null, '2-3 business days'))}</p>
        <p><strong>${escapeHtml(t('dashboard.trackAddress', null, 'Delivery Address:'))}</strong> ${escapeHtml(found.address)}</p>
      </div>
    `;
    trackingResult.classList.add('active');
  }

  function renderDashboard(data, populateForms = true) {
    if (!data) return;
    const user = data.user || auth.user;
    updateCartBadge(data.cartCount ?? 0);

    const customerFallback = t('common.customerFallback', null, 'Customer');
    document.getElementById('sidebarUserName').textContent = user.name || customerFallback;
    document.getElementById('sidebarUserEmail').textContent = user.email || '';
    document.getElementById('welcomeTitle').textContent = t(
      'dashboard.welcomeTitle',
      { name: user.name || customerFallback },
      `Welcome back, ${user.name || customerFallback}!`
    );

    const avatar = document.getElementById('sidebarAvatar');
    avatar.src = resolveImage(user.image, 'defaultUser.png');
    avatar.onerror = () => {
      avatar.src = '/assets/images/defaultUser.png';
    };

    document.getElementById('dashTotalOrders').textContent = formatNumber(data.totalOrders ?? 0);
    document.getElementById('dashTotalRx').textContent = formatNumber((data.prescriptions || []).length);
    document.getElementById('dashWishlistCount').textContent = formatNumber(data.wishlistCount ?? 0);
    document.getElementById('dashTotalSpent').textContent = formatCurrency(data.totalSpent ?? 0);

    if (populateForms) {
      document.getElementById('profileName').value = user.name || '';
      document.getElementById('profileEmail').value = user.email || '';
      document.getElementById('profilePhone').value = user.phone || '';
      document.getElementById('profileAddress').value = user.address || '';

      document.getElementById('patientName').value = user.name || '';
      document.getElementById('patientPhone').value = user.phone || '';
      document.getElementById('patientEmail').value = user.email || '';
      document.getElementById('patientAddress').value = user.address || '';
    }

    if (selectedRxFile) {
      document.getElementById('selectedRxFileName').textContent = t(
        'dashboard.selectedFile',
        { name: selectedRxFile.name },
        `Selected file: ${selectedRxFile.name}`
      );
    }

    // Saved address card
    document.getElementById('savedAddressCard').innerHTML = `
      <h3 style="margin-bottom:8px;">${escapeHtml(user.name || customerFallback)}</h3>
      <p><strong>${escapeHtml(t('dashboard.address', null, 'Address'))}:</strong> ${escapeHtml(user.address || t('dashboard.noAddressSaved', null, 'No address saved yet'))}</p>
      <p><strong>${escapeHtml(t('dashboard.phone', null, 'Phone'))}:</strong> ${escapeHtml(user.phone || t('dashboard.noPhoneSaved', null, 'No phone saved'))}</p>
      <p><strong>${escapeHtml(t('dashboard.email', null, 'Email'))}:</strong> ${escapeHtml(user.email)}</p>
      <button type="button" class="btn btn-primary" style="margin-top:12px;" id="editAddressTrigger">${escapeHtml(t('dashboard.editAddress', null, 'Edit Address'))}</button>
    `;
    document.getElementById('editAddressTrigger')?.addEventListener('click', () => {
      document.getElementById('updateProfileModal').classList.add('active');
    });

    // Recent orders
    const recentBody = document.getElementById('recentOrdersBody');
    const recent = data.recentOrders || [];
    recentBody.innerHTML = recent.length === 0
      ? `<tr><td colspan="5">${escapeHtml(t('dashboard.noOrdersYet', null, 'No orders placed yet.'))}</td></tr>`
      : recent.map((o) => `
        <tr>
          <td class="order-id">#ORD-${o.id}</td>
          <td>${escapeHtml(formatDate(o.createdAt))}</td>
          <td>${escapeHtml(formatCurrency(o.price))}</td>
          <td><span class="order-status status-${escapeHtml((o.status || 'pending').toLowerCase())}">${escapeHtml(trStatus(o.status || 'Pending'))}</span></td>
          <td>
            <div class="order-actions">
              <a href="/pages/invoice.html?orderIds=${o.id}" class="order-btn">${escapeHtml(t('common.view', null, 'View'))}</a>
              <button type="button" class="order-btn reorder-btn" data-order-id="${o.id}">${escapeHtml(t('dashboard.reorder', null, 'Reorder'))}</button>
            </div>
          </td>
        </tr>
      `).join('');

    // All orders
    const allOrdersBody = document.getElementById('allOrdersBody');
    const allOrders = data.allOrders || [];
    allOrdersBody.innerHTML = allOrders.length === 0
      ? `<tr><td colspan="6">${escapeHtml(t('dashboard.noOrdersFound', null, 'No orders found.'))}</td></tr>`
      : allOrders.map((o) => `
        <tr>
          <td class="order-id">#ORD-${o.id}</td>
          <td>${escapeHtml(formatDate(o.createdAt))}</td>
          <td>${escapeHtml(o.product)} &times; ${escapeHtml(formatNumber(o.quantity))}</td>
          <td>${escapeHtml(formatCurrency(o.price))}</td>
          <td><span class="order-status status-${escapeHtml((o.status || 'pending').toLowerCase())}">${escapeHtml(trStatus(o.status || 'Pending'))}</span></td>
          <td>
            <div class="order-actions">
              <a href="/pages/invoice.html?orderIds=${o.id}" class="order-btn">${escapeHtml(t('dashboard.invoice', null, 'Invoice'))}</a>
              <button type="button" class="order-btn reorder-btn" data-order-id="${o.id}">${escapeHtml(t('dashboard.reorder', null, 'Reorder'))}</button>
            </div>
          </td>
        </tr>
      `).join('');

    // Invoices tab
    document.getElementById('invoicesTableBody').innerHTML = allOrders.length === 0
      ? `<tr><td colspan="5">${escapeHtml(t('dashboard.noInvoices', null, 'No invoices available yet.'))}</td></tr>`
      : allOrders.map((o) => `
        <tr>
          <td>#MH-${o.id}</td>
          <td>${escapeHtml(formatDate(o.createdAt))}</td>
          <td>${escapeHtml(o.product)}</td>
          <td>${escapeHtml(formatCurrency(o.price))}</td>
          <td><a href="/pages/invoice.html?orderIds=${o.id}" class="order-btn">${escapeHtml(t('dashboard.viewPrintInvoice', null, 'View / Print Invoice'))}</a></td>
        </tr>
      `).join('');

    document.querySelectorAll('.reorder-btn').forEach((btn) => {
      btn.addEventListener('click', () => handleReorder(btn.dataset.orderId));
    });

    // Prescriptions
    const rxList = data.prescriptions || [];
    const rxContainer = document.getElementById('uploadedFiles');
    rxContainer.innerHTML = rxList.length === 0
      ? `<p>${escapeHtml(t('dashboard.noRxYet', null, 'No prescriptions uploaded yet.'))}</p>`
      : rxList.map((rx) => {
        const isPdf = String(rx.imagePath || '').toLowerCase().endsWith('.pdf');
        const filename = String(rx.imagePath || '').split('/').pop() || 'prescription';
        return `
          <div class="file-item">
            <div class="file-info">
              <i class="fas fa-file-${isPdf ? 'pdf' : 'image'} file-icon"></i>
              <span class="file-name">${escapeHtml(rx.patientName)} — ${escapeHtml(filename)}</span>
            </div>
            <span class="file-status status-${escapeHtml((rx.status || 'pending').toLowerCase().replace(/\s+/g, '-'))}">${escapeHtml(trStatus(rx.status || 'Pending'))}</span>
            <div class="file-actions">
              ${rx.imagePath ? `<a href="${escapeHtml(rx.imagePath)}" target="_blank" rel="noopener noreferrer" class="file-btn" title="${escapeHtml(t('dashboard.viewFile', null, 'View File'))}"><i class="fas fa-eye"></i></a>` : ''}
              ${rx.status === 'Pending' ? `<button type="button" class="file-btn create-rx-order-btn" data-rx-id="${rx.id}">${escapeHtml(t('dashboard.createOrderBtn', null, 'Create Order'))}</button>` : ''}
            </div>
          </div>
        `;
      }).join('');

    rxContainer.querySelectorAll('.create-rx-order-btn').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const rx = rxList.find((item) => String(item.id) === String(btn.dataset.rxId));
        if (!rx) return;
        btn.disabled = true;
        try {
          const res = await apiFetch(`/prescriptions/${rx.id}/order`, {
            method: 'POST',
            body: {
              patientName: rx.patientName,
              patientPhone: rx.patientPhone || '',
              patientEmail: rx.patientEmail || '',
              patientAddress: rx.patientAddress || '',
              specialInstructions: rx.specialInstructions || '',
            },
          });
          showToast(res.message || t('messages.Order created from prescription!', null, 'Order created from prescription!'), 'success');
          await loadDashboard();
        } catch (err) {
          showToast(err.message || 'Could not create order from prescription', 'error');
          btn.disabled = false;
        }
      });
    });

    // Wishlist / Ordered medicines
    const meds = data.userMedicines || [];
    const wishlistGrid = document.getElementById('wishlistGrid');
    wishlistGrid.innerHTML = meds.length === 0
      ? `<p>${escapeHtml(t('dashboard.noWishlist', null, 'No medicines ordered yet.'))} <a href="/pages/medicines.html">${escapeHtml(t('dashboard.browseMedicines', null, 'Browse medicines'))}</a>.</p>`
      : meds.map((m) => `
        <div class="glass-subcard wishlist-card">
          <img src="${escapeHtml(resolveImage(m.image, 'defaultMed.png'))}" alt="${escapeHtml(m.name)}" onerror="this.src='/assets/images/defaultMed.png'">
          <h4>${escapeHtml(m.name)}</h4>
          <p class="wishlist-price">${escapeHtml(formatCurrency(m.price))}</p>
          <a href="/pages/view-details.html?id=${m.id}" class="order-btn">${escapeHtml(t('dashboard.viewMedicine', null, 'View Medicine'))}</a>
        </div>
      `).join('');

    if (lastTrackedOrderId) {
      renderTrackingResult(lastTrackedOrderId);
    }
  }

  // Load Dashboard
  async function loadDashboard() {
    try {
      const data = await apiFetch('/dashboard');
      dashboardData = data;
      renderDashboard(data, true);
    } catch (err) {
      showToast(err.message || 'Failed to load dashboard', 'error');
    }
  }

  window.addEventListener('medihome:langchange', () => {
    renderDashboard(dashboardData, false);
  });

  // Prescription upload inside Dashboard
  const uploadBtn = document.getElementById('uploadBtn');
  const fileInput = document.getElementById('fileInput');
  const uploadContainer = document.getElementById('uploadContainer');
  const rxForm = document.getElementById('prescriptionForm');

  function handleSelectedRx(file) {
    selectedRxFile = file;
    document.getElementById('selectedRxFileName').textContent = t(
      'dashboard.selectedFile',
      { name: file.name },
      `Selected file: ${file.name}`
    );
    rxForm.style.display = 'block';
  }

  uploadBtn?.addEventListener('click', () => fileInput.click());
  fileInput?.addEventListener('change', (e) => {
    if (e.target.files.length > 0) handleSelectedRx(e.target.files[0]);
  });
  uploadContainer?.addEventListener('dragover', (e) => {
    e.preventDefault();
    uploadContainer.classList.add('dragover');
  });
  uploadContainer?.addEventListener('dragleave', () => uploadContainer.classList.remove('dragover'));
  uploadContainer?.addEventListener('drop', (e) => {
    e.preventDefault();
    uploadContainer.classList.remove('dragover');
    if (e.dataTransfer.files.length > 0) handleSelectedRx(e.dataTransfer.files[0]);
  });
  document.getElementById('cancelPrescriptionBtn')?.addEventListener('click', () => {
    selectedRxFile = null;
    fileInput.value = '';
    rxForm.style.display = 'none';
  });

  rxForm?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!selectedRxFile) {
      showToast(t('dashboard.selectRxFirst', null, 'Please choose a prescription file first'), 'error');
      return;
    }
    const fd = new FormData();
    fd.append('patientName', document.getElementById('patientName').value.trim());
    const age = document.getElementById('patientAge').value.trim();
    if (age) fd.append('patientAge', age);
    fd.append('patientPhone', document.getElementById('patientPhone').value.trim());
    fd.append('patientEmail', document.getElementById('patientEmail').value.trim());
    fd.append('patientAddress', document.getElementById('patientAddress').value.trim());
    fd.append('specialInstructions', document.getElementById('specialInstructions').value.trim());
    fd.append('prescriptionFile', selectedRxFile);

    try {
      const res = await apiFetch('/prescriptions', { method: 'POST', body: fd });
      showToast(res.message || t('messages.Prescription uploaded!', null, 'Prescription uploaded!'), 'success');
      selectedRxFile = null;
      fileInput.value = '';
      rxForm.style.display = 'none';
      await loadDashboard();
    } catch (err) {
      showToast(err.message || 'Failed to upload prescription', 'error');
    }
  });

  // Order tracking lookup
  document.getElementById('trackingBtn')?.addEventListener('click', () => {
    const raw = document.getElementById('trackingInput').value.trim().toUpperCase().replace('ORD-', '').replace('#', '');
    const idNum = Number(raw);
    if (!idNum) {
      showToast(t('dashboard.trackInvalidId', null, 'Please enter a valid numeric Order ID'), 'warning');
      return;
    }
    lastTrackedOrderId = idNum;
    renderTrackingResult(idNum);
  });

  // Profile Modal
  const profileModal = document.getElementById('updateProfileModal');
  document.getElementById('updateProfileBtn')?.addEventListener('click', () => profileModal.classList.add('active'));
  document.getElementById('updateProfileModalClose')?.addEventListener('click', () => profileModal.classList.remove('active'));
  document.getElementById('cancelUpdateProfileBtn')?.addEventListener('click', () => profileModal.classList.remove('active'));

  document.getElementById('updateProfileForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const fd = new FormData();
    fd.append('profileName', document.getElementById('profileName').value.trim());
    fd.append('profileEmail', document.getElementById('profileEmail').value.trim());
    fd.append('profilePhone', document.getElementById('profilePhone').value.trim());
    fd.append('profileAddress', document.getElementById('profileAddress').value.trim());
    const imgFile = document.getElementById('profileImage').files[0];
    if (imgFile) fd.append('profileImage', imgFile);

    try {
      const res = await apiFetch('/dashboard/profile', { method: 'PUT', body: fd });
      showToast(res.message || t('messages.Profile updated!', null, 'Profile updated!'), 'success');
      profileModal.classList.remove('active');
      await initCommonLayout();
      await loadDashboard();
    } catch (err) {
      showToast(err.message || 'Failed to update profile', 'error');
    }
  });

  // Change Password
  document.getElementById('changePasswordForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const currentPassword = document.getElementById('currentPassword').value;
    const newPassword = document.getElementById('newPassword').value;
    const confirmPassword = document.getElementById('confirmPassword').value;

    if (newPassword !== confirmPassword) {
      showToast(t('messages.New passwords do not match!', null, 'New passwords do not match!'), 'error');
      return;
    }

    try {
      const res = await apiFetch('/dashboard/password', {
        method: 'PUT',
        body: { currentPassword, newPassword, confirmPassword },
      });
      showToast(res.message || t('messages.Password changed successfully!', null, 'Password changed successfully!'), 'success');
      e.target.reset();
    } catch (err) {
      showToast(err.message || 'Could not change password', 'error');
    }
  });

  await loadDashboard();
});
