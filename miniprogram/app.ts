import { API_BASE_URL } from './config/api'
import type { AuthUser } from './services/session'
import { DEFAULT_SITE_ID, DEFAULT_SITE_NAME } from './config/site'

App<IAppOption>({
  globalData: {
    apiBaseUrl: API_BASE_URL,
    selectedSiteId: DEFAULT_SITE_ID,
    selectedSiteName: DEFAULT_SITE_NAME,
    token: '',
    user: null as AuthUser | null
  },
  onLaunch() {
    const storedSite = wx.getStorageSync('selectedSite') as { id: string; name: string } | undefined
    if (storedSite?.name) {
      this.globalData.selectedSiteId = storedSite.id
      this.globalData.selectedSiteName = storedSite.name
    }
    this.globalData.token = wx.getStorageSync('authToken') || ''
    this.globalData.user = wx.getStorageSync('authUser') || null
  }
})

export interface IAppOption {
  globalData: {
    apiBaseUrl: string
    selectedSiteId: string
    selectedSiteName: string
    token: string
    user: AuthUser | null
  }
}
