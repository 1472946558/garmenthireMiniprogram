import { api, Category } from '../../services/api'
Page({
  data: { categories: [] as Category[] },
  onLoad() { api.categories().then(categories => this.setData({ categories })) },
  chooseCategory(e: WechatMiniprogram.TouchEvent) { wx.navigateTo({ url: `/pages/publish/index?categoryId=${e.currentTarget.dataset.id}&categoryCode=${e.currentTarget.dataset.code}` }) }
})
