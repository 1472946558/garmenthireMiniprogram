import { api, PostSummary } from '../../services/api'
Page({
  data: { post: {} as PostSummary },
  onLoad(query: { id: string }) { api.posts({ userId: '1', page: 1, pageSize: 50 }).then(result => { const post = result.list.find(item => item.id === query.id); if (post) this.setData({ post }) }) },
  call() { const phone = this.data.post.contactPhone; if (phone) wx.makePhoneCall({ phoneNumber: phone }) },
  toggleFavorite() {
    const post = this.data.post
    const request = post.isFavorited ? api.unfavorite(post.id) : api.favorite(post.id)
    request.then(result => this.setData({ 'post.isFavorited': result.favorited })).catch(() => wx.showToast({ title: '收藏失败', icon: 'none' }))
  },
  report() {
    const reasons = ['虚假招聘', '违法违规', '广告骚扰', '其他']
    wx.showActionSheet({ itemList: reasons, success: result => api.report({ postId: this.data.post.id, reason: reasons[result.tapIndex], clientRequestId: `report-${this.data.post.id}-${Date.now()}` }).then(() => wx.showToast({ title: '举报已提交', icon: 'success' })).catch(() => wx.showToast({ title: '举报失败', icon: 'none' })) })
  }
})
