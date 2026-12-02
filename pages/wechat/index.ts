import { api } from '../../services/api'

Page({
  data: { wechatId: 'yangxianggen' },
  onLoad() { api.publicConfig().then(config => this.setData({ wechatId: config.serviceWechatId })).catch(() => {}) },

  copyWechat() {
    wx.setClipboardData({
      data: this.data.wechatId,
      success() {
        wx.showToast({ title: '微信号已复制', icon: 'success' })
      }
    })
  }
})
