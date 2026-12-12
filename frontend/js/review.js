document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const { apiFetch, requireAuth, escapeHtml } = window.MediHomeAPI;
  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trMsg = (m) => (window.MediHomeI18n ? window.MediHomeI18n.translateMessage(m) : m);

  const auth = await requireAuth();
  if (!auth) return;

  const alertsEl = document.getElementById('reviewAlerts');
  const selectEl = document.getElementById('medicineSelect');
  const form = document.getElementById('reviewForm');
  const submitBtn = document.getElementById('submitReviewBtn');

  let eligibleMedicines = [];

  function showAlert(msg, type = 'success') {
    alertsEl.innerHTML = `<div class="alert alert-${type}">${escapeHtml(trMsg(msg))}</div>`;
  }

  function renderMedicineOptions() {
    const prevValue = selectEl.value;
    selectEl.innerHTML = `<option value="">${escapeHtml(t('review.selectOption', null, 'Select medicine'))}</option>` +
      eligibleMedicines.map((m) => `<option value="${m.id}">${escapeHtml(m.name)}</option>`).join('');
    if (prevValue) selectEl.value = prevValue;
  }

  window.addEventListener('medihome:langchange', () => {
    if (eligibleMedicines.length > 0) {
      renderMedicineOptions();
    }
  });

  try {
    let medicines = await apiFetch('/reviews/eligible-medicines');
    if (!medicines || medicines.length === 0) {
      // Fallback: let user select from catalog if they haven't ordered matched exact names yet
      const medPage = await apiFetch('/medicines?page=1&size=20');
      medicines = medPage.medicines || [];
    }
    eligibleMedicines = medicines;
    renderMedicineOptions();
  } catch (err) {
    showAlert(err.message || 'Could not load medicines', 'danger');
  }

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const medicineId = Number(selectEl.value);
    const ratingInput = form.querySelector('input[name="rating"]:checked');
    const reviewText = document.getElementById('reviewText').value.trim();

    if (!medicineId || !ratingInput || !reviewText) {
      showAlert(t('review.missingFields', null, 'Please fill out medicine, rating, and review text.'), 'danger');
      return;
    }

    submitBtn.disabled = true;
    try {
      const res = await apiFetch('/reviews', {
        method: 'POST',
        body: {
          medicineId,
          rating: Number(ratingInput.value),
          reviewText,
        },
      });
      showAlert(res.message || t('messages.Review submitted successfully!', null, 'Review submitted successfully!'), 'success');
      setTimeout(() => {
        window.location.href = '/pages/dashboard.html';
      }, 900);
    } catch (err) {
      showAlert(err.message || 'Failed to submit review', 'danger');
      submitBtn.disabled = false;
    }
  });
});
