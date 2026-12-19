import { api, AuthUser } from '../../services/api'
import { clearSession, ensureLogin, getToken, getUser, saveSession } from '../../services/session'
import { MONETIZATION_ENABLED } from '../../config/features'

Page({
  data: {
    monetizationEnabled: MONETIZATION_ENABLED,
    loggedIn: false,
    user: {} as AuthUser,
    nameLabel: '点击登录',
    phoneLabel: '登录后管理发布'
  },
  onShow() {
    this.refresh()
  },
  refresh() {
    const token = getToken()
    if (!token) {
      this.setData({ loggedIn: false, user: {}, nameLabel: '点击登录', phoneLabel: '登录后管理发布' })
      return
    }
    const cached = getUser()
    this.setData({ loggedIn: true, user: cached || {}, ...this.labels(cached || {} as AuthUser) })
    api.me()
      .then(user => {
        saveSession(token, user)
        this.setData({ loggedIn: true, user, ...this.labels(user) })
      })
      .catch(() => {
        if (!getToken()) this.setData({ loggedIn: false, user: {}, nameLabel: '点击登录', phoneLabel: '登录后管理发布' })
      })
  },
  labels(user: AuthUser) {
    return {
      nameLabel: user.nickname || '用户',
      phoneLabel: user.phone ? `已绑定 ${user.phone}` : '未绑定手机号'
    }
  },
  login() {
    wx.navigateTo({ url: '/pages/login/index' })
  },
  openProfile() {
    if (!this.data.loggedIn) this.login()
  },
  openWallet() {
    if (!MONETIZATION_ENABLED) return
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/wallet/index' })
  },
  openMyPosts() {
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/my-posts/index' })
  },
  openOrders() {
    if (!MONETIZATION_ENABLED) return
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/orders/index' })
  },
  openCertification() {
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/certification/index' })
  },
  openAgreement(event: WechatMiniprogram.TouchEvent) {
    const type = event.currentTarget.dataset.type === 'privacy' ? 'privacy' : 'user'
    wx.navigateTo({ url: `/pages/agreement/index?type=${type}` })
  },
  openPhoneBind() {
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/login/index?bind=1' })
  },
  openMerchant() {
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/merchant/index' })
  },
  openService() {
    wx.switchTab({ url: '/pages/wechat/index' })
  },
  logout() {
    wx.showModal({
      title: '退出登录',
      content: '退出后仍可浏览信息，发布、收藏和联系商家需要重新登录。',
      confirmText: '退出',
      success: result => {
        if (!result.confirm) return
        clearSession()
        this.setData({ loggedIn: false, user: {}, nameLabel: '点击登录', phoneLabel: '登录后管理发布' })
        wx.showToast({ title: '已退出', icon: 'success' })
      }
    })
  }
})
