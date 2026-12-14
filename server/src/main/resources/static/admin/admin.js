const API = '/api/v1';
const state = {
  token: localStorage.getItem('adminToken') || '',
  admin: JSON.parse(localStorage.getItem('adminUser') || 'null'),
  reasons: [],
  categories: [],
  sites: [],
  editingPostId: null,
  editingFieldId: null,
  active: 'dashboard',
  currentReviewId: null
};

const $ = selector => document.querySelector(selector);
const $$ = selector => Array.from(document.querySelectorAll(selector));

function escapeHtml(value) {
  return String(value == null ? '' : value)
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#039;');
}

function showToast(message) {
  const toast = $('#toast');
  toast.textContent = message;
  toast.classList.remove('hidden');
  clearTimeout(showToast.timer);
  showToast.timer = setTimeout(() => toast.classList.add('hidden'), 2600);
}

async function api(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  const response = await fetch(`${API}${path}`, {
    method: options.method || 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body)
  });
  const payload = await response.json().catch(() => ({}));
  if (response.status === 401) {
    logout(false);
    throw new Error(payload.message || '登录已失效，请重新登录');
  }
  if (!response.ok || payload.code !== 0) {
    throw new Error(payload.message || `请求失败（${response.status}）`);
  }
  return payload.data;
}

function showLogin() {
  $('#app-view').classList.add('hidden');
  $('#login-view').classList.remove('hidden');
}

function showApp() {
  $('#login-view').classList.add('hidden');
  $('#app-view').classList.remove('hidden');
  $('#admin-name').textContent = state.admin?.username || '';
  $('#admin-role').textContent = state.admin?.role === 'ADMIN' ? '超级管理员' : '运营管理员';
}

function logout(showMessage = true) {
  state.token = '';
  state.admin = null;
  localStorage.removeItem('adminToken');
  localStorage.removeItem('adminUser');
  showLogin();
  if (showMessage) showToast('已退出登录');
}

async function login(event) {
  event.preventDefault();
  const error = $('#login-error');
  error.textContent = '';
  const username = $('#username').value.trim();
  const password = $('#password').value;
  if (!username || !password) { error.textContent = '请输入账号和密码'; return; }
  try {
    const data = await api('/admin/auth/login', { method: 'POST', body: { username, password } });
    state.token = data.token;
    state.admin = data.admin;
    localStorage.setItem('adminToken', data.token);
    localStorage.setItem('adminUser', JSON.stringify(data.admin));
    showApp();
    await loadAll();
  } catch (err) {
    error.textContent = err.message || '登录失败';
  }
}

async function loadAll() {
  await Promise.allSettled([loadStats(), loadReasons(), loadPending(), loadAdminPosts(), loadCategoryFields(), loadReports(), loadAppeals(), loadCertifications(), loadSpot(), loadAudit()]);
}

function switchTab(name) {
  state.active = name;
  $$('.tabs button').forEach(button => button.classList.toggle('active', button.dataset.tab === name));
  $$('.tab-panel').forEach(panel => panel.classList.toggle('active', panel.id === `tab-${name}`));
  if (name === 'dashboard') loadStats();
  if (name === 'pending') loadPending();
  if (name === 'content') loadAdminPosts();
  if (name === 'fields') loadCategoryFields();
  if (name === 'reports') loadReports();
  if (name === 'appeals') loadAppeals();
  if (name === 'certifications') loadCertifications();
  if (name === 'spot') loadSpot();
  if (name === 'audit') loadAudit();
}

async function loadStats() {
  try {
    const stats = await api('/admin/stats');
    const cards = [
      ['待审核', stats.pendingReviews, 'pending'],
      ['待处理申诉', stats.pendingAppeals, 'appeals'],
      ['待处理举报', stats.pendingReports, 'reports'],
      ['今日发布', stats.publishedToday],
      ['认证用户/普通用户', stats.users],
      ['今日抽查不合格', stats.spotCheckFailsToday],
      ['有效置顶', stats.activePins]
    ];
    $('#stats').innerHTML = cards.map(([label, value]) => `
      <div class="stat"><div class="label">${escapeHtml(label)}</div><div class="value">${Number(value || 0)}</div></div>
    `).join('');
    $('#badge-pending').textContent = stats.pendingReviews || '';
    $('#badge-reports').textContent = stats.pendingReports || '';
    $('#badge-appeals').textContent = stats.pendingAppeals || '';
  } catch (err) {
    showToast(err.message);
  }
}

async function loadReasons() {
  try {
    state.reasons = await api('/admin/reviews/reasons');
  } catch (_) {
    state.reasons = [
      { code: 'R01', label: '联系方式缺失/无效' }, { code: 'R02', label: '内容不完整' },
      { code: 'R03', label: '分类/区域错误' }, { code: 'R04', label: '图片不合规' },
      { code: 'R05', label: '重复发布/刷屏' }, { code: 'R06', label: '虚假/夸大/无法核实' },
      { code: 'R07', label: '涉嫌押金/培训费/黑中介' }, { code: 'R08', label: '违法违规/敏感内容' },
      { code: 'R09', label: '广告法违规' }, { code: 'R10', label: '其他' }
    ];
  }
  const select = $('#reject-reason');
  if (select) {
    select.innerHTML = state.reasons.map(reason => `<option value="${escapeHtml(reason.code)}">${escapeHtml(reason.code)} ${escapeHtml(reason.label)}</option>`).join('');
  }
}

function formatTime(value) {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.valueOf())) return value;
  return date.toLocaleString('zh-CN', { hour12: false });
}

function empty(text) {
  return `<div class="empty">${escapeHtml(text)}</div>`;
}

async function loadPending() {
  try {
    const data = await api('/admin/reviews/pending?page=1&pageSize=50');
    const list = data.list || [];
    $('#pending-list').innerHTML = list.length ? list.map(item => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(item.title)}</div>
            <div class="row-meta">${escapeHtml(item.categoryName)} · ${escapeHtml(item.siteName)} · ${escapeHtml(item.contactName)} ${escapeHtml(item.contactPhone)} · ${formatTime(item.createdAt)}</div>
          </div>
          <span class="status PENDING">待审核</span>
        </div>
        <div class="row-content">${escapeHtml((item.content || '').slice(0, 160))}${(item.content || '').length > 160 ? '…' : ''}</div>
        <div class="row-actions">
          <button class="primary" data-action="review" data-id="${item.id}">审核</button>
        </div>
      </div>
    `).join('') : empty('暂无待审核信息');
  } catch (err) {
    $('#pending-list').innerHTML = empty(err.message);
  }
}

async function openReview(id) {
  try {
    const detail = await api(`/admin/reviews/${id}`);
    state.currentReviewId = id;
    const item = detail.item;
    let extra = {};
    try { extra = JSON.parse(item.extraData || '{}'); } catch (_) {}
    let images = [];
    try { images = JSON.parse(item.imagesJson || '[]'); } catch (_) {}
    $('#detail-body').innerHTML = `
      <div class="detail-grid">
        <div class="k">标题</div><div>${escapeHtml(item.title)}</div>
        <div class="k">分类 / 站点</div><div>${escapeHtml(item.categoryName)} / ${escapeHtml(item.siteName)}</div>
        <div class="k">发布人</div><div>${escapeHtml(item.nickname)}（${escapeHtml(item.openid)}）</div>
        <div class="k">联系人</div><div>${escapeHtml(item.contactName)} · ${escapeHtml(item.contactPhone)}</div>
        <div class="k">提交时间</div><div>${formatTime(item.createdAt)}</div>
        <div class="k">当前状态</div><div><span class="status ${escapeHtml(item.status)}">${escapeHtml(item.status)}</span></div>
        <div class="k">机器审核</div><div>${escapeHtml(item.securityStatus || 'UNKNOWN')}</div>
        <div class="k">驳回记录</div><div>${escapeHtml(item.reviewReason || '-')}</div>
      </div>
      <div class="detail-content">${escapeHtml(item.content)}</div>
      ${images.length ? `<div class="detail-images">${images.map(url => `<img src="${escapeHtml(url)}" alt="信息图片" />`).join('')}</div>` : ''}
      <div class="detail-content">${escapeHtml(JSON.stringify(extra, null, 2))}</div>
      <div class="row-meta">审核记录：${(detail.reviews || []).map(review => `${escapeHtml(review.actionType)} ${escapeHtml(review.reasonCode || '')} ${escapeHtml(review.adminName)}`).join('；') || '暂无'}</div>
    `;
    $('#detail-modal').classList.remove('hidden');
  } catch (err) {
    showToast(err.message);
  }
}

async function approveCurrent() {
  if (!state.currentReviewId) return;
  try {
    await api(`/admin/reviews/${state.currentReviewId}/approve`, { method: 'POST', body: { note: $('#review-note').value.trim() } });
    closeDetail();
    showToast('已通过审核');
    await Promise.all([loadPending(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

async function rejectCurrent() {
  if (!state.currentReviewId) return;
  const reasonCode = $('#reject-reason').value;
  if (!reasonCode) { showToast('请选择驳回理由'); return; }
  try {
    await api(`/admin/reviews/${state.currentReviewId}/reject`, { method: 'POST', body: { reasonCode, note: $('#review-note').value.trim() } });
    closeDetail();
    showToast('已驳回');
    await Promise.all([loadPending(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

function closeDetail() {
  $('#detail-modal').classList.add('hidden');
  state.currentReviewId = null;
  $('#review-note').value = '';
}

async function loadContentOptions() {
  try {
    const [categories, sites] = await Promise.all([api('/categories'), api('/sites')]);
    state.categories = categories;
    state.sites = sites;
    const cat = $('#post-category');
    if (cat) cat.innerHTML = categories.map(item => `<option value="${item.id}">${escapeHtml(item.name)}</option>`).join('');
    const fieldCat = $('#field-category');
    if (fieldCat && !fieldCat.options.length) fieldCat.innerHTML = categories.map(item => `<option value="${item.id}">${escapeHtml(item.name)}</option>`).join('');
    const site = $('#post-site');
    if (site) {
      const levelTwo = sites.filter(item => item.level === 2);
      const options = sites.filter(item => item.level === 2 || item.level === 3).map(item => {
        const parent = item.level === 3 ? levelTwo.find(p => String(p.id) === String(item.parentId)) : null;
        return `<option value="${item.id}">${escapeHtml(parent ? `${parent.name} / ${item.name}` : item.name)}</option>`;
      });
      site.innerHTML = options.join('');
    }
  } catch (err) { showToast(err.message); }
}

function resetPostForm(clear = true) {
  state.editingPostId = null;
  if (clear) {
    $('#post-id').value = '';
    $('#post-title').value = '';
    $('#post-content').value = '';
    $('#post-contact-name').value = '';
    $('#post-contact-phone').value = '';
    $('#post-address').value = '';
    $('#post-images').value = '';
    $('#post-video').value = '';
    $('#post-extra').value = '{}';
    $('#post-format').value = 'PLAIN';
    if (state.categories.length) $('#post-category').value = state.categories[0].id;
    if (state.sites.length) {
      const first = state.sites.find(item => item.level === 2) || state.sites[0];
      $('#post-site').value = first.id;
    }
  }
  $('#post-form-title').textContent = '新增发布';
  $('#save-post').textContent = '保存发布';
}

async function loadAdminPosts() {
  try {
    await loadContentOptions();
    const list = await api('/admin/posts');
    $('#admin-posts').innerHTML = list.length ? list.map(item => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(item.title)}</div>
            <div class="row-meta">${escapeHtml(item.categoryName)} · ${escapeHtml(item.siteName)} · ${escapeHtml(item.nickname || '')} · ${formatTime(item.createdAt)}</div>
            <div class="row-meta">联系电话：${escapeHtml(item.contactPhone || '-')} · 地址：${escapeHtml(item.addressText || '-')}</div>
          </div>
          <div><span class="status ${escapeHtml(item.status)}">${escapeHtml(item.status)}</span><span class="status ${escapeHtml(item.securityStatus)}">${escapeHtml(item.securityStatus)}</span></div>
        </div>
        <div class="row-actions">
          <button class="primary" data-action="admin-post-edit" data-id="${item.id}">编辑</button>
          <button data-action="admin-post-refresh" data-id="${item.id}" ${item.status !== 'PUBLISHED' ? 'disabled' : ''}>刷新</button>
          <button data-action="${item.isPinned ? 'admin-post-unpin' : 'admin-post-pin'}" data-id="${item.id}" ${item.status !== 'PUBLISHED' ? 'disabled' : ''}>${item.isPinned ? '取消置顶' : '置顶30天'}</button>
          <button class="danger" data-action="admin-post-delete" data-id="${item.id}">删除</button>
        </div>
      </div>
    `).join('') : empty('暂无内容');
  } catch (err) { $('#admin-posts').innerHTML = empty(err.message); }
}

async function editAdminPost(id) {
  try {
    const item = await api(`/admin/posts/${id}`);
    state.editingPostId = id;
    $('#post-id').value = id;
    $('#post-category').value = item.categoryId;
    $('#post-site').value = item.siteId;
    $('#post-title').value = item.title || '';
    $('#post-content').value = item.content || '';
    $('#post-format').value = item.contentFormat || 'PLAIN';
    $('#post-contact-name').value = item.contactName || '';
    $('#post-contact-phone').value = item.contactPhone || '';
    $('#post-address').value = item.addressText || '';
    let images = [];
    try { images = JSON.parse(item.imagesJson || '[]'); } catch (_) { images = []; }
    $('#post-images').value = images.join(',');
    $('#post-video').value = item.videoUrl || '';
    $('#post-extra').value = item.extraData || '{}';
    $('#post-form-title').textContent = `编辑：${item.title}`;
    $('#save-post').textContent = '保存修改';
    $('#tab-content').scrollIntoView({ behavior: 'smooth' });
  } catch (err) { showToast(err.message); }
}

async function saveAdminPost() {
  const categoryId = Number($('#post-category').value);
  const siteId = Number($('#post-site').value);
  const title = $('#post-title').value.trim();
  const content = $('#post-content').value.trim();
  const contactPhone = $('#post-contact-phone').value.trim();
  const contactName = $('#post-contact-name').value.trim();
  const addressText = $('#post-address').value.trim();
  if (!categoryId || !siteId || !content) { showToast('请填写分类、站点、正文'); return; }
  let extraData = $('#post-extra').value.trim() || '{}';
  try { JSON.parse(extraData); } catch (_) { showToast('扩展数据必须是合法 JSON'); return; }
  const images = $('#post-images').value.split(',').map(item => item.trim()).filter(Boolean);
  const body = {
    siteId, categoryId, title, content, contentFormat: $('#post-format').value,
    contactName: contactName || '未填写', contactPhone, addressText,
    imagesJson: JSON.stringify(images), videoUrl: $('#post-video').value.trim() || null, extraData
  };
  try {
    if (state.editingPostId) await api(`/admin/posts/${state.editingPostId}`, { method: 'PUT', body });
    else await api('/admin/posts', { method: 'POST', body });
    showToast(state.editingPostId ? '已保存修改' : '已发布');
    resetPostForm();
    await loadAdminPosts();
  } catch (err) { showToast(err.message); }
}

async function bulkApproveMachinePassed() {
  if (!confirm('将通过所有“待审核且机器审核 PASS、作者已绑定手机号”的信息，确认？')) return;
  try {
    const result = await api('/admin/posts/approve-machine-passed', { method: 'POST' });
    showToast(`通过 ${result.approved} 条，跳过 ${result.skipped} 条`);
    await loadAdminPosts();
  } catch (err) { showToast(err.message); }
}

async function pinAdminPost(id) {
  try { await api(`/admin/posts/${id}/pin`, { method: 'POST', body: { days: 30 } }); showToast('已置顶 30 天'); await loadAdminPosts(); }
  catch (err) { showToast(err.message); }
}

async function unpinAdminPost(id) {
  try { await api(`/admin/posts/${id}/pin`, { method: 'DELETE' }); showToast('已取消置顶'); await loadAdminPosts(); }
  catch (err) { showToast(err.message); }
}

async function refreshAdminPost(id) {
  try { await api(`/admin/posts/${id}/refresh`, { method: 'POST' }); showToast('已刷新，前台排序已更新'); await loadAdminPosts(); }
  catch (err) { showToast(err.message); }
}

async function deleteAdminPost(id) {
  if (!confirm('确定删除这条信息？删除后首页和我的发布都会移除。')) return;
  try {
    await api(`/admin/posts/${id}`, { method: 'DELETE' });
    showToast('已删除');
    await loadAdminPosts();
  } catch (err) { showToast(err.message); }
}

async function loadCategoryFields() {
  try {
    await loadContentOptions();
    const categoryId = $('#field-category').value;
    if (!categoryId) return;
    const fields = await api(`/admin/category-fields?categoryId=${encodeURIComponent(categoryId)}`);
    $('#fields-list').innerHTML = fields.length ? fields.map(field => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(field.label)} <span class="status">${escapeHtml(field.key)}</span></div>
            <div class="row-meta">类型：${escapeHtml(field.fieldType)} · 排序：${field.sortOrder} · ${field.required ? '必填' : '选填'} · ${field.enabled ? '启用' : '停用'}</div>
          </div>
          <div><button class="primary" data-action="field-edit" data-id="${field.id}">编辑</button> <button class="danger" data-action="field-delete" data-id="${field.id}">删除</button></div>
        </div>
        <div class="row-meta">选项：${escapeHtml((field.options || []).join(' / ') || '-')} · 提示：${escapeHtml(field.placeholder || '-')}</div>
      </div>
    `).join('') : empty('该分类还没有字段');
  } catch (err) { $('#fields-list').innerHTML = empty(err.message); }
}

function clearFieldForm() {
  state.editingFieldId = null;
  $('#field-id').value = '';
  $('#field-key').value = '';
  $('#field-label').value = '';
  $('#field-type').value = 'TEXT';
  $('#field-sort').value = '10';
  $('#field-options').value = '';
  $('#field-placeholder').value = '';
  $('#field-required').checked = false;
  $('#field-enabled').checked = true;
  $('#field-form-title').textContent = '新增字段';
  $('#save-field').textContent = '保存字段';
}

function editField(field) {
  state.editingFieldId = field.id;
  $('#field-id').value = field.id;
  $('#field-key').value = field.key;
  $('#field-label').value = field.label;
  $('#field-type').value = field.fieldType;
  $('#field-sort').value = field.sortOrder;
  $('#field-options').value = (field.options || []).join(',');
  $('#field-placeholder').value = field.placeholder || '';
  $('#field-required').checked = field.required;
  $('#field-enabled').checked = field.enabled;
  $('#field-form-title').textContent = `编辑字段：${field.label}`;
  $('#save-field').textContent = '保存修改';
  $('#tab-fields').scrollIntoView({ behavior: 'smooth' });
}

async function saveField() {
  const categoryId = Number($('#field-category').value);
  const fieldKey = $('#field-key').value.trim();
  const label = $('#field-label').value.trim();
  const fieldType = $('#field-type').value;
  const options = $('#field-options').value.split(',').map(item => item.trim()).filter(Boolean);
  if (!categoryId || !fieldKey || !label) { showToast('请填写分类、字段标识、字段名称'); return; }
  if (!/^[A-Za-z][A-Za-z0-9_]{1,39}$/.test(fieldKey)) { showToast('字段标识必须以字母开头，2-40 位'); return; }
  if (fieldType === 'SELECT' && !options.length) { showToast('下拉字段请填写选项'); return; }
  const body = { categoryId, fieldKey, label, fieldType, required: $('#field-required').checked, enabled: $('#field-enabled').checked, placeholder: $('#field-placeholder').value.trim(), options, sortOrder: Number($('#field-sort').value) || 0 };
  try {
    if (state.editingFieldId) await api(`/admin/category-fields/${state.editingFieldId}`, { method: 'PUT', body });
    else await api('/admin/category-fields', { method: 'POST', body });
    showToast(state.editingFieldId ? '字段已修改' : '字段已新增');
    clearFieldForm();
    await loadCategoryFields();
  } catch (err) { showToast(err.message); }
}

async function deleteField(id) {
  if (!confirm('确定删除这个字段？已经填写过该字段的信息不会自动清空。')) return;
  try {
    await api(`/admin/category-fields/${id}`, { method: 'DELETE' });
    showToast('字段已删除');
    await loadCategoryFields();
  } catch (err) { showToast(err.message); }
}

async function loadReports() {
  try {
    const list = await api('/admin/reports?status=PENDING');
    $('#reports-list').innerHTML = list.length ? list.map(item => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(item.title)}</div>
            <div class="row-meta">举报原因：${escapeHtml(item.reason)} · 举报人：${escapeHtml(item.nickname)} · ${formatTime(item.createdAt)}</div>
          </div>
          <span class="status PENDING">待处理</span>
        </div>
        <div class="row-content">${escapeHtml(item.description || '无补充说明')}</div>
        <div class="row-actions">
          <button class="danger" data-action="report-offline" data-id="${item.id}">核实下架</button>
          <button class="ghost" data-action="report-dismiss" data-id="${item.id}">驳回举报</button>
        </div>
      </div>
    `).join('') : empty('暂无待处理举报');
  } catch (err) { $('#reports-list').innerHTML = empty(err.message); }
}

async function resolveReport(id, action) {
  const note = prompt(action === 'OFFLINE' ? '填写下架说明（可选）' : '填写驳回说明（可选）') || '';
  try {
    await api(`/admin/reports/${id}/resolve`, { method: 'POST', body: { action, note } });
    showToast('举报已处理');
    await Promise.all([loadReports(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

async function loadAppeals() {
  try {
    const list = await api('/admin/appeals?status=PENDING');
    $('#appeals-list').innerHTML = list.length ? list.map(item => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(item.title)}</div>
            <div class="row-meta">申请人：${escapeHtml(item.nickname)} · ${formatTime(item.createdAt)}</div>
          </div>
          <span class="status PENDING">待处理</span>
        </div>
        <div class="row-content">${escapeHtml(item.reason)}</div>
        <div class="row-actions">
          <button class="primary" data-action="appeal-approve" data-id="${item.id}">申诉通过</button>
          <button class="danger" data-action="appeal-reject" data-id="${item.id}">维持驳回</button>
        </div>
      </div>
    `).join('') : empty('暂无待处理申诉');
  } catch (err) { $('#appeals-list').innerHTML = empty(err.message); }
}

async function resolveAppeal(id, approved) {
  const note = prompt(approved ? '填写通过说明（可选）' : '填写维持驳回说明（可选）') || '';
  try {
    await api(`/admin/appeals/${id}/resolve`, { method: 'POST', body: { approved, note } });
    showToast(approved ? '申诉已通过' : '已维持驳回');
    await Promise.all([loadAppeals(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

async function loadCertifications() {
  try {
    const list = await api('/admin/certifications?status=PENDING');
    $('#certifications-list').innerHTML = list.length ? list.map(item => {
      const typeLabel = item.type === 'FACTORY' ? '工厂认证' : item.type === 'ENTERPRISE' ? '企业认证' : '实名认证';
      const subject = item.factoryName || item.companyName || item.realName || '';
      const docs = [item.idFrontUrl, item.idBackUrl, item.licenseUrl].filter(Boolean);
      return `
        <div class="row">
          <div class="row-head">
            <div>
              <div class="row-title">${escapeHtml(typeLabel)} · ${escapeHtml(subject)}</div>
              <div class="row-meta">用户：${escapeHtml(item.nickname)}（${escapeHtml(item.openid)}） · ${escapeHtml(item.contactPhone || '')} · ${formatTime(item.createdAt)}</div>
            </div>
            <span class="status PENDING">待审核</span>
          </div>
          <div class="row-content">${escapeHtml(item.factoryAddress || '')}${item.creditCode ? `<br/>信用代码：${escapeHtml(item.creditCode)}` : ''}${item.legalPerson ? `<br/>法人/联系人：${escapeHtml(item.legalPerson)}` : ''}</div>
          ${docs.length ? `<div class="detail-images">${docs.map(url => `<img src="${escapeHtml(url)}" alt="认证材料" />`).join('')}</div>` : ''}
          <div class="row-actions">
            <button class="primary" data-action="cert-approve" data-id="${item.id}">通过</button>
            <button class="danger" data-action="cert-reject" data-id="${item.id}">驳回</button>
          </div>
        </div>`;
    }).join('') : empty('暂无待审核认证');
    $('#badge-certifications').textContent = list.length || '';
  } catch (err) { $('#certifications-list').innerHTML = empty(err.message); }
}

async function reviewCertification(id, approved) {
  const note = prompt(approved ? '填写通过说明（可选）' : '填写驳回原因（必填）') || '';
  if (!approved && !note.trim()) { showToast('请填写驳回原因'); return; }
  try {
    await api(`/admin/certifications/${id}/review`, { method: 'POST', body: { approved, note } });
    showToast(approved ? '认证已通过' : '认证已驳回');
    await Promise.all([loadCertifications(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

async function loadSpot() {
  try {
    const [candidates, history] = await Promise.all([
      api('/admin/spot-checks/candidates?limit=10'),
      api('/admin/spot-checks/history?limit=10')
    ]);
    $('#spot-list').innerHTML = candidates.length ? candidates.map(item => `
      <div class="row">
        <div class="row-head">
          <div>
            <div class="row-title">${escapeHtml(item.title)}</div>
            <div class="row-meta">${escapeHtml(item.categoryName)} · ${escapeHtml(item.siteName)} · ${escapeHtml(item.contactName)} ${escapeHtml(item.contactPhone)}</div>
          </div>
        </div>
        <div class="row-actions">
          <button class="primary" data-action="spot-pass" data-id="${item.id}">合格</button>
          <button class="danger" data-action="spot-fail" data-id="${item.id}">不合格，下架</button>
        </div>
      </div>
    `).join('') : empty('暂无可抽查信息');
    $('#spot-history').innerHTML = history.length ? history.map(item => `
      <div class="row">
        <div class="row-head">
          <div class="row-title">${escapeHtml(item.title)}</div>
          <span class="status ${escapeHtml(item.result)}">${escapeHtml(item.result)}</span>
        </div>
        <div class="row-meta">${escapeHtml(item.adminName)} · ${formatTime(item.createdAt)} · ${escapeHtml(item.note || '')}</div>
      </div>
    `).join('') : empty('暂无抽查记录');
  } catch (err) {
    $('#spot-list').innerHTML = empty(err.message);
  }
}

async function markSpot(id, result) {
  const note = prompt(result === 'FAIL' ? '填写不合格原因' : '填写抽查备注（可选）') || '';
  try {
    await api('/admin/spot-checks', { method: 'POST', body: { postId: id, result, note } });
    showToast('抽查已记录');
    await Promise.all([loadSpot(), loadStats()]);
  } catch (err) { showToast(err.message); }
}

async function loadAudit() {
  try {
    const list = await api('/admin/audit-logs');
    $('#audit-list').innerHTML = list.length ? list.map(item => `
      <div class="row">
        <div class="row-head">
          <div class="row-title">${escapeHtml(item.action)}</div>
          <div class="row-meta">${formatTime(item.createdAt)}</div>
        </div>
        <div class="row-meta">操作人：${escapeHtml(item.actorName)} · 对象：${escapeHtml(item.targetType)} #${item.targetId}</div>
      </div>
    `).join('') : empty('暂无审计日志');
  } catch (err) { $('#audit-list').innerHTML = empty(err.message); }
}

document.addEventListener('DOMContentLoaded', () => {
  $('#login-form').addEventListener('submit', login);
  $('#logout').addEventListener('click', () => logout(true));
  $$('.tabs button').forEach(button => button.addEventListener('click', () => switchTab(button.dataset.tab)));
  $('#refresh-pending').addEventListener('click', loadPending);
  $('#refresh-reports').addEventListener('click', loadReports);
  $('#refresh-appeals').addEventListener('click', loadAppeals);
  $('#refresh-certifications').addEventListener('click', loadCertifications);
  $('#refresh-spot').addEventListener('click', loadSpot);
  $('#refresh-audit').addEventListener('click', loadAudit);
  $('#refresh-content').addEventListener('click', loadAdminPosts);
  $('#bulk-approve').addEventListener('click', bulkApproveMachinePassed);
  $('#new-post').addEventListener('click', () => resetPostForm());
  $('#cancel-post').addEventListener('click', () => resetPostForm());
  $('#save-post').addEventListener('click', saveAdminPost);
  $('#refresh-fields').addEventListener('click', loadCategoryFields);
  $('#field-category').addEventListener('change', loadCategoryFields);
  $('#save-field').addEventListener('click', saveField);
  $('#clear-field').addEventListener('click', clearFieldForm);
  $('#close-detail').addEventListener('click', closeDetail);
  $('#approve-btn').addEventListener('click', approveCurrent);
  $('#reject-btn').addEventListener('click', rejectCurrent);
  $('#detail-modal').addEventListener('click', event => { if (event.target.id === 'detail-modal') closeDetail(); });
  document.addEventListener('click', event => {
    const button = event.target.closest('[data-action]');
    if (!button) return;
    const id = Number(button.dataset.id);
    if (button.dataset.action === 'review') openReview(id);
    if (button.dataset.action === 'admin-post-edit') editAdminPost(id);
    if (button.dataset.action === 'admin-post-delete') deleteAdminPost(id);
    if (button.dataset.action === 'admin-post-pin') pinAdminPost(id);
    if (button.dataset.action === 'admin-post-unpin') unpinAdminPost(id);
    if (button.dataset.action === 'admin-post-refresh') refreshAdminPost(id);
    if (button.dataset.action === 'field-edit') { const field = state.editingFieldId; api(`/admin/category-fields?categoryId=${encodeURIComponent($('#field-category').value)}`).then(list => { const item = list.find(x => String(x.id) === String(id)); if (item) editField(item); }); }
    if (button.dataset.action === 'field-delete') deleteField(id);
    if (button.dataset.action === 'report-offline') resolveReport(id, 'OFFLINE');
    if (button.dataset.action === 'report-dismiss') resolveReport(id, 'DISMISS');
    if (button.dataset.action === 'appeal-approve') resolveAppeal(id, true);
    if (button.dataset.action === 'cert-approve') reviewCertification(id, true);
    if (button.dataset.action === 'cert-reject') reviewCertification(id, false);
    if (button.dataset.action === 'appeal-reject') resolveAppeal(id, false);
    if (button.dataset.action === 'spot-pass') markSpot(id, 'PASS');
    if (button.dataset.action === 'spot-fail') markSpot(id, 'FAIL');
  });
  if (state.token) {
    showApp();
    loadAll();
  } else {
    showLogin();
  }
});
