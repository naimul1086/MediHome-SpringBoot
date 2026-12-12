document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    requireAuth,
    logout,
    resolveImage,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    showToast,
    downloadWithAuth,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);
  const trPayment = (p) => (window.MediHomeI18n ? window.MediHomeI18n.translatePayment(p) : p);
  const trCat = (c) => (window.MediHomeI18n ? window.MediHomeI18n.translateCategory(c) : c);
  const trRole = (r) => {
    const norm = String(r || '').toLowerCase();
    if (norm === 'admin') return t('admin.roleAdmin', null, 'Admin');
    if (norm === 'customer') return t('admin.roleCustomer', null, 'Customer');
    return r;
  };

  await initCommonLayout();
  const auth = await requireAuth('admin');
  if (!auth) return;

  const state = {
    usersPage: 1,
    medicinesPage: 1,
    ordersPage: 1,
    charts: {},
    lastDash: null,
    lastReports: null,
    lastUsersData: null,
    lastMedicinesData: null,
    lastOrdersData: null,
  };

  // Prefill admin profile avatar & modal
  const adminUser = auth.user;
  const topAvatar = document.getElementById('adminTopAvatar');
  if (topAvatar) {
    topAvatar.src = resolveImage(adminUser.image, 'admin.jpg');
    topAvatar.onerror = () => {
      topAvatar.src = '/assets/images/admin.jpg';
    };
  }
  document.getElementById('adminName').value = adminUser.name || '';
  document.getElementById('adminEmail').value = adminUser.email || '';
  document.getElementById('adminPhone').value = adminUser.phone || '';
  document.getElementById('adminBio').value = adminUser.bio || '';
  document.getElementById('adminProfileImagePreview').src = resolveImage(adminUser.image, 'admin.jpg');

  // Sidebar & Top bar toggles
  const sidebar = document.getElementById('sidebar');
  const mainContent = document.getElementById('mainContent');
  document.getElementById('toggleSidebar')?.addEventListener('click', () => {
    sidebar.classList.toggle('collapsed');
    mainContent.classList.toggle('expanded');
    if (window.innerWidth <= 992) sidebar.classList.toggle('mobile-open');
  });

  const notifIcon = document.getElementById('notificationIcon');
  const notifDrop = document.getElementById('notificationDropdown');
  notifIcon?.addEventListener('click', (e) => {
    e.stopPropagation();
    notifDrop.classList.toggle('active');
  });

  const adminProfile = document.getElementById('adminProfile');
  const adminDropdown = document.getElementById('adminDropdown');
  adminProfile?.addEventListener('click', (e) => {
    e.stopPropagation();
    adminDropdown.classList.toggle('active');
  });

  document.addEventListener('click', (e) => {
    if (notifDrop && !notifIcon.contains(e.target)) notifDrop.classList.remove('active');
    if (adminDropdown && !adminProfile.contains(e.target)) adminDropdown.classList.remove('active');
  });

  document.getElementById('logoutBtn')?.addEventListener('click', (e) => {
    e.preventDefault();
    logout();
  });

  // Live table search
  document.getElementById('adminSearchInput')?.addEventListener('input', (e) => {
    const q = e.target.value.trim().toLowerCase();
    const activeSection = document.querySelector('.dashboard-section.active');
    if (!activeSection) return;
    activeSection.querySelectorAll('tbody tr').forEach((tr) => {
      tr.style.display = tr.textContent.toLowerCase().includes(q) ? '' : 'none';
    });
  });

  // Section navigation
  const menuItems = document.querySelectorAll('.sidebar-menu .menu-item[data-section]');
  const sections = document.querySelectorAll('.dashboard-section');

  async function switchSection(sectionId) {
    menuItems.forEach((m) => m.classList.toggle('active', m.dataset.section === sectionId));
    sections.forEach((s) => s.classList.toggle('active', s.id === sectionId));
    if (window.innerWidth <= 992) sidebar.classList.remove('mobile-open');

    if (sectionId === 'dashboard') await loadDashboard();
    if (sectionId === 'users') await loadUsers(state.usersPage);
    if (sectionId === 'medicines') await loadMedicines(state.medicinesPage);
    if (sectionId === 'orders') await loadOrders(state.ordersPage);
    if (sectionId === 'reports') await loadReports();
    if (sectionId === 'settings') await loadSettings();
  }

  menuItems.forEach((item) => {
    item.addEventListener('click', (e) => {
      e.preventDefault();
      switchSection(item.dataset.section);
    });
  });

  function renderPagination(containerEl, currentPage, totalPages, onSelect) {
    if (!containerEl) return;
    let html = `<button type="button" ${currentPage <= 1 ? 'disabled' : ''} data-p="${currentPage - 1}"><i class="fas fa-chevron-left"></i></button>`;
    const start = Math.max(1, currentPage - 2);
    const end = Math.min(totalPages, currentPage + 2);
    for (let p = start; p <= end; p++) {
      html += `<button type="button" class="${p === currentPage ? 'active' : ''}" data-p="${p}">${escapeHtml(formatNumber(p))}</button>`;
    }
    html += `<button type="button" ${currentPage >= totalPages ? 'disabled' : ''} data-p="${currentPage + 1}"><i class="fas fa-chevron-right"></i></button>`;
    containerEl.innerHTML = html;
    containerEl.querySelectorAll('button[data-p]:not([disabled])').forEach((btn) => {
      btn.addEventListener('click', () => onSelect(Number(btn.dataset.p)));
    });
  }

  function openDetailModal(title, rows) {
    document.getElementById('detailViewTitle').textContent = title;
    document.getElementById('detailViewBody').innerHTML = rows
      .map(([k, v]) => `<div class="view-row"><div class="view-row-label">${escapeHtml(k)}:</div><div class="view-row-val">${escapeHtml(v ?? '-')}</div></div>`)
      .join('');
    document.getElementById('detailViewModal').classList.add('active');
  }
  document.getElementById('detailViewClose')?.addEventListener('click', () => document.getElementById('detailViewModal').classList.remove('active'));
  document.getElementById('detailViewOkBtn')?.addEventListener('click', () => document.getElementById('detailViewModal').classList.remove('active'));

  function getChartTheme() {
    const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
    const isBn = window.MediHomeI18n?.getLang() === 'bn';
    return {
      isDark,
      isBn,
      fontFamily: isBn ? "'Hind Siliguri', 'DM Sans', sans-serif" : "'DM Sans', sans-serif",
      accent: isDark ? '#8B5CF6' : '#7C3AED',
      accentFill: isDark ? 'rgba(139, 92, 246, 0.18)' : 'rgba(124, 58, 237, 0.14)',
      blue: isDark ? '#60A5FA' : '#3B82F6',
      emerald: isDark ? '#34D399' : '#10B981',
      textColor: isDark ? '#A1A1AA' : '#475569',
      gridColor: isDark ? 'rgba(255, 255, 255, 0.10)' : 'rgba(15, 23, 42, 0.08)',
    };
  }

  function getLocalizedMonthLabels() {
    const locale = window.MediHomeI18n?.getLang() === 'bn' ? 'bn-BD' : 'en-US';
    try {
      const fmt = new Intl.DateTimeFormat(locale, { month: 'short' });
      return Array.from({ length: 12 }, (_, idx) => fmt.format(new Date(2025, idx, 15)));
    } catch {
      return ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    }
  }

  function drawChart(canvasId, config) {
    const canvas = document.getElementById(canvasId);
    if (!canvas || typeof Chart === 'undefined') return;
    if (state.charts[canvasId]) {
      state.charts[canvasId].destroy();
    }
    const ct = getChartTheme();
    const opts = config.options || {};
    opts.plugins = opts.plugins || {};
    opts.plugins.legend = {
      ...(opts.plugins.legend || {}),
      labels: {
        color: ct.textColor,
        font: { family: ct.fontFamily, size: 12 },
      },
    };
    if (config.type !== 'doughnut' && config.type !== 'pie') {
      opts.scales = {
        x: {
          ticks: { color: ct.textColor, font: { family: ct.fontFamily } },
          grid: { color: ct.gridColor },
        },
        y: {
          ticks: { color: ct.textColor, font: { family: ct.fontFamily } },
          grid: { color: ct.gridColor },
        },
      };
    }
    config.options = opts;
    state.charts[canvasId] = new Chart(canvas.getContext('2d'), config);
  }

  function renderDashboardCharts(reports) {
    if (!reports) return;
    const ct = getChartTheme();
    const months = getLocalizedMonthLabels();
    const salesByMonth = new Array(12).fill(0);
    (reports.salesData || []).forEach((pt) => {
      if (pt.month >= 1 && pt.month <= 12) salesByMonth[pt.month - 1] = Number(pt.total || 0);
    });
    drawChart('salesChart', {
      type: 'line',
      data: {
        labels: months,
        datasets: [{
          label: t('admin.monthlySalesLabel', null, 'Monthly Sales (৳)'),
          data: salesByMonth,
          borderColor: ct.accent,
          backgroundColor: ct.accentFill,
          fill: true,
          tension: 0.35,
        }],
      },
      options: { responsive: true, maintainAspectRatio: false },
    });

    const statusCounts = reports.orderStatusCounts || {};
    drawChart('orderStatusChart', {
      type: 'doughnut',
      data: {
        labels: Object.keys(statusCounts).map((k) => trStatus(k)),
        datasets: [{
          data: Object.values(statusCounts),
          borderWidth: 0,
          backgroundColor: ['#f59e0b', ct.blue, ct.accent, ct.emerald, '#ef4444'],
        }],
      },
      options: { responsive: true, maintainAspectRatio: false },
    });
  }

  function renderReportCharts(reports) {
    if (!reports) return;
    const ct = getChartTheme();
    const months = [
      ...Array.from({ length: 11 }, (_, idx) => `-${formatNumber(11 - idx)}`),
      t('admin.thisMonth', null, 'This Month'),
    ];
    drawChart('userGrowthChart', {
      type: 'line',
      data: {
        labels: months,
        datasets: [{
          label: t('admin.newUsersDataset', null, 'New Users'),
          data: reports.userGrowthArray || [],
          borderColor: ct.blue,
          tension: 0.35,
        }],
      },
      options: { responsive: true, maintainAspectRatio: false },
    });
    drawChart('topSellingChart', {
      type: 'bar',
      data: {
        labels: reports.medicineNames || [],
        datasets: [{
          label: t('admin.unitsSoldDataset', null, 'Units Sold'),
          data: reports.medicineSales || [],
          backgroundColor: ct.accent,
          borderRadius: 6,
        }],
      },
      options: { responsive: true, maintainAspectRatio: false },
    });
  }

  function renderDashboardView(dash, reports) {
    if (!dash) return;
    document.getElementById('totalSales').textContent = formatCurrency(dash.totalSales);
    document.getElementById('totalUsers').textContent = formatNumber(dash.totalUsers ?? 0);
    document.getElementById('totalOrders').textContent = formatNumber(dash.totalOrders ?? 0);
    document.getElementById('totalMedicines').textContent = formatNumber(dash.totalMedicines ?? 0);

    const activity = dash.recentActivity || [];
    document.getElementById('activityBadge').textContent = formatNumber(activity.length);
    document.getElementById('recentActivityList').innerHTML = activity.length === 0
      ? `<div class="notification-item"><div class="notification-content"><p>${escapeHtml(t('admin.noActivity', null, 'No recent activity'))}</p></div></div>`
      : activity.map((a) => `
        <div class="notification-item">
          <div class="notification-icon ${escapeHtml(a.type)}"><i class="fas fa-${a.type === 'user' ? 'user' : 'shopping-cart'}"></i></div>
          <div class="notification-content">
            <h4>${escapeHtml(a.type === 'user' ? t('admin.newUserReg', null, 'New User Registration') : t('admin.newOrderRecv', null, 'New Order Received'))}</h4>
            <p>${escapeHtml(a.name)}</p>
          </div>
        </div>
      `).join('');

    const newOrdersList = document.getElementById('newOrdersList');
    const newOrders = dash.newOrders || [];
    newOrdersList.innerHTML = newOrders.length === 0
      ? `<p>${escapeHtml(t('admin.noPendingOrders', null, 'No pending orders at the moment.'))}</p>`
      : newOrders.map((o) => `
        <div class="order-item">
          <img src="/assets/images/defaultUser.png" alt="Customer" class="order-avatar">
          <div class="order-info">
            <h4>${escapeHtml(t('admin.orderItemSummary', { id: o.id, product: o.product }, `Order #${o.id} — ${o.product}`))}</h4>
            <p>${escapeHtml(t('admin.orderItemMeta', { customer: o.orderedBy, qty: formatNumber(o.quantity), total: formatCurrency(o.price) }, `Customer: ${o.orderedBy} | Items: ${o.quantity} | Total: ${formatCurrency(o.price)}`))}</p>
          </div>
          <div class="order-status status-${escapeHtml((o.status || 'pending').toLowerCase())}">${escapeHtml(trStatus(o.status || 'Pending'))}</div>
          <div class="order-actions">
            <button type="button" class="action-btn accept" title="${escapeHtml(t('admin.accept', null, 'Accept'))}" data-id="${o.id}" data-status="Processing"><i class="fas fa-check"></i></button>
            <button type="button" class="action-btn reject" title="${escapeHtml(t('admin.reject', null, 'Reject'))}" data-id="${o.id}" data-status="Cancelled"><i class="fas fa-times"></i></button>
            <button type="button" class="action-btn view" title="${escapeHtml(t('common.view', null, 'View'))}" data-id="${o.id}"><i class="fas fa-eye"></i></button>
          </div>
        </div>
      `).join('');

    newOrdersList.querySelectorAll('.action-btn.accept, .action-btn.reject').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          await apiFetch(`/admin/orders/${btn.dataset.id}/status`, {
            method: 'PATCH',
            body: { status: btn.dataset.status },
          });
          showToast(
            t('admin.orderStatusToast', { id: btn.dataset.id, status: trStatus(btn.dataset.status) }, `Order #${btn.dataset.id} updated to ${btn.dataset.status}`),
            'success'
          );
          await loadDashboard();
        } catch (err) {
          showToast(err.message || 'Status update failed', 'error');
        }
      });
    });

    newOrdersList.querySelectorAll('.action-btn.view').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          const o = await apiFetch(`/admin/orders/${btn.dataset.id}`);
          openDetailModal(`${t('admin.colOrderId', null, 'Order ID')} #${o.id}`, [
            [t('admin.colCustomer', null, 'Customer'), o.orderedBy],
            [t('admin.colEmail', null, 'Email'), o.email],
            [t('admin.colPhone', null, 'Phone'), o.phone],
            [t('admin.colAddress', null, 'Address'), o.address],
            [t('admin.colProduct', null, 'Product'), o.product],
            [t('admin.quantityLabel', null, 'Quantity'), formatNumber(o.quantity)],
            [t('admin.colTotal', null, 'Total'), formatCurrency(o.price)],
            [t('admin.colPayment', null, 'Payment'), trPayment(o.paymentMethod)],
            [t('admin.colStatus', null, 'Status'), trStatus(o.status)],
          ]);
        } catch (err) {
          showToast(err.message, 'error');
        }
      });
    });

    if (reports) renderDashboardCharts(reports);
  }

  // ---- Dashboard KPIs & Charts ----
  async function loadDashboard() {
    try {
      const [dash, reports] = await Promise.all([
        apiFetch('/admin/dashboard'),
        apiFetch('/admin/reports'),
      ]);
      state.lastDash = dash;
      state.lastReports = reports;
      renderDashboardView(dash, reports);
    } catch (err) {
      showToast(err.message || 'Could not load dashboard', 'error');
    }
  }

  document.getElementById('refreshOrders')?.addEventListener('click', loadDashboard);

  // ---- Users Management ----
  const userModal = document.getElementById('userModal');
  function renderUsersTable(data) {
    if (!data) return;
    const body = document.getElementById('usersTableBody');
    body.innerHTML = (data.items || []).length === 0
      ? `<tr><td colspan="7" style="text-align:center;">${escapeHtml(t('admin.noUsersFound', null, 'No users found'))}</td></tr>`
      : data.items.map((u) => `
        <tr>
          <td>
            <div class="user-info">
              <img src="${escapeHtml(resolveImage(u.image, 'defaultUser.png'))}" alt="${escapeHtml(u.name)}" class="user-avatar" onerror="this.src='/assets/images/defaultUser.png'">
              <div class="user-details"><h4>${escapeHtml(u.name)}</h4></div>
            </div>
          </td>
          <td>${escapeHtml(u.email)}</td>
          <td>${escapeHtml(u.phone || '-')}</td>
          <td>${escapeHtml(u.address || '-')}</td>
          <td>${escapeHtml(formatDate(u.createdAt))}</td>
          <td><span class="badge">${escapeHtml(trRole(u.role))}</span></td>
          <td>
            <div class="table-actions">
              <button type="button" class="table-action-btn view user-view" data-id="${u.id}"><i class="fas fa-eye"></i></button>
              <button type="button" class="table-action-btn edit user-edit" data-id="${u.id}"><i class="fas fa-edit"></i></button>
              <button type="button" class="table-action-btn delete user-delete" data-id="${u.id}"><i class="fas fa-trash"></i></button>
            </div>
          </td>
        </tr>
      `).join('');

    renderPagination(document.getElementById('usersPagination'), data.currentPage, data.totalPages, loadUsers);

    body.querySelectorAll('.user-view').forEach((btn) => btn.addEventListener('click', async () => {
      const u = await apiFetch(`/admin/users/${btn.dataset.id}`);
      openDetailModal(`${t('admin.colUser', null, 'User')}: ${u.name}`, [
        [t('admin.detailId', null, 'ID'), u.id],
        [t('admin.nameLabel', null, 'Name'), u.name],
        [t('admin.colEmail', null, 'Email'), u.email],
        [t('admin.colPhone', null, 'Phone'), u.phone],
        [t('admin.colAddress', null, 'Address'), u.address],
        [t('admin.colRole', null, 'Role'), trRole(u.role)],
        [t('admin.detailVerified', null, 'Verified'), u.verified ? t('common.yes', null, 'Yes') : t('common.no', null, 'No')],
      ]);
    }));

    body.querySelectorAll('.user-edit').forEach((btn) => btn.addEventListener('click', async () => {
      const u = await apiFetch(`/admin/users/${btn.dataset.id}`);
      document.getElementById('userModalTitle').textContent = t('admin.editUserTitle', null, 'Edit User');
      document.getElementById('editUserId').value = String(u.id);
      document.getElementById('userName').value = u.name || '';
      document.getElementById('userEmail').value = u.email || '';
      document.getElementById('userPhone').value = u.phone || '';
      document.getElementById('userAddress').value = u.address || '';
      document.getElementById('userRole').value = u.role || 'customer';
      document.getElementById('userPasswordGroup').style.display = 'none';
      document.getElementById('userPassword').required = false;
      document.getElementById('userImagePreview').src = resolveImage(u.image, 'defaultUser.png');
      userModal.classList.add('active');
    }));

    body.querySelectorAll('.user-delete').forEach((btn) => btn.addEventListener('click', async () => {
      if (!window.confirm(t('admin.confirmDeleteUser', null, 'Delete this user?'))) return;
      try {
        await apiFetch(`/admin/users/${btn.dataset.id}`, { method: 'DELETE' });
        showToast(t('admin.userDeleted', null, 'User deleted!'), 'success');
        await loadUsers(state.usersPage);
      } catch (err) {
        showToast(err.message, 'error');
      }
    }));
  }

  async function loadUsers(page = 1) {
    state.usersPage = page;
    try {
      const data = await apiFetch(`/admin/users?page=${page}&size=10`);
      state.lastUsersData = data;
      renderUsersTable(data);
    } catch (err) {
      showToast(err.message, 'error');
    }
  }

  document.getElementById('addUserBtn')?.addEventListener('click', () => {
    document.getElementById('userModalTitle').textContent = t('admin.addUserTitle', null, 'Add User');
    document.getElementById('userForm').reset();
    document.getElementById('editUserId').value = '';
    document.getElementById('userPasswordGroup').style.display = 'block';
    document.getElementById('userPassword').required = true;
    document.getElementById('userImagePreview').src = '/assets/images/defaultUser.png';
    userModal.classList.add('active');
  });
  document.getElementById('userModalClose')?.addEventListener('click', () => userModal.classList.remove('active'));
  document.getElementById('userModalCancel')?.addEventListener('click', () => userModal.classList.remove('active'));

  document.getElementById('userForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const editId = document.getElementById('editUserId').value;
    const fd = new FormData();
    fd.append('userName', document.getElementById('userName').value.trim());
    fd.append('userEmail', document.getElementById('userEmail').value.trim());
    fd.append('userPhone', document.getElementById('userPhone').value.trim());
    fd.append('userAddress', document.getElementById('userAddress').value.trim());
    fd.append('userRole', document.getElementById('userRole').value);
    if (!editId) fd.append('userPassword', document.getElementById('userPassword').value);
    const img = document.getElementById('userImage').files[0];
    if (img) fd.append('userImage', img);

    try {
      await apiFetch(editId ? `/admin/users/${editId}` : '/admin/users', {
        method: editId ? 'PUT' : 'POST',
        body: fd,
      });
      userModal.classList.remove('active');
      showToast(editId ? t('admin.userUpdated', null, 'User updated!') : t('admin.userAdded', null, 'User added!'), 'success');
      await loadUsers(state.usersPage);
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  // ---- Medicines Management ----
  const medModal = document.getElementById('medicineModal');
  function renderMedicinesTable(data) {
    if (!data) return;
    const body = document.getElementById('medicinesTableBody');
    body.innerHTML = (data.items || []).length === 0
      ? `<tr><td colspan="7" style="text-align:center;">${escapeHtml(t('admin.noMedicinesFound', null, 'No medicines found'))}</td></tr>`
      : data.items.map((m) => `
        <tr>
          <td>
            <div class="medicine-info">
              <img src="${escapeHtml(resolveImage(m.image, 'defaultMed.png'))}" alt="${escapeHtml(m.name)}" class="medicine-image" onerror="this.src='/assets/images/defaultMed.png'">
              <div class="medicine-details"><h4>${escapeHtml(m.name)}</h4><p>${escapeHtml(trCat(m.category))}</p></div>
            </div>
          </td>
          <td>${escapeHtml(formatCurrency(m.price))}</td>
          <td><span class="stock-badge ${m.stockQuantity < 10 ? 'stock-low' : m.stockQuantity < 30 ? 'stock-medium' : 'stock-high'}">${escapeHtml(formatNumber(m.stockQuantity))}</span></td>
          <td>${escapeHtml(formatNumber(m.soldQuantity ?? 0))}</td>
          <td>${escapeHtml(formatNumber(m.ratings || 0, 1))}</td>
          <td>${escapeHtml(trCat(m.category))}</td>
          <td>
            <div class="table-actions">
              <button type="button" class="table-action-btn view med-view" data-id="${m.id}"><i class="fas fa-eye"></i></button>
              <button type="button" class="table-action-btn edit med-edit" data-id="${m.id}"><i class="fas fa-edit"></i></button>
              <button type="button" class="table-action-btn delete med-delete" data-id="${m.id}"><i class="fas fa-trash"></i></button>
            </div>
          </td>
        </tr>
      `).join('');

    renderPagination(document.getElementById('medicinesPagination'), data.currentPage, data.totalPages, loadMedicines);

    body.querySelectorAll('.med-view').forEach((btn) => btn.addEventListener('click', async () => {
      const m = await apiFetch(`/admin/medicines/${btn.dataset.id}`);
      openDetailModal(`${t('admin.colMedicine', null, 'Medicine')}: ${m.name}`, [
        [t('admin.detailId', null, 'ID'), m.id],
        [t('admin.nameLabel', null, 'Name'), m.name],
        [t('admin.colPrice', null, 'Price'), formatCurrency(m.price)],
        [t('admin.colStock', null, 'Stock'), formatNumber(m.stockQuantity)],
        [t('admin.colSold', null, 'Sold'), formatNumber(m.soldQuantity)],
        [t('admin.colRating', null, 'Rating'), formatNumber(m.ratings || 0, 1)],
        [t('admin.colCategory', null, 'Category'), trCat(m.category)],
        [t('admin.detailsLabel', null, 'Details'), m.details],
      ]);
    }));

    body.querySelectorAll('.med-edit').forEach((btn) => btn.addEventListener('click', async () => {
      const m = await apiFetch(`/admin/medicines/${btn.dataset.id}`);
      document.getElementById('medicineModalTitle').textContent = t('admin.editMedicineTitle', null, 'Edit Medicine');
      document.getElementById('editMedicineId').value = String(m.id);
      document.getElementById('medicineName').value = m.name || '';
      document.getElementById('medicinePrice').value = m.price ?? 0;
      document.getElementById('medicineStock').value = m.stockQuantity ?? 0;
      document.getElementById('medicineRating').value = m.ratings ?? 0;
      document.getElementById('medicineCategory').value = m.category || 'General';
      document.getElementById('medicineDetails').value = m.details || '';
      document.getElementById('medicineImagePreview').src = resolveImage(m.image, 'defaultMed.png');
      medModal.classList.add('active');
    }));

    body.querySelectorAll('.med-delete').forEach((btn) => btn.addEventListener('click', async () => {
      if (!window.confirm(t('admin.confirmDeleteMedicine', null, 'Delete this medicine?'))) return;
      try {
        await apiFetch(`/admin/medicines/${btn.dataset.id}`, { method: 'DELETE' });
        showToast(t('admin.medicineDeleted', null, 'Medicine deleted!'), 'success');
        await loadMedicines(state.medicinesPage);
      } catch (err) {
        showToast(err.message, 'error');
      }
    }));
  }

  async function loadMedicines(page = 1) {
    state.medicinesPage = page;
    try {
      const data = await apiFetch(`/admin/medicines?page=${page}&size=10`);
      state.lastMedicinesData = data;
      renderMedicinesTable(data);
    } catch (err) {
      showToast(err.message, 'error');
    }
  }

  document.getElementById('addMedicineBtn')?.addEventListener('click', () => {
    document.getElementById('medicineModalTitle').textContent = t('admin.addMedicineTitle', null, 'Add Medicine');
    document.getElementById('medicineForm').reset();
    document.getElementById('editMedicineId').value = '';
    document.getElementById('medicineImagePreview').src = '/assets/images/defaultMed.png';
    medModal.classList.add('active');
  });
  document.getElementById('medicineModalClose')?.addEventListener('click', () => medModal.classList.remove('active'));
  document.getElementById('medicineModalCancel')?.addEventListener('click', () => medModal.classList.remove('active'));

  document.getElementById('medicineForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const editId = document.getElementById('editMedicineId').value;
    const fd = new FormData();
    fd.append('medicineName', document.getElementById('medicineName').value.trim());
    fd.append('medicinePrice', document.getElementById('medicinePrice').value);
    fd.append('medicineStock', document.getElementById('medicineStock').value);
    fd.append('medicineRating', document.getElementById('medicineRating').value);
    fd.append('medicineCategory', document.getElementById('medicineCategory').value);
    fd.append('medicineDetails', document.getElementById('medicineDetails').value.trim());
    const img = document.getElementById('medicineImage').files[0];
    if (img) fd.append('medicineImage', img);

    try {
      await apiFetch(editId ? `/admin/medicines/${editId}` : '/admin/medicines', {
        method: editId ? 'PUT' : 'POST',
        body: fd,
      });
      medModal.classList.remove('active');
      showToast(editId ? t('admin.medicineUpdated', null, 'Medicine updated!') : t('admin.medicineAdded', null, 'Medicine added!'), 'success');
      await loadMedicines(state.medicinesPage);
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  // ---- Orders Management ----
  const orderModal = document.getElementById('orderModal');
  function renderOrdersTable(data) {
    if (!data) return;
    const body = document.getElementById('ordersTableBody');
    body.innerHTML = (data.items || []).length === 0
      ? `<tr><td colspan="8" style="text-align:center;">${escapeHtml(t('admin.noOrdersFound', null, 'No orders found'))}</td></tr>`
      : data.items.map((o) => `
        <tr>
          <td>#ORD-${o.id}</td>
          <td>${escapeHtml(o.orderedBy)}</td>
          <td>${escapeHtml(o.product)}</td>
          <td>${escapeHtml(formatNumber(o.quantity))}</td>
          <td>${escapeHtml(formatCurrency(o.price))}</td>
          <td>${escapeHtml(o.paymentMethod ? trPayment(o.paymentMethod) : '-')}</td>
          <td>
            <select class="form-control quick-order-status" data-id="${o.id}">
              ${['Pending', 'Processing', 'Shipped', 'Delivered', 'Cancelled'].map((s) => `<option value="${s}" ${s === o.status ? 'selected' : ''}>${escapeHtml(trStatus(s))}</option>`).join('')}
            </select>
          </td>
          <td>
            <div class="table-actions">
              <button type="button" class="table-action-btn view ord-view" data-id="${o.id}"><i class="fas fa-eye"></i></button>
              <button type="button" class="table-action-btn edit ord-edit" data-id="${o.id}"><i class="fas fa-edit"></i></button>
              <button type="button" class="table-action-btn delete ord-delete" data-id="${o.id}"><i class="fas fa-trash"></i></button>
            </div>
          </td>
        </tr>
      `).join('');

    renderPagination(document.getElementById('ordersPagination'), data.currentPage, data.totalPages, loadOrders);

    body.querySelectorAll('.quick-order-status').forEach((sel) => {
      sel.addEventListener('change', async () => {
        try {
          await apiFetch(`/admin/orders/${sel.dataset.id}/status`, {
            method: 'PATCH',
            body: { status: sel.value },
          });
          showToast(
            t('admin.orderStatusToast', { id: sel.dataset.id, status: trStatus(sel.value) }, `Order #${sel.dataset.id} updated to ${sel.value}`),
            'success'
          );
        } catch (err) {
          showToast(err.message, 'error');
        }
      });
    });

    body.querySelectorAll('.ord-view').forEach((btn) => btn.addEventListener('click', async () => {
      const o = await apiFetch(`/admin/orders/${btn.dataset.id}`);
      openDetailModal(`${t('admin.colOrderId', null, 'Order ID')} #ORD-${o.id}`, [
        [t('admin.colCustomer', null, 'Customer'), o.orderedBy],
        [t('admin.colEmail', null, 'Email'), o.email],
        [t('admin.colPhone', null, 'Phone'), o.phone],
        [t('admin.colProduct', null, 'Product'), o.product],
        [t('admin.colQty', null, 'Qty'), formatNumber(o.quantity)],
        [t('admin.colTotal', null, 'Total'), formatCurrency(o.price)],
        [t('admin.colPayment', null, 'Payment'), trPayment(o.paymentMethod)],
        [t('admin.colStatus', null, 'Status'), trStatus(o.status)],
        [t('admin.colAddress', null, 'Address'), o.address],
        [t('admin.instructionsLabel', null, 'Special Instructions'), o.specialInstruction],
      ]);
    }));

    body.querySelectorAll('.ord-edit').forEach((btn) => btn.addEventListener('click', async () => {
      const o = await apiFetch(`/admin/orders/${btn.dataset.id}`);
      document.getElementById('orderModalTitle').textContent = t('admin.editOrderTitle', null, 'Edit Order');
      document.getElementById('editOrderId').value = String(o.id);
      document.getElementById('orderCustomer').value = o.orderedBy || '';
      document.getElementById('orderEmail').value = o.email || '';
      document.getElementById('orderPhone').value = o.phone || '';
      document.getElementById('orderProduct').value = o.product || '';
      document.getElementById('orderQuantity').value = o.quantity ?? 1;
      document.getElementById('orderPrice').value = o.price ?? 0;
      document.getElementById('orderPayment').value = o.paymentMethod || 'cod';
      document.getElementById('orderStatus').value = o.status || 'Pending';
      document.getElementById('orderAddress').value = o.address || '';
      document.getElementById('orderInstructions').value = o.specialInstruction || '';
      orderModal.classList.add('active');
    }));

    body.querySelectorAll('.ord-delete').forEach((btn) => btn.addEventListener('click', async () => {
      if (!window.confirm(t('admin.confirmDeleteOrder', null, 'Delete this order?'))) return;
      try {
        await apiFetch(`/admin/orders/${btn.dataset.id}`, { method: 'DELETE' });
        showToast(t('admin.orderDeleted', null, 'Order deleted!'), 'success');
        await loadOrders(state.ordersPage);
      } catch (err) {
        showToast(err.message, 'error');
      }
    }));
  }

  async function loadOrders(page = 1) {
    state.ordersPage = page;
    try {
      const data = await apiFetch(`/admin/orders?page=${page}&size=10`);
      state.lastOrdersData = data;
      renderOrdersTable(data);
    } catch (err) {
      showToast(err.message, 'error');
    }
  }

  document.getElementById('addOrderBtn')?.addEventListener('click', () => {
    document.getElementById('orderModalTitle').textContent = t('admin.addOrderTitle', null, 'Add Order');
    document.getElementById('orderForm').reset();
    document.getElementById('editOrderId').value = '';
    orderModal.classList.add('active');
  });
  document.getElementById('orderModalClose')?.addEventListener('click', () => orderModal.classList.remove('active'));
  document.getElementById('orderModalCancel')?.addEventListener('click', () => orderModal.classList.remove('active'));

  document.getElementById('orderForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const editId = document.getElementById('editOrderId').value;
    const payload = {
      orderCustomer: document.getElementById('orderCustomer').value.trim(),
      orderEmail: document.getElementById('orderEmail').value.trim(),
      orderPhone: document.getElementById('orderPhone').value.trim(),
      orderProduct: document.getElementById('orderProduct').value.trim(),
      orderQuantity: Number(document.getElementById('orderQuantity').value),
      orderPrice: Number(document.getElementById('orderPrice').value),
      orderPayment: document.getElementById('orderPayment').value,
      orderStatus: document.getElementById('orderStatus').value,
      orderAddress: document.getElementById('orderAddress').value.trim(),
      orderInstructions: document.getElementById('orderInstructions').value.trim(),
    };
    try {
      await apiFetch(editId ? `/admin/orders/${editId}` : '/admin/orders', {
        method: editId ? 'PUT' : 'POST',
        body: payload,
      });
      orderModal.classList.remove('active');
      showToast(editId ? t('admin.orderUpdated', null, 'Order updated!') : t('admin.orderCreated', null, 'Order created!'), 'success');
      await loadOrders(state.ordersPage);
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  // ---- Reports & CSV Exports ----
  async function loadReports() {
    try {
      const r = await apiFetch('/admin/reports');
      state.lastReports = r;
      renderReportCharts(r);
    } catch (err) {
      showToast(err.message, 'error');
    }
  }

  document.querySelectorAll('.export-report-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const type = btn.dataset.report;
      try {
        await downloadWithAuth(`/admin/export/${type}`, `${type}_report.csv`);
        showToast(t('admin.reportDownloaded', { type: type.toUpperCase() }, `${type.toUpperCase()} report downloaded!`), 'success');
      } catch (err) {
        showToast(err.message || 'Export failed', 'error');
      }
    });
  });

  // ---- Settings ----
  async function loadSettings() {
    try {
      const s = await apiFetch('/admin/settings');
      document.getElementById('siteName').value = s.site_name || 'MediHome';
      document.getElementById('siteEmail').value = s.site_email || '';
      document.getElementById('sitePhone').value = s.site_phone || '';
      document.getElementById('siteAddress').value = s.site_address || '';
      document.getElementById('bkashEnabled').checked = s.bkash_enabled === '1';
      document.getElementById('nagadEnabled').checked = s.nagad_enabled === '1';
      document.getElementById('rocketEnabled').checked = s.rocket_enabled === '1';
      document.getElementById('codEnabled').checked = s.cod_enabled !== '0';
    } catch (err) {
      showToast(err.message, 'error');
    }
  }

  document.getElementById('settingsForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/admin/settings', {
        method: 'PUT',
        body: {
          siteName: document.getElementById('siteName').value.trim(),
          siteEmail: document.getElementById('siteEmail').value.trim(),
          sitePhone: document.getElementById('sitePhone').value.trim(),
          siteAddress: document.getElementById('siteAddress').value.trim(),
          bkash: document.getElementById('bkashEnabled').checked,
          nagad: document.getElementById('nagadEnabled').checked,
          rocket: document.getElementById('rocketEnabled').checked,
          cod: document.getElementById('codEnabled').checked,
        },
      });
      showToast(t('admin.settingsSaved', null, 'Settings saved successfully!'), 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  // ---- Admin Profile Modal ----
  const adminProfileModal = document.getElementById('adminProfileModal');
  document.getElementById('profileBtn')?.addEventListener('click', (e) => {
    e.preventDefault();
    adminDropdown.classList.remove('active');
    adminProfileModal.classList.add('active');
  });
  document.getElementById('adminProfileModalClose')?.addEventListener('click', () => adminProfileModal.classList.remove('active'));
  document.getElementById('adminProfileModalCancel')?.addEventListener('click', () => adminProfileModal.classList.remove('active'));

  document.getElementById('adminProfileForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const fd = new FormData();
    fd.append('adminName', document.getElementById('adminName').value.trim());
    fd.append('adminEmail', document.getElementById('adminEmail').value.trim());
    fd.append('adminPhone', document.getElementById('adminPhone').value.trim());
    fd.append('adminBio', document.getElementById('adminBio').value.trim());
    const img = document.getElementById('adminProfileImage').files[0];
    if (img) fd.append('adminProfileImage', img);

    try {
      const res = await apiFetch('/admin/profile', { method: 'PUT', body: fd });
      if (res.user?.image && topAvatar) {
        topAvatar.src = resolveImage(res.user.image, 'admin.jpg');
      }
      adminProfileModal.classList.remove('active');
      showToast(t('admin.adminProfileUpdated', null, 'Admin profile updated!'), 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  function refreshAllRenderedSections() {
    if (state.lastDash) {
      renderDashboardView(state.lastDash, document.getElementById('dashboard')?.classList.contains('active') ? state.lastReports : null);
    }
    if (state.lastReports && document.getElementById('reports')?.classList.contains('active')) {
      renderReportCharts(state.lastReports);
    }
    if (state.lastUsersData) renderUsersTable(state.lastUsersData);
    if (state.lastMedicinesData) renderMedicinesTable(state.lastMedicinesData);
    if (state.lastOrdersData) renderOrdersTable(state.lastOrdersData);
  }

  window.addEventListener('medihome:themechange', () => {
    if (state.lastReports) {
      if (document.getElementById('dashboard')?.classList.contains('active')) {
        renderDashboardCharts(state.lastReports);
      }
      if (document.getElementById('reports')?.classList.contains('active')) {
        renderReportCharts(state.lastReports);
      }
    }
  });

  window.addEventListener('medihome:langchange', refreshAllRenderedSections);

  await loadDashboard();
});
