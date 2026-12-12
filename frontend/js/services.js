document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const { initCommonLayout, showToast } = window.MediHomeAPI;
  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));

  await initCommonLayout();

  document.getElementById('consultationBtn')?.addEventListener('click', () => {
    window.location.href = '/pages/coming-soon.html?feature=health_consultation';
  });
  document.getElementById('deliveryBtn')?.addEventListener('click', () => {
    showToast(t('services.toastDelivery', null, 'Medicine delivery service available now!'), 'success');
  });
  document.getElementById('prescriptionBtn')?.addEventListener('click', () => {
    window.location.href = '/pages/upload-prescription.html';
  });
  document.getElementById('checkupBtn')?.addEventListener('click', () => {
    showToast(t('services.toastCheckup', null, 'Health checkup service is available in our Dhaka office!'), 'info');
  });
  document.getElementById('reminderBtn')?.addEventListener('click', () => {
    window.location.href = '/pages/coming-soon.html?feature=medicine_reminder';
  });
  document.getElementById('emergencyBtn')?.addEventListener('click', () => {
    showToast(t('services.toastEmergency', null, 'Emergency support available 24/7 via Live Chat!'), 'success');
  });

  document.querySelectorAll('.specialized-button').forEach((button) => {
    button.addEventListener('click', () => {
      const title = button.closest('.specialized-card')?.querySelector('.specialized-title')?.textContent || '';
      showToast(t('services.toastComingSoon', { service: title }, `${title} service coming soon!`), 'info');
    });
  });
});
