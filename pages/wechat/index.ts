import { api } from '../../services/api'

Page({
  data: { wechatId: 'fuzhuangxinxi', poster: '/assets/service-wechat-poster.jpg' },
  onLoad() {
    api.publicConfig().then(config => this.setData({
      wechatId: config.serviceWechatId,
      poster: config.serviceWechatPoster || '/assets/service-wechat-poster.jpg'
    })).catch(() => {})
  },
  savePoster() {
    wx.getImageInfo({
      src: this.data.poster,
      success: info => wx.saveImageToPhotosAlbum({
        filePath: info.path,
        success: () => wx.showToast({ title: '海报已保存', icon: 'success' }),
        fail: () => wx.showToast({ title: '请长按海报保存', icon: 'none' })
      }),
      fail: () => wx.showToast({ title: '请长按海报保存', icon: 'none' })
    })
  },

  copyWechat() {
    wx.setClipboardData({
      data: this.data.wechatId,
      success() {
        wx.showToast({ title: '微信号已复制', icon: 'success' })
      }
    })
  }
})
