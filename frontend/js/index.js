document.addEventListener('DOMContentLoaded', async () => {
  if (window.MediHomeI18n?.ready) await window.MediHomeI18n.ready;

  const {
    apiFetch,
    initCommonLayout,
    updateCartBadge,
    resolveImage,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    showToast,
  } = window.MediHomeAPI;

  const t = (k, v, fb) => (window.MediHomeI18n ? window.MediHomeI18n.t(k, v, fb) : (fb || k));
  const trStatus = (s) => (window.MediHomeI18n ? window.MediHomeI18n.translateStatus(s) : s);
  const trCat = (c) => (window.MediHomeI18n ? window.MediHomeI18n.translateCategory(c) : c);

  const auth = await initCommonLayout();

  // Smooth scrolling for anchor links
  document.querySelectorAll('a[href^="#"]').forEach((anchor) => {
    anchor.addEventListener('click', function (e) {
      const href = this.getAttribute('href');
      if (href === '#') return;
      const target = document.querySelector(href);
      if (target) {
        e.preventDefault();
        window.scrollTo({ top: target.offsetTop - 80, behavior: 'smooth' });
      }
    });
  });

  let homeData = null;

  function renderHomeData(data) {
    if (!data) return;

    const statUsers = document.getElementById('statUsers');
    const statMedicines = document.getElementById('statMedicines');
    const statOrders = document.getElementById('statOrders');
    const statPrescriptions = document.getElementById('statPrescriptions');

    if (statUsers) statUsers.textContent = `${formatNumber(data.totalUsers ?? 0)}+`;
    if (statMedicines) statMedicines.textContent = `${formatNumber(data.totalMedicines ?? 0)}+`;
    if (statOrders) statOrders.textContent = `${formatNumber(data.totalOrders ?? 0)}+`;
    if (statPrescriptions) statPrescriptions.textContent = `${formatNumber(data.totalPrescriptions ?? 0)}+`;

    const productsEl = document.getElementById('topProductsContainer');
    if (productsEl) {
      const products = data.topProducts || [];
      if (products.length === 0) {
        productsEl.innerHTML = `<p style="text-align:center; width:100%;">${escapeHtml(t('home.noProducts', null, 'No products available.'))}</p>`;
      } else {
        productsEl.innerHTML = products
          .map((product) => {
            const stockClass =
              product.stockQuantity > 10 ? 'in-stock' : product.stockQuantity > 0 ? 'low-stock' : 'out-of-stock';
            const rawStock =
              product.stockQuantity > 10 ? 'In Stock' : product.stockQuantity > 0 ? 'Low Stock' : 'Out of Stock';
            const stockText = trStatus(rawStock);
            const disabledAttr = product.stockQuantity === 0 ? 'disabled' : '';
            return `
              <div class="product-card">
                <div class="product-image">
                  <img src="${escapeHtml(resolveImage(product.image, 'defaultMed.png'))}" alt="${escapeHtml(product.name)}" onerror="this.src='/assets/images/defaultMed.png'">
                </div>
                <div class="product-info">
                  <h3 class="product-name">${escapeHtml(product.name)}</h3>
                  <div class="product-price">${escapeHtml(formatCurrency(product.price))}</div>
                  <span class="product-status ${stockClass}">${escapeHtml(stockText)}</span>
                  <div class="product-actions">
                    <a href="/pages/view-details.html?id=${product.id}" class="view-details">${escapeHtml(t('home.viewDetails', null, 'View Details'))}</a>
                    <button type="button" class="add-to-cart" data-id="${product.id}" ${disabledAttr}>${escapeHtml(t('home.addToCart', null, 'Add to Cart'))}</button>
                  </div>
                </div>
              </div>
            `;
          })
          .join('');

        productsEl.querySelectorAll('.add-to-cart').forEach((btn) => {
          btn.addEventListener('click', async () => {
            if (!auth || !auth.user) {
              showToast(t('contact.loginToChat', null, 'Please login first to add items to cart'), 'warning');
              setTimeout(() => {
                window.location.href = '/pages/login.html?redirect=/index.html';
              }, 800);
              return;
            }
            const medicineId = Number(btn.dataset.id);
            btn.disabled = true;
            try {
              const res = await apiFetch('/cart/items', {
                method: 'POST',
                body: { medicineId, quantity: 1 },
              });
              updateCartBadge(res.cartCount ?? res.cart_count ?? 0);
              showToast(res.message || t('cart.addedSuccess', null, 'Item added to cart!'), 'success');
            } catch (err) {
              showToast(err.message || 'Could not add item to cart', 'error');
            } finally {
              btn.disabled = false;
            }
          });
        });
      }
    }

    const reviewsEl = document.getElementById('reviewsContainer');
    if (reviewsEl) {
      const reviews = data.reviews || [];
      if (reviews.length === 0) {
        reviewsEl.innerHTML = `<p style="text-align:center; width:100%;">${escapeHtml(t('home.noReviews', null, 'No reviews yet. Be the first to review a medicine!'))}</p>`;
      } else {
        reviewsEl.innerHTML = reviews
          .map((review) => {
            const rating = Number(review.ratings || 0);
            let stars = '';
            for (let i = 1; i <= 5; i++) {
              stars += i <= rating ? '<i class="fas fa-star"></i> ' : '<i class="far fa-star"></i> ';
            }
            return `
              <div class="review-card">
                <div class="review-header">
                  <img src="${escapeHtml(resolveImage(review.userImage, 'defaultUser.png'))}" alt="${escapeHtml(review.userName)}" class="reviewer-image" onerror="this.src='/assets/images/defaultUser.png'">
                  <div class="reviewer-info">
                    <h4>${escapeHtml(review.userName)}</h4>
                    <div class="review-date">${escapeHtml(formatDate(review.reviewDate))}</div>
                  </div>
                </div>
                <div class="review-rating">${stars}</div>
                <p class="review-text">${escapeHtml(review.quote)}</p>
              </div>
            `;
          })
          .join('');
      }
    }

    const footerCats = document.getElementById('footerCategories');
    if (footerCats && Array.isArray(data.categories) && data.categories.length > 0) {
      footerCats.innerHTML = data.categories
        .slice(0, 5)
        .map((cat) => `<li><a href="/pages/medicines.html?category=${encodeURIComponent(cat)}">${escapeHtml(trCat(cat))}</a></li>`)
        .join('');
    }
  }

  window.addEventListener('medihome:langchange', () => {
    renderHomeData(homeData);
  });

  try {
    homeData = await apiFetch('/home');
    renderHomeData(homeData);
  } catch (err) {
    showToast(err.message || 'Failed to load storefront data', 'error');
  }
});
