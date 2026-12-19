import { api } from '../../services/api'
import { SERVICE_PHONE, SERVICE_WECHAT_ID, SERVICE_WECHAT_POSTER } from '../../config/service'

Page({
  data: { phone: SERVICE_PHONE, wechatId: SERVICE_WECHAT_ID, poster: SERVICE_WECHAT_POSTER },
  onLoad() {
    api.publicConfig().then(config => this.setData({
      wechatId: config.serviceWechatId || SERVICE_WECHAT_ID,
      poster: config.serviceWechatPoster || SERVICE_WECHAT_POSTER
    })).catch(() => {})
  },
  callPhone() {
    wx.makePhoneCall({ phoneNumber: this.data.phone, fail: () => wx.showToast({ title: '拨号已取消', icon: 'none' }) })
  },
  copyWechat() {
    wx.setClipboardData({ data: this.data.wechatId, success: () => wx.showToast({ title: '微信号已复制', icon: 'success' }) })
  }
})
