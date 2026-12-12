document.addEventListener('DOMContentLoaded', async () => {
  const { apiFetch, getCurrentUser, showFlash, escapeHtml } = window.MediHomeAPI;
  const i18n = window.MediHomeI18n;
  const t = (key, vars, fallback) => (i18n ? i18n.t(key, vars, fallback) : fallback || key);

  if (i18n?.ready) await i18n.ready;

  const params = new URLSearchParams(window.location.search);
  const redirectParam = params.get('redirect');
  const verifiedParam = params.get('verified');
  if (verifiedParam === '1') {
    showFlash(t('auth.emailVerifiedLogin', null, 'Email verified! You can now log in.'), 'success');
  }

  function resolveSafeRedirect(user) {
    if (
      redirectParam &&
      redirectParam.startsWith('/') &&
      !redirectParam.startsWith('//') &&
      !redirectParam.includes('/login.html')
    ) {
      return redirectParam;
    }
    return user && String(user.role || '').toLowerCase() === 'admin'
      ? '/pages/admin-dashboard.html'
      : '/pages/dashboard.html';
  }

  // If already logged in with a valid cookie session, go straight to the appropriate dashboard
  try {
    const existing = await getCurrentUser(true);
    if (existing?.user) {
      window.location.replace(resolveSafeRedirect(existing.user));
      return;
    }
  } catch {}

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

  // Check if first-time admin bootstrap is needed
  try {
    const status = await apiFetch('/auth/admin-bootstrap-status');
    const bootstrapBox = document.getElementById('bootstrapBox');
    const toggleBtn = document.getElementById('toggleBootstrapBtn');
    const bootForm = document.getElementById('bootstrapAdminForm');
    if (status?.required && bootstrapBox && toggleBtn && bootForm) {
      bootstrapBox.style.display = 'block';
      toggleBtn.addEventListener('click', () => {
        bootForm.style.display = bootForm.style.display === 'none' ? 'block' : 'none';
      });
      bootForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
          const bootRes = await apiFetch('/auth/bootstrap-admin', {
            method: 'POST',
            body: {
              name: document.getElementById('bootName').value.trim(),
              email: document.getElementById('bootEmail').value.trim(),
              password: document.getElementById('bootPassword').value,
            },
          });
          const verifiedSession = await getCurrentUser(true);
          if (!verifiedSession?.user) {
            showFlash(
              t('auth.sessionCookieError', null, 'Login cookie was blocked by browser privacy settings.'),
              'danger'
            );
            return;
          }
          showFlash('Admin account created! Redirecting...', 'success');
          setTimeout(() => {
            window.location.href = resolveSafeRedirect(verifiedSession.user || bootRes.user);
          }, 500);
        } catch (err) {
          showFlash(err.message || 'Could not create admin account', 'danger');
        }
      });
    }
  } catch {}

  const loginForm = document.getElementById('loginForm');
  const submitBtn = document.getElementById('loginSubmitBtn');

  if (loginForm) {
    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const email = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;

      submitBtn.disabled = true;
      submitBtn.textContent = t('auth.loggingIn', null, 'Logging in...');

      try {
        const res = await apiFetch('/auth/login', {
          method: 'POST',
          body: { email, password },
        });

        const sessionCheck = await getCurrentUser(true);
        if (!sessionCheck?.user) {
          showFlash(
            t('auth.sessionCookieError', null, 'Login cookie could not be stored in this browser window.'),
            'danger'
          );
          submitBtn.disabled = false;
          submitBtn.textContent = t('auth.loginBtn', null, 'Login');
          return;
        }

        showFlash(res.message || 'Login successful!', 'success');
        const target = resolveSafeRedirect(sessionCheck.user || res.user);
        setTimeout(() => {
          window.location.href = target;
        }, 400);
      } catch (err) {
        const rawMsg = String(err.message || 'Invalid email or password!');
        showFlash(rawMsg, 'danger');

        const flashContainer = document.getElementById('flashContainer');
        if (rawMsg.toLowerCase().includes('verify') && flashContainer && email) {
          const linkWrap = document.createElement('div');
          linkWrap.style.marginBottom = '12px';
          linkWrap.style.textAlign = 'center';
          linkWrap.innerHTML = `<a href="/pages/verify.html?email=${encodeURIComponent(email)}" class="verify-link-btn">${escapeHtml(
            t('auth.verifyNowLink', null, 'Verify email now')
          )}</a>`;
          flashContainer.appendChild(linkWrap);
        }

        submitBtn.disabled = false;
        submitBtn.textContent = t('auth.loginBtn', null, 'Login');
      }
    });
  }
});
