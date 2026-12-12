import { api, AuthUser } from '../../services/api'
import { getToken, saveSession } from '../../services/session'
import { API_ENV } from '../../config/api'

function wechatLogin(): Promise<string> {
  return new Promise((resolve, reject) => {
    wx.login({
      success: result => result.code ? resolve(result.code) : reject(new Error('登录未返回凭证')),
      fail: () => reject(new Error('登录失败，请重试'))
    })
  })
}

Page({
  data: {
    agreed: false,
    loading: false,
    step: 'login' as 'login' | 'phone',
    user: {} as AuthUser,
    error: '',
    isDev: API_ENV !== 'production'
  },
  onLoad(query: { bind?: string } = {}) {
    if (query.bind === '1' && getToken()) {
      this.setData({ step: 'phone' })
      return
    }
    if (getToken()) this.finish()
  },
  toggleAgree() {
    this.setData({ agreed: !this.data.agreed })
  },
  openAgreement(event: WechatMiniprogram.TouchEvent) {
    const type = event.currentTarget.dataset.type === 'privacy' ? 'privacy' : 'user'
    wx.navigateTo({ url: `/pages/agreement/index?type=${type}` })
  },
  login() {
    if (this.data.loading) return
    if (!this.data.agreed) {
      this.setData({ error: '请先阅读并同意《用户服务协议》和《隐私政策》' })
      return
    }
    this.setData({ loading: true, error: '' })
    wechatLogin()
      .then(code => api.login(code))
      .then(result => {
        saveSession(result.token, result.user)
        if (result.needPhone) {
          this.setData({ step: 'phone', user: result.user, loading: false })
        } else {
          this.finish()
        }
      })
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '登录失败，请重试' }))
  },
  onGetPhone(event: any) {
    if (this.data.loading) return
    const code = event?.detail?.code
    this.setData({ loading: true, error: '' })
    api.bindPhone(code || '')
      .then(user => {
        saveSession(getToken(), user)
        this.finish()
      })
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '手机号绑定失败，可稍后绑定' }))
  },
  skipPhone() {
    this.finish()
  },
  finish() {
    const pages = getCurrentPages()
    if (pages.length > 1) {
      wx.navigateBack({ delta: 1 })
    } else {
      wx.switchTab({ url: '/pages/profile/index' })
    }
  }
})
