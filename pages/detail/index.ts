import { api, CategoryField, PostSummary } from '../../services/api'
import { ensureLogin, getToken, getUser } from '../../services/session'
import { parseCertBadges } from '../../services/cert-badges'
import { MONETIZATION_ENABLED } from '../../config/features'

type DetailField = { label: string; value: string }

const FIELD_KEYS: Record<string, Array<{ key: string; label: string }>> = {
  RECRUIT: [{ key: 'jobPosition', label: '招聘职位' }, { key: 'jobCount', label: '招聘人数' }, { key: 'salary', label: '工资待遇' }],
  RENT_TRANSFER: [{ key: 'transferType', label: '转让类型' }, { key: 'area', label: '面积' }, { key: 'price', label: '价格' }],
  OUTSOURCE: [{ key: 'garmentType', label: '外发品类' }, { key: 'process', label: '加工工序' }, { key: 'quantity', label: '加工数量' }, { key: 'unitPrice', label: '加工单价' }, { key: 'deliveryDate', label: '交货时间' }],
  SOURCE: [{ key: 'sourceType', label: '货源品类' }, { key: 'demandQuantity', label: '需求数量' }, { key: 'priceRequirement', label: '价格要求' }],
  RESUME: [{ key: 'resumeName', label: '姓名' }, { key: 'age', label: '年龄' }, { key: 'gender', label: '性别' }, { key: 'jobSeeking', label: '求职工种' }, { key: 'expectedLocation', label: '期望地点' }, { key: 'experience', label: '工作经验' }],
  PROMOTION: [{ key: 'merchantName', label: '商家名称' }, { key: 'service', label: '经营服务' }]
}

Page({
  data: { monetizationEnabled: MONETIZATION_ENABLED, post: {} as PostSummary, postId: '', isOwner: false, currentUserId: '', expireLabel: '', statusLabel: '', isPreview: false, timeLabel: '', certBadgeList: [] as ReturnType<typeof parseCertBadges>, detailFields: [] as DetailField[], images: [] as string[], serviceWechatId: 'fuzhuangxinxi', serviceWechatQr: '/assets/service-wechat-qr.jpg', serviceWechatPoster: '/assets/service-wechat-poster.jpg', showWechatModal: false, loading: true, error: '' },
  lastToken: '',
  onLoad(query: { id?: string }) {
    this.lastToken = getToken()
    this.setData({ postId: query.id || '', currentUserId: getUser()?.id || '' })
    this.load()
  },
  onShow() {
    const token = getToken()
    if (token !== this.lastToken) {
      this.lastToken = token
      this.setData({ currentUserId: getUser()?.id || '' })
      this.load()
    }
  },
  load() {
    if (!this.data.postId) return this.setData({ loading: false, error: '信息编号缺失' })
    this.setData({ loading: true, error: '' })
    api.postDetail(this.data.postId).then(post => {
      const fieldsPromise = api.categoryFields(String(post.categoryId)).catch(() => [] as CategoryField[])
      return Promise.all([Promise.resolve(post), api.publicConfig(), fieldsPromise])
    }).then(([post, config, fieldDefs]) => {
      const extra = this.parseExtra(post.extraData)
      const keys = fieldDefs.length
        ? fieldDefs.map(field => ({ key: field.key, label: field.label }))
        : (FIELD_KEYS[post.categoryCode] || [])
      const fields = keys.map(item => ({ label: item.label, value: String(extra[item.key] || '') })).filter(item => item.value.trim())
      const images = Array.isArray(post.images) && post.images.length ? post.images.filter(item => typeof item === 'string') : (Array.isArray(extra.images) ? extra.images.filter(item => typeof item === 'string') : [])
      const expireLabel = post.expireAt ? this.formatDate(post.expireAt) : ''
      const isOwner = Boolean(getUser()?.id && String(getUser()?.id) === String(post.userId))
      const status = post.status || 'PUBLISHED'
      const isPreview = isOwner && status !== 'PUBLISHED'
      const statusLabel = this.statusLabel(status)
      const timeLabel = post.publishedAt ? this.formatDate(post.publishedAt) : (post.createdAt ? this.formatDate(post.createdAt) : '')
      if (isPreview) wx.hideShareMenu(); else wx.showShareMenu({ withShareTicket: true })
      this.setData({ post, isOwner, expireLabel, statusLabel, isPreview, timeLabel, certBadgeList: parseCertBadges(post.certBadges), detailFields: fields, images, serviceWechatId: config.serviceWechatId || 'fuzhuangxinxi', serviceWechatQr: config.serviceWechatPoster || config.serviceWechatQrPath || '/assets/service-wechat-poster.jpg', serviceWechatPoster: config.serviceWechatPoster || '/assets/service-wechat-poster.jpg', loading: false })
    }).catch(error => this.setData({ loading: false, error: error?.message || '信息加载失败，点击重试' }))
  },
  parseExtra(raw: string): Record<string, any> { try { return raw ? JSON.parse(raw) : {} } catch (_) { return {} } },
  statusLabel(status: string) {
    const labels: Record<string, string> = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', REJECTED: '已驳回', OFFLINE: '已下架', EXPIRED: '已过期', APPEALING: '申诉中' }
    return labels[status] || status
  },
  formatDate(value: string) {
    const date = new Date(value)
    if (Number.isNaN(date.valueOf())) return value
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  },
  call() {
    if (!ensureLogin()) return
    const phone = this.data.post.contactPhone
    if (!phone || phone.includes('****')) { wx.showToast({ title: '请先登录查看完整电话', icon: 'none' }); return }
    wx.makePhoneCall({ phoneNumber: phone })
  },
  openPin() {
    if (!MONETIZATION_ENABLED) { wx.showToast({ title: '暂未开放在线支付', icon: 'none' }); return }
    if (!ensureLogin()) return
    if ((this.data.post.status || 'PUBLISHED') !== 'PUBLISHED') { wx.showToast({ title: '审核通过后可置顶', icon: 'none' }); return }
    wx.navigateTo({ url: `/pages/pin-purchase/index?postId=${this.data.postId}` })
  },
  onShareAppMessage() {
    const post = this.data.post
    return { title: post.title || '衣衣服装圈信息', path: `/pages/detail/index?id=${post.id}` }
  },
  onShareTimeline() {
    const post = this.data.post
    return { title: post.title || '衣衣服装圈信息', query: `id=${post.id}` }
  },
  openWechat() { this.setData({ showWechatModal: true }) },
  closeWechat() { this.setData({ showWechatModal: false }) },
  noop() {},
  copyWechat() { wx.setClipboardData({ data: this.data.serviceWechatId, success: () => wx.showToast({ title: '微信号已复制', icon: 'success' }) }) },
  saveQr() {
    wx.getImageInfo({
      src: this.data.serviceWechatQr,
      success: info => wx.saveImageToPhotosAlbum({ filePath: info.path, success: () => wx.showToast({ title: '二维码已保存', icon: 'success' }), fail: () => wx.showToast({ title: '请长按二维码保存', icon: 'none' }) }),
      fail: () => wx.showToast({ title: '请长按二维码保存', icon: 'none' })
    })
  },
  retry() { this.load() },
  toggleFavorite() {
    if (!ensureLogin()) return
    const post = this.data.post
    const request = post.isFavorited ? api.unfavorite(post.id) : api.favorite(post.id)
    request.then(result => this.setData({ 'post.isFavorited': result.favorited })).catch(() => wx.showToast({ title: '收藏失败', icon: 'none' }))
  },
  report() {
    if (!ensureLogin()) return
    const reasons = ['虚假招聘', '违法违规', '广告骚扰', '其他']
    wx.showActionSheet({ itemList: reasons, success: result => api.report({ postId: this.data.post.id, reason: reasons[result.tapIndex], clientRequestId: `report-${this.data.post.id}-${Date.now()}` }).then(() => wx.showToast({ title: '举报已提交', icon: 'success' })).catch(() => wx.showToast({ title: '举报失败', icon: 'none' })) })
  }
})
