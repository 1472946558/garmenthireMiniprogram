import { api } from '../../services/api'

const DEFAULT_PHONE = '17771276945'
const DEFAULT_WECHAT_ID = 'fuzhuangxinxi'
const DEFAULT_POSTER = '/assets/service-wechat-poster.jpg'

Page({
  data: { phone: DEFAULT_PHONE, wechatId: DEFAULT_WECHAT_ID, poster: DEFAULT_POSTER },
  onLoad() {
    api.publicConfig().then(config => this.setData({
      wechatId: config.serviceWechatId || DEFAULT_WECHAT_ID,
      poster: config.serviceWechatPoster || DEFAULT_POSTER
    })).catch(() => {})
  },
  callPhone() {
    wx.makePhoneCall({ phoneNumber: this.data.phone, fail: () => wx.showToast({ title: '拨号已取消', icon: 'none' }) })
  },
  copyWechat() {
    wx.setClipboardData({ data: this.data.wechatId, success: () => wx.showToast({ title: '微信号已复制', icon: 'success' }) })
  }
})
