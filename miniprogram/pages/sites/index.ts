import { api, Site } from '../../services/api'
import { buildSiteGroups, SiteGroup } from '../../services/sites'

Page({
  data: { siteGroups: [] as SiteGroup[] },
  onLoad() {
    api.sites().then(sites => this.setData({ siteGroups: buildSiteGroups(sites) })).catch(() => wx.showToast({ title: '站点加载失败', icon: 'none' }))
  },
  select(e: WechatMiniprogram.TouchEvent) {
    const site = e.currentTarget.dataset.site as Site
    const app = getApp<IAppOption>()
    app.globalData.selectedSiteId = site.id
    app.globalData.selectedSiteName = site.name
    wx.setStorageSync('selectedSite', { id: site.id, name: site.name })
    wx.navigateBack()
  }
})
