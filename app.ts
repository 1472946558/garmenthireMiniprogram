App<IAppOption>({
  globalData: {
    apiBaseUrl: 'http://localhost:8080/api/v1',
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
