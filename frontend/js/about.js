document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const { apiFetch, initCommonLayout, formatNumber } = window.MediHomeAPI;
  await initCommonLayout();

  let homeData = null;

  function renderAboutStats(home) {
    if (!home) return;
    const u = document.getElementById('aboutStatUsers');
    const m = document.getElementById('aboutStatMedicines');
    const o = document.getElementById('aboutStatOrders');
    if (u) u.textContent = `${formatNumber(home.totalUsers ?? 0)}+`;
    if (m) m.textContent = `${formatNumber(home.totalMedicines ?? 0)}+`;
    if (o) o.textContent = `${formatNumber(home.totalOrders ?? 0)}+`;
  }

  window.addEventListener('medihome:langchange', () => {
    renderAboutStats(homeData);
  });

  try {
    homeData = await apiFetch('/home');
    renderAboutStats(homeData);
  } catch {}
});
