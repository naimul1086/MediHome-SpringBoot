document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    requireAuth,
    escapeHtml,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));

  await initCommonLayout();
  const auth = await requireAuth();
  if (!auth) return;

  if (auth.user) {
    document.getElementById('patientName').value = auth.user.name || '';
    document.getElementById('patientPhone').value = auth.user.phone || '';
    document.getElementById('patientEmail').value = auth.user.email || '';
    document.getElementById('patientAddress').value = auth.user.address || '';
  }

  const fileUploadArea = document.getElementById('fileUploadArea');
  const fileInput = document.getElementById('fileInput');
  const browseBtn = document.getElementById('browseBtn');
  const filePreviewContainer = document.getElementById('filePreviewContainer');
  const prescriptionForm = document.getElementById('prescriptionForm');
  const submitBtn = document.getElementById('submitPrescriptionBtn');

  let selectedFile = null;

  browseBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    fileInput.click();
  });

  fileUploadArea.addEventListener('click', () => {
    fileInput.click();
  });

  fileUploadArea.addEventListener('dragover', (e) => {
    e.preventDefault();
    fileUploadArea.classList.add('dragover');
  });

  fileUploadArea.addEventListener('dragleave', () => {
    fileUploadArea.classList.remove('dragover');
  });

  fileUploadArea.addEventListener('drop', (e) => {
    e.preventDefault();
    fileUploadArea.classList.remove('dragover');
    if (e.dataTransfer.files.length > 0) {
      handleFile(e.dataTransfer.files[0]);
    }
  });

  fileInput.addEventListener('change', (e) => {
    if (e.target.files.length > 0) {
      handleFile(e.target.files[0]);
    }
  });

  function handleFile(file) {
    const allowed = /\.(png|jpe?g|gif|pdf)$/i;
    if (!allowed.test(file.name)) {
      showToast(t('prescription.allowedError', null, 'Allowed formats: PNG, JPG, JPEG, GIF, PDF'), 'error');
      return;
    }
    selectedFile = file;
    filePreviewContainer.innerHTML = '';

    if (file.type.startsWith('image/')) {
      const reader = new FileReader();
      reader.onload = (ev) => {
        filePreviewContainer.innerHTML = `
          <div class="file-preview">
            <img src="${ev.target.result}" alt="${escapeHtml(file.name)}">
            <button type="button" class="remove-file" id="removeRxFile"><i class="fas fa-times"></i></button>
          </div>
        `;
        document.getElementById('removeRxFile')?.addEventListener('click', clearFile);
      };
      reader.readAsDataURL(file);
    } else {
      filePreviewContainer.innerHTML = `
        <div class="file-preview" style="padding:14px; display:flex; align-items:center; gap:10px;">
          <i class="fas fa-file-pdf" style="font-size:28px; color:#e53e3e;"></i>
          <span>${escapeHtml(file.name)}</span>
          <button type="button" class="remove-file" id="removeRxFile"><i class="fas fa-times"></i></button>
        </div>
      `;
      document.getElementById('removeRxFile')?.addEventListener('click', clearFile);
    }
  }

  function clearFile() {
    selectedFile = null;
    fileInput.value = '';
    filePreviewContainer.innerHTML = '';
  }

  prescriptionForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!selectedFile) {
      showToast(t('prescription.selectFileError', null, 'Please select a prescription file to upload'), 'error');
      return;
    }

    const fd = new FormData();
    fd.append('patientName', document.getElementById('patientName').value.trim());
    const ageVal = document.getElementById('patientAge').value.trim();
    if (ageVal) fd.append('patientAge', ageVal);
    fd.append('patientPhone', document.getElementById('patientPhone').value.trim());
    fd.append('patientEmail', document.getElementById('patientEmail').value.trim());
    fd.append('patientAddress', document.getElementById('patientAddress').value.trim());
    fd.append('specialInstructions', document.getElementById('specialInstructions').value.trim());
    fd.append('prescriptionFile', selectedFile);

    submitBtn.disabled = true;
    submitBtn.textContent = t('prescription.uploadingBtn', null, 'Uploading...');
    try {
      const res = await apiFetch('/prescriptions', {
        method: 'POST',
        body: fd,
      });
      showToast(res.message || t('messages.Prescription uploaded successfully!', null, 'Prescription uploaded successfully!'), 'success');
      setTimeout(() => {
        window.location.href = '/pages/dashboard.html#prescription';
      }, 900);
    } catch (err) {
      showToast(err.message || 'Failed to upload prescription', 'error');
      submitBtn.disabled = false;
      submitBtn.textContent = t('prescription.submitBtn', null, 'Submit Prescription');
    }
  });
});
