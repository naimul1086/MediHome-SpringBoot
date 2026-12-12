document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    requireAuth,
    connectStomp,
    escapeHtml,
    formatNumber,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));

  const auth = await requireAuth('admin');
  if (!auth) return;

  const adminName = auth.user.name || 'MediHome Admin';
  const customerListEl = document.getElementById('customerList');
  const chatMessages = document.getElementById('chatMessages');
  const chatHeader = document.getElementById('chatHeader');
  const messageInput = document.getElementById('messageInput');
  const sendBtn = document.getElementById('sendBtn');

  let selectedCustomerId = null;
  let stompClient = null;
  const renderedIds = new Set();
  let lastCustomers = null;

  function appendMessage(msg) {
    if (msg.id && renderedIds.has(msg.id)) return;
    if (msg.id) renderedIds.add(msg.id);
    const isAdmin = Number(msg.senderId) === 0;
    const div = document.createElement('div');
    div.className = `message ${isAdmin ? 'me' : 'other'}`;
    div.textContent = msg.message;
    chatMessages.appendChild(div);
    chatMessages.scrollTop = chatMessages.scrollHeight;
  }

  function renderCustomerList(data) {
    if (!data || data.length === 0) {
      customerListEl.innerHTML = `<div style="padding:15px; color:var(--text-muted);">${escapeHtml(t('adminChat.noChats', null, 'No customer chats yet'))}</div>`;
      return;
    }
    customerListEl.innerHTML = data
      .map((c) => `
        <div class="cust-item ${String(c.senderId) === String(selectedCustomerId) ? 'active' : ''}" data-id="${c.senderId}" data-name="${escapeHtml(c.senderName)}">
          <span>${escapeHtml(c.senderName)}</span>
          ${c.unreadCount > 0 ? `<span class="unread-badge">${escapeHtml(formatNumber(c.unreadCount))}</span>` : ''}
        </div>
      `)
      .join('');

    customerListEl.querySelectorAll('.cust-item').forEach((item) => {
      item.addEventListener('click', () => {
        selectCustomer(item.dataset.id, item.dataset.name);
      });
    });
  }

  async function loadCustomers() {
    try {
      const data = await apiFetch('/admin/chat/customers');
      lastCustomers = data || [];
      renderCustomerList(lastCustomers);
    } catch (err) {
      showToast(err.message || 'Could not load customer list', 'error');
    }
  }

  async function selectCustomer(id, name) {
    selectedCustomerId = id;
    chatHeader.removeAttribute('data-i18n');
    chatHeader.textContent = name;
    customerListEl.querySelectorAll('.cust-item').forEach((el) => {
      el.classList.toggle('active', String(el.dataset.id) === String(id));
    });

    try {
      const history = await apiFetch(`/admin/chat/messages/${id}`);
      chatMessages.innerHTML = '';
      renderedIds.clear();
      (history || []).forEach(appendMessage);
      await loadCustomers();
    } catch (err) {
      showToast(err.message || 'Could not load conversation', 'error');
    }
  }

  function sendMessage() {
    if (!selectedCustomerId) {
      showToast(t('adminChat.selectFirst', null, 'Select a customer first!'), 'warning');
      return;
    }
    const text = messageInput.value.trim();
    if (!text) return;
    if (!stompClient) {
      showToast(t('adminChat.wsConnecting', null, 'WebSocket connecting... please wait.'), 'warning');
      return;
    }
    stompClient.send('/app/chat.send', {
      senderId: 0,
      senderName: adminName,
      receiver: String(selectedCustomerId),
      message: text,
    });
    messageInput.value = '';
  }

  window.addEventListener('medihome:langchange', () => {
    if (!selectedCustomerId) {
      chatHeader.setAttribute('data-i18n', 'adminChat.selectCustomer');
      chatHeader.textContent = t('adminChat.selectCustomer', null, 'Select Customer');
    }
    if (lastCustomers !== null) {
      renderCustomerList(lastCustomers);
    }
  });

  sendBtn.addEventListener('click', sendMessage);
  messageInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') sendMessage();
  });

  try {
    stompClient = await connectStomp({
      onConnect(client) {
        client.subscribe('/topic/admin', (msg) => {
          const belongsToSelected =
            selectedCustomerId &&
            ((Number(msg.senderId) === 0 && String(msg.receiver) === String(selectedCustomerId)) ||
              (String(msg.senderId) === String(selectedCustomerId) && msg.receiver === 'admin'));
          if (belongsToSelected) {
            appendMessage(msg);
          }
          loadCustomers();
        });
      },
      onError(err) {
        showToast(err.message || 'Chat WebSocket error', 'error');
      },
    });
  } catch (err) {
    showToast(err.message || 'Failed to connect admin WebSocket', 'error');
  }

  await loadCustomers();
  setInterval(loadCustomers, 5000);
});
