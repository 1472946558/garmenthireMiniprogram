export interface AuthUser {
  id: string
  openid: string
  nickname?: string
  phone?: string
  avatarUrl?: string
  status?: string
  merchantRole?: string
}

const TOKEN_KEY = 'authToken'
const USER_KEY = 'authUser'

export function getToken(): string {
  try {
    const value = wx.getStorageSync(TOKEN_KEY)
    return typeof value === 'string' ? value : ''
  } catch (_) {
    return ''
  }
}

export function getUser(): AuthUser | null {
  try {
    const value = wx.getStorageSync(USER_KEY)
    return value && typeof value === 'object' ? value as AuthUser : null
  } catch (_) {
    return null
  }
}

export function saveSession(token: string, user: AuthUser): void {
  wx.setStorageSync(TOKEN_KEY, token || '')
  wx.setStorageSync(USER_KEY, user || null)
  syncApp()
}

export function clearSession(): void {
  wx.removeStorageSync(TOKEN_KEY)
  wx.removeStorageSync(USER_KEY)
  syncApp()
}

export function isLoggedIn(): boolean {
  return Boolean(getToken())
}

export function ensureLogin(): boolean {
  if (isLoggedIn()) return true
  wx.showModal({
    title: '请先登录',
    content: '登录后可以发布信息、收藏和联系商家。',
    confirmText: '去登录',
    cancelText: '先看看',
    success: result => {
      if (result.confirm) wx.navigateTo({ url: '/pages/login/index' })
    }
  })
  return false
}

function syncApp(): void {
  try {
    const app = getApp<IAppOption>()
    app.globalData.token = getToken()
    app.globalData.user = getUser()
  } catch (_) {
    // App may not be ready during early launch; storage remains the source of truth.
  }
}
