import { api, PinConfig, PinStatus, PostSummary } from '../../services/api'
import { ensureLogin, getToken } from '../../services/session'
import { API_ENV } from '../../config/api'
import { MONETIZATION_ENABLED } from '../../config/features'

const EMPTY_CONFIG: PinConfig = { priceFen: 1000, dayHours: 24, intervalMinutes: 10, maxDays: 30, maxTotalDays: 60, shareTip: '置顶后信息排在前面；建议自行分享到朋友圈/微信群。平台不代发朋友圈/群推广。' }

Page({
  data: {
    monetizationEnabled: MONETIZATION_ENABLED,
    postId: '',
    post: {} as PostSummary,
    status: null as PinStatus | null,
    config: EMPTY_CONFIG,
    days: 1,
    maxDays: 30,
    priceLabel: '10',
    totalLabel: '10.00',
    expiryLabel: '',
    currentEndLabel: '',
    quickDays: [1, 7, 15, 30],
    loading: true,
    paying: false,
    error: '',
    success: false,
    successOrder: null as { orderNo: string; days: number; amountFen: number } | null,
    successAmountLabel: ''
  },
  lastToken: '',
  onLoad(query: { postId?: string }) {
    this.lastToken = getToken()
    if (!MONETIZATION_ENABLED) { this.setData({ loading: false }); return }
    this.setData({ postId: query.postId || '' })
    if (!ensureLogin()) return
    this.load()
  },
  onShow() {
    const token = getToken()
    if (this.data.postId && token && token !== this.lastToken) {
      this.lastToken = token
      this.load()
    }
  },
  load() {
    if (!this.data.postId) return this.setData({ loading: false, error: '缺少信息编号' })
    this.setData({ loading: true, error: '' })
    Promise.all([api.postDetail(this.data.postId), api.pinStatus(this.data.postId)])
      .then(([post, status]) => {
        const config = status.config || EMPTY_CONFIG
        const maxDays = Number(config.maxDays || 30)
        const days = Math.min(Math.max(1, this.data.days), maxDays)
        const quickDays = [1, 7, 15, 30].filter(day => day <= maxDays)
        this.setData({ post, status, config, maxDays, days, quickDays, loading: false })
        this.calc(days)
      })
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '置顶信息加载失败，请稍后重试' }))
  },
  calc(days: number) {
    const config = this.data.config
    const safeDays = Math.min(Math.max(1, days), Number(config.maxDays || 30))
    const price = Number(config.priceFen || 1000) / 100
    const base = this.data.status?.endAt ? Math.max(Date.now(), new Date(this.data.status.endAt).getTime()) : Date.now()
    const expiry = new Date(base + safeDays * Number(config.dayHours || 24) * 3600 * 1000)
    const currentEnd = this.data.status?.endAt ? this.formatDate(this.data.status.endAt) : ''
    this.setData({
      days: safeDays,
      priceLabel: String(price),
      totalLabel: (price * safeDays).toFixed(2),
      expiryLabel: this.formatDate(expiry.toISOString()),
      currentEndLabel: currentEnd
    })
  },
  onDaysChange(event: WechatMiniprogram.SliderChange) {
    this.calc(Number(event.detail.value))
  },
  selectDays(event: WechatMiniprogram.TouchEvent) {
    this.calc(Number(event.currentTarget.dataset.days))
  },
  pay() {
    if (!MONETIZATION_ENABLED) { wx.showToast({ title: '暂未开放在线支付', icon: 'none' }); return }
    if (this.data.paying) return
    if (!ensureLogin()) return
    this.setData({ paying: true, error: '' })
    const idempotencyKey = `pin-${this.data.postId}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
    api.createPinOrder({
      postId: Number(this.data.postId),
      days: this.data.days,
      idempotencyKey,
      paymentMode: API_ENV === 'local' ? 'TEST_SUCCESS' : 'WECHAT'
    }).then(order => {
      if (order.status === 'PAID') {
        this.setData({ success: true, successOrder: order, successAmountLabel: (order.amountFen / 100).toFixed(2), paying: false })
        this.load()
      } else {
        this.setData({ paying: false, error: '订单已创建，等待支付。正式微信支付参数配置后可调起支付。' })
      }
    }).catch((error: any) => this.setData({ paying: false, error: error?.message || '订单创建失败，请稍后重试' }))
  },
  goShare() {
    wx.navigateTo({ url: `/pages/detail/index?id=${this.data.postId}` })
  },
  closeSuccess() {
    wx.navigateBack({ delta: 1 })
  },
  retry() { this.load() },
  formatDate(value: string) {
    const date = new Date(value)
    if (Number.isNaN(date.valueOf())) return value
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
  }
})
