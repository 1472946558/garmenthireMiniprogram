Page({
  data: { phone: '17771276945' },
  callPhone() {
    wx.makePhoneCall({ phoneNumber: this.data.phone, fail: () => wx.showToast({ title: '拨号已取消', icon: 'none' }) })
  }
})
