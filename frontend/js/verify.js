document.addEventListener('DOMContentLoaded', async () => {
  const { apiFetch, escapeHtml, formatNumber } = window.MediHomeAPI;
  const i18n = window.MediHomeI18n;
  const t = (key, vars, fallback) => (i18n ? i18n.t(key, vars, fallback) : fallback || key);

  if (i18n?.ready) await i18n.ready;

  const params = new URLSearchParams(window.location.search);
  let pending = null;
  try {
    pending = JSON.parse(sessionStorage.getItem('medihome_pending_verify') || 'null');
  } catch {
    pending = null;
  }

  const emailParam = params.get('email') || pending?.email || '';
  const nameParam = params.get('name') || pending?.name || '';

  const emailInput = document.getElementById('verifyEmail');
  const codeInput = document.getElementById('verifyCode');
  const greetingEl = document.getElementById('verifyGreeting');
  const subtitleEl = document.getElementById('verifySubtitle');
  const devBanner = document.getElementById('devCodeBanner');
  const devCodeValue = document.getElementById('devCodeValue');
  const fillBtn = document.getElementById('fillDevCodeBtn');
  const resendBtn = document.getElementById('resendVerifyBtn');
  const btn = document.getElementById('verifyBtn');
  const alertsEl = document.getElementById('verifyAlerts');

  let activeDevCode = pending?.code && (!emailParam || pending?.email === emailParam) ? pending.code : '';
  let isPreviewDelivery = pending?.mailDelivered === false || Boolean(activeDevCode);

  if (emailParam && emailInput) emailInput.value = emailParam;

  function renderDynamicCopy() {
    const resolvedName = nameParam || t('common.userFallback', null, 'User');
    if (greetingEl) greetingEl.textContent = t('verify.greeting', { name: resolvedName }, `Hello ${resolvedName}`);
    if (subtitleEl) {
      subtitleEl.textContent = isPreviewDelivery
        ? t('verify.subtitlePreview', null, 'Preview email delivery is active. Use the 6-digit verification code below.')
        : t('verify.subtitle', null, 'A verification code has been sent to your email. Please enter the 6-digit code below to confirm your account.');
    }
    const yearEl = document.getElementById('currentYear');
    if (yearEl) yearEl.textContent = formatNumber(new Date().getFullYear());
    if (btn && !btn.disabled) btn.textContent = t('verify.verifyBtn', null, 'Verify Email');
    if (resendBtn && !resendBtn.disabled) resendBtn.textContent = t('verify.resendBtn', null, 'Resend Code');
  }

  function syncDevBanner(code, forceFill = false) {
    const prevCode = activeDevCode;
    activeDevCode = code || '';
    if (activeDevCode && devBanner && devCodeValue) {
      isPreviewDelivery = true;
      devCodeValue.textContent = activeDevCode;
      devBanner.style.display = 'flex';
      if (codeInput && (!codeInput.value.trim() || forceFill || codeInput.value.trim() === prevCode)) {
        codeInput.value = activeDevCode;
      }
    } else if (devBanner) {
      devBanner.style.display = 'none';
    }
    renderDynamicCopy();
  }

  function showAlert(msg, type = 'success') {
    const translated = i18n ? i18n.translateMessage(msg) : msg;
    alertsEl.innerHTML = `
      <div class="alert alert-${type} alert-dismissible show" role="alert">
        <span>${escapeHtml(translated)}</span>
        <button type="button" class="btn-close" aria-label="${escapeHtml(t('common.close', null, 'Close'))}"></button>
      </div>
    `;
    alertsEl.querySelector('.btn-close')?.addEventListener('click', () => {
      alertsEl.innerHTML = '';
    });
  }

  renderDynamicCopy();
  if (activeDevCode) {
    syncDevBanner(activeDevCode);
  }

  window.addEventListener('medihome:langchange', () => {
    renderDynamicCopy();
  });

  if (fillBtn) {
    fillBtn.addEventListener('click', () => {
      if (activeDevCode && codeInput) {
        codeInput.value = activeDevCode;
        codeInput.focus();
      }
    });
  }

  if (resendBtn) {
    resendBtn.addEventListener('click', async () => {
      const email = emailInput.value.trim();
      if (!email) {
        showAlert(t('verify.enterEmailFirst', null, 'Please enter your email address first.'), 'danger');
        return;
      }
      resendBtn.disabled = true;
      resendBtn.textContent = t('verify.resending', null, 'Sending...');
      try {
        const res = await apiFetch('/auth/resend-verification', {
          method: 'POST',
          body: { email },
        });
        showAlert(res.message || 'Verification code sent to your email', 'success');
        if (res.devVerificationCode) {
          syncDevBanner(res.devVerificationCode, true);
          try {
            sessionStorage.setItem(
              'medihome_pending_verify',
              JSON.stringify({ email, name: nameParam, code: res.devVerificationCode, mailDelivered: res.mailDelivered })
            );
          } catch {}
        }
      } catch (err) {
        showAlert(err.message || 'Failed to send verification code', 'danger');
      } finally {
        resendBtn.disabled = false;
        resendBtn.textContent = t('verify.resendBtn', null, 'Resend Code');
      }
    });
  }

  const form = document.getElementById('verifyForm');
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const email = emailInput.value.trim();
    const code = codeInput.value.trim();

    btn.disabled = true;
    btn.textContent = t('verify.verifying', null, 'Verifying...');
    try {
      const res = await apiFetch('/auth/verify', {
        method: 'POST',
        body: { email, code },
      });
      try {
        sessionStorage.removeItem('medihome_pending_verify');
      } catch {}
      showAlert(res.message || 'Email verified successfully!', 'success');
      setTimeout(() => {
        window.location.href = '/pages/login.html?verified=1';
      }, 900);
    } catch (err) {
      showAlert(err.message || 'Invalid or expired verification code', 'danger');
      btn.disabled = false;
      btn.textContent = t('verify.verifyBtn', null, 'Verify Email');
    }
  });
});
