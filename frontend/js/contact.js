document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    escapeHtml,
    showToast,
    connectStomp,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));

  const auth = await initCommonLayout();

  // FAQ accordion
  const faqItems = document.querySelectorAll('.faq-item');
  faqItems.forEach((item) => {
    const question = item.querySelector('.faq-question');
    const answer = item.querySelector('.faq-answer');
    const icon = question.querySelector('.faq-icon');
    answer.style.maxHeight = '0';
    answer.style.overflow = 'hidden';
    answer.style.transition = 'max-height 0.3s ease-out';

    question.addEventListener('click', () => {
      const isActive = item.classList.toggle('active');
      answer.style.maxHeight = isActive ? `${answer.scrollHeight}px` : '0';
      if (icon && icon.tagName !== 'svg') {
        icon.classList.toggle('fa-chevron-down', !isActive);
        icon.classList.toggle('fa-chevron-up', isActive);
      }
    });
  });

  // Contact Form -> POST /api/contact
  const contactForm = document.getElementById('contactForm');
  const contactSubmitBtn = document.getElementById('contactSubmitBtn');
  if (auth?.user) {
    document.getElementById('name').value = auth.user.name || '';
    document.getElementById('email').value = auth.user.email || '';
    document.getElementById('phone').value = auth.user.phone || '';
  }

  contactForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = document.getElementById('name').value.trim();
    const email = document.getElementById('email').value.trim();
    const phone = document.getElementById('phone').value.trim();
    const subject = document.getElementById('subject').value;
    const message = document.getElementById('message').value.trim();
    const newsletter = document.getElementById('newsletter').checked;

    if (!name || !email || !subject || !message) {
      showToast(t('contact.requiredFields', null, 'Please fill in all required fields'), 'error');
      return;
    }

    contactSubmitBtn.disabled = true;
    contactSubmitBtn.textContent = t('common.sending', null, 'Sending...');
    try {
      const res = await apiFetch('/contact', {
        method: 'POST',
        body: { name, email, phone, subject, message, newsletter },
      });
      showToast(res.message || t('messages.Your message has been sent successfully!', null, 'Your message has been sent successfully!'), 'success');
      contactForm.reset();
    } catch (err) {
      showToast(err.message || 'Could not send message', 'error');
    } finally {
      contactSubmitBtn.disabled = false;
      contactSubmitBtn.textContent = t('contact.sendBtn', null, 'Send Message');
    }
  });

  // Customer Live Chat via STOMP WebSocket + REST history
  const liveChatBtn = document.getElementById('liveChatBtn');
  const chatWindow = document.getElementById('chatWindow');
  const closeChat = document.getElementById('closeChat');
  const chatMessages = document.getElementById('chatMessages');
  const messageInput = document.getElementById('messageInput');
  const sendBtn = document.getElementById('sendBtn');

  let stompClient = null;
  const renderedIds = new Set();
  const messageHistory = [];

  function renderBubble(msgObj) {
    const isMe = Number(msgObj.senderId) !== 0;
    const senderLabel = isMe ? t('contact.me', null, 'Me') : t('app.name', null, 'MediHome');
    const div = document.createElement('div');
    div.className = `chat-bubble ${isMe ? 'me' : 'other'}`;
    div.innerHTML = `<strong>${escapeHtml(senderLabel)}:</strong> ${escapeHtml(msgObj.message)}`;
    chatMessages.appendChild(div);
  }

  function appendChatBubble(msgObj) {
    if (msgObj.id && renderedIds.has(msgObj.id)) return;
    if (msgObj.id) renderedIds.add(msgObj.id);
    messageHistory.push(msgObj);
    renderBubble(msgObj);
    chatMessages.scrollTop = chatMessages.scrollHeight;
  }

  window.addEventListener('medihome:langchange', () => {
    if (messageHistory.length > 0) {
      chatMessages.innerHTML = '';
      messageHistory.forEach(renderBubble);
      chatMessages.scrollTop = chatMessages.scrollHeight;
    }
    faqItems.forEach((item) => {
      if (item.classList.contains('active')) {
        const answer = item.querySelector('.faq-answer');
        if (answer) answer.style.maxHeight = `${answer.scrollHeight}px`;
      }
    });
  });

  async function openCustomerChat() {
    if (!auth || !auth.user) {
      showToast(t('contact.loginToChat', null, 'Please login to use live chat!'), 'warning');
      setTimeout(() => {
        window.location.href = '/pages/login.html?redirect=/pages/contact.html';
      }, 700);
      return;
    }
    chatWindow.style.display = 'flex';

    if (!stompClient) {
      try {
        const history = await apiFetch('/chat/history');
        chatMessages.innerHTML = '';
        renderedIds.clear();
        messageHistory.length = 0;
        (history || []).forEach(appendChatBubble);

        stompClient = await connectStomp({
          onConnect(client) {
            client.subscribe(`/topic/user.${auth.user.id}`, (payload) => {
              appendChatBubble(payload);
            });
          },
          onError(err) {
            showToast(err.message || 'Chat connection error', 'error');
          },
        });
      } catch (err) {
        showToast(err.message || 'Unable to connect to live chat', 'error');
      }
    }
  }

  function sendChatMessage() {
    if (!auth || !auth.user) return;
    const text = messageInput.value.trim();
    if (!text) return;
    if (!stompClient) {
      showToast(t('contact.connectingChat', null, 'Connecting to chat... please try again in a moment.'), 'warning');
      return;
    }
    stompClient.send('/app/chat.send', {
      senderId: auth.user.id,
      senderName: auth.user.name,
      receiver: 'admin',
      message: text,
    });
    messageInput.value = '';
  }

  liveChatBtn.addEventListener('click', openCustomerChat);
  closeChat.addEventListener('click', () => {
    chatWindow.style.display = 'none';
  });
  sendBtn.addEventListener('click', sendChatMessage);
  messageInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') sendChatMessage();
  });

  if (new URLSearchParams(window.location.search).get('chat') === '1') {
    openCustomerChat();
  }
});
