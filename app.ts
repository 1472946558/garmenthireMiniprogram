import { API_BASE_URL } from './config/api'

App<IAppOption>({
  globalData: {
    apiBaseUrl: API_BASE_URL,
    selectedSiteId: '2',
    selectedSiteName: '海珠区'
  },
  onLaunch() {
    const storedSite = wx.getStorageSync('selectedSite') as { id: string; name: string } | undefined
    if (storedSite?.name) {
      this.globalData.selectedSiteId = storedSite.id
      this.globalData.selectedSiteName = storedSite.name
    }
  }
})

export interface IAppOption {
  globalData: {
    apiBaseUrl: string
    selectedSiteId: string
    selectedSiteName: string
  }
}
