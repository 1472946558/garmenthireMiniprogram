import { api, WalletPackage } from '../../services/api'
import { API_ENV } from '../../config/api'
import { ensureLogin, getToken } from '../../services/session'
import { MONETIZATION_ENABLED } from '../../config/features'

Page({
  data: { monetizationEnabled: MONETIZATION_ENABLED, balance: 0, packages: [] as WalletPackage[], selectedCoins: 20, selectedAmountFen: 2000, selectedAmountLabel: '20.00', loading: true, paying: false, error: '' },
  onShow() {
    if (!MONETIZATION_ENABLED) return
    if (!getToken()) { ensureLogin(); return }
    this.load()
  },
  load() {
    this.setData({ loading: true, error: '' })
    Promise.all([api.walletBalance(), api.walletPackages()]).then(([balance, packages]) => {
      const displayPackages = packages.map(item => ({ ...item, amountLabel: this.formatAmount(item.amountFen) }))
      const first = displayPackages[0]
      this.setData({ balance: balance.balanceCoins, packages: displayPackages, selectedCoins: first?.coins || 20, selectedAmountFen: first?.amountFen || 2000, selectedAmountLabel: first?.amountLabel || '20.00', loading: false })
    }).catch(() => this.setData({ loading: false, error: '金币信息加载失败，请点击重试' }))
  },
  selectPackage(e: WechatMiniprogram.TouchEvent) {
    const item = this.data.packages[Number(e.currentTarget.dataset.index)]
    if (item) this.setData({ selectedCoins: item.coins, selectedAmountFen: item.amountFen, selectedAmountLabel: item.amountLabel || this.formatAmount(item.amountFen) })
  },
  recharge() {
    if (this.data.paying) return
    this.setData({ paying: true, error: '' })
    const idempotencyKey = `wallet-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
    api.createWalletRecharge({ coins: this.data.selectedCoins, idempotencyKey, paymentMode: API_ENV === 'local' ? 'TEST_SUCCESS' : 'WECHAT' }).then(order => {
      if (order.status === 'PAID') return wx.showModal({ title: '充值成功', content: `已到账 ${order.coins} 金币`, showCancel: false, success: () => this.load() })
      wx.showModal({ title: '订单已创建', content: `订单金额 ¥${(order.amountFen / 100).toFixed(2)}，待支付。正式微信支付参数配置后可调起支付。`, showCancel: false })
    }).catch(error => this.setData({ error: error.message || '充值订单创建失败，请稍后重试' })).finally(() => this.setData({ paying: false }))
  },
  formatAmount(amountFen: number) { return (amountFen / 100).toFixed(2) }
})
