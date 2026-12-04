import { api, PostSummary } from '../../services/api'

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
  data: { post: {} as PostSummary, postId: '', detailFields: [] as DetailField[], images: [] as string[], serviceWechatId: 'yangxianggen', serviceWechatQr: 'assets/service-wechat-qr.jpg', showWechatModal: false, loading: true, error: '' },
  onLoad(query: { id?: string }) {
    this.setData({ postId: query.id || '' })
    this.load()
  },
  load() {
    if (!this.data.postId) return this.setData({ loading: false, error: '信息编号缺失' })
    this.setData({ loading: true, error: '' })
    Promise.all([api.postDetail(this.data.postId), api.publicConfig()]).then(([post, config]) => {
      const extra = this.parseExtra(post.extraData)
      const fields = (FIELD_KEYS[post.categoryCode] || []).map(item => ({ label: item.label, value: String(extra[item.key] || '') })).filter(item => item.value.trim())
      const images = Array.isArray(extra.images) ? extra.images.filter(item => typeof item === 'string') : []
      this.setData({ post, detailFields: fields, images, serviceWechatId: config.serviceWechatId || 'yangxianggen', serviceWechatQr: config.serviceWechatQrPath || 'assets/service-wechat-qr.jpg', loading: false })
    }).catch(error => this.setData({ loading: false, error: error?.message || '信息加载失败，点击重试' }))
  },
  parseExtra(raw: string): Record<string, any> { try { return raw ? JSON.parse(raw) : {} } catch (_) { return {} } },
  call() { const phone = this.data.post.contactPhone; if (phone) wx.makePhoneCall({ phoneNumber: phone }); else wx.showToast({ title: '暂无公开电话', icon: 'none' }) },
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
    const post = this.data.post
    const request = post.isFavorited ? api.unfavorite(post.id) : api.favorite(post.id)
    request.then(result => this.setData({ 'post.isFavorited': result.favorited })).catch(() => wx.showToast({ title: '收藏失败', icon: 'none' }))
  },
  report() {
    const reasons = ['虚假招聘', '违法违规', '广告骚扰', '其他']
    wx.showActionSheet({ itemList: reasons, success: result => api.report({ postId: this.data.post.id, reason: reasons[result.tapIndex], clientRequestId: `report-${this.data.post.id}-${Date.now()}` }).then(() => wx.showToast({ title: '举报已提交', icon: 'success' })).catch(() => wx.showToast({ title: '举报失败', icon: 'none' })) })
  }
})
