import { api, PinOrder } from '../../services/api'
import { ensureLogin, getToken } from '../../services/session'
import { MONETIZATION_ENABLED } from '../../config/features'

type OrderItem = PinOrder & { amountLabel: string; statusLabel: string; createdLabel: string; paidLabel: string; endLabel: string }

Page({
  data: { monetizationEnabled: MONETIZATION_ENABLED, orders: [] as OrderItem[], loading: true, error: '' },
  onShow() {
    if (!MONETIZATION_ENABLED) { this.setData({ loading: false }); return }
    if (!getToken()) {
      this.setData({ loading: false })
      ensureLogin()
      return
    }
    this.load()
  },
  load() {
    this.setData({ loading: true, error: '' })
    api.pinOrders()
      .then(orders => this.setData({ orders: orders.map(order => this.decorate(order)), loading: false }))
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '订单加载失败' }))
  },
  decorate(order: PinOrder): OrderItem {
    return {
      ...order,
      amountLabel: (order.amountFen / 100).toFixed(2),
      statusLabel: this.statusLabel(order.status),
      createdLabel: this.formatDate(order.createdAt || ''),
      paidLabel: this.formatDate(order.paidAt || ''),
      endLabel: this.formatDate(order.pinEndAt || '')
    }
  },
  statusLabel(status: string) {
    const labels: Record<string, string> = { CREATED: '待支付', PENDING: '待支付', PAID: '已支付', FAILED: '支付失败', REFUNDED: '已退款', CLOSED: '已关闭' }
    return labels[status] || status
  },
  formatDate(value: string) {
    if (!value) return '-'
    const date = new Date(value)
    if (Number.isNaN(date.valueOf())) return value
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
  },
  openPost(event: WechatMiniprogram.TouchEvent) {
    wx.navigateTo({ url: `/pages/detail/index?id=${event.currentTarget.dataset.id}` })
  },
  openPin(event: WechatMiniprogram.TouchEvent) {
    if (!MONETIZATION_ENABLED) return
    wx.navigateTo({ url: `/pages/pin-purchase/index?postId=${event.currentTarget.dataset.id}` })
  }
})
