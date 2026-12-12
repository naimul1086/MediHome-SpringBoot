document.addEventListener('DOMContentLoaded', async () => {
  const { apiFetch, showFlash } = window.MediHomeAPI;
  const i18n = window.MediHomeI18n;
  const t = (key, vars, fallback) => (i18n ? i18n.t(key, vars, fallback) : fallback || key);

  if (i18n?.ready) await i18n.ready;

  const closeButton = document.querySelector('.close-btn');
  if (closeButton) {
    closeButton.addEventListener('click', () => {
      window.location.href = '/index.html';
    });
  }

  const backButton = document.querySelector('.btn-back');
  if (backButton) {
    backButton.addEventListener('click', () => {
      if (window.history.length > 1) {
        window.history.back();
      } else {
        window.location.href = '/index.html';
      }
    });
  }

  const signupForm = document.getElementById('signupForm');
  const submitBtn = document.getElementById('signupSubmitBtn');

  if (signupForm) {
    signupForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const name = document.getElementById('name').value.trim();
      const email = document.getElementById('email').value.trim();
      const phone = document.getElementById('phone').value.trim();
      const password = document.getElementById('password').value;
      const confirmPassword = document.getElementById('confirm_password').value;

      if (password !== confirmPassword) {
        showFlash(t('messages.Passwords do not match!', null, 'Passwords do not match!'), 'danger');
        return;
      }

      submitBtn.disabled = true;
      submitBtn.textContent = t('auth.creatingAccount', null, 'Creating account...');

      try {
        const res = await apiFetch('/auth/signup', {
          method: 'POST',
          body: { name, email, phone, password, confirmPassword },
        });
        try {
          sessionStorage.setItem(
            'medihome_pending_verify',
            JSON.stringify({
              email,
              name,
              code: res.devVerificationCode || '',
              mailDelivered: res.mailDelivered !== false,
            })
          );
        } catch {}
        showFlash(res.message || 'Verification code sent to your email!', 'success');
        setTimeout(() => {
          window.location.href = `/pages/verify.html?email=${encodeURIComponent(email)}&name=${encodeURIComponent(name)}`;
        }, 700);
      } catch (err) {
        showFlash(err.message || 'Signup failed', 'danger');
        submitBtn.disabled = false;
        submitBtn.textContent = t('auth.signupBtn', null, 'Signup');
      }
    });
  }
});
