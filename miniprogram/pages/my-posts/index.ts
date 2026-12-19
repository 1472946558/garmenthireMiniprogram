import { api, MyPost } from '../../services/api'
import { ensureLogin, getToken } from '../../services/session'
import { MONETIZATION_ENABLED } from '../../config/features'
import { titleIsDuplicate } from '../../services/post-display'

type MyPostItem = MyPost & { statusLabel: string; expireLabel: string; pinLabel: string; contentPreview: string; showTitle: boolean; displayTitle: string }

Page({
  data: { monetizationEnabled: MONETIZATION_ENABLED, posts: [] as MyPostItem[], loading: true, error: '' },
  onShow() {
    if (!getToken()) { this.setData({ loading: false }); ensureLogin(); return }
    this.load()
  },
  load() {
    this.setData({ loading: true, error: '' })
    api.myPosts()
      .then(posts => this.setData({ posts: posts.map(post => this.decorate(post)), loading: false }))
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '发布记录加载失败' }))
  },
  decorate(post: MyPost): MyPostItem {
    const contentPreview = (post.contentText || '').replace(/<[^>]+>/g, '').slice(0, 80)
    const duplicate = titleIsDuplicate(post.title, post.contentText || '')
    return {
      ...post,
      statusLabel: this.statusLabel(post.status),
      expireLabel: this.formatDate(post.expireAt || ''),
      pinLabel: post.pinEndAt ? `置顶至 ${this.formatDate(post.pinEndAt)}` : '',
      contentPreview,
      showTitle: !duplicate,
      displayTitle: duplicate ? '' : post.title
    }
  },
  statusLabel(status: string) {
    const labels: Record<string, string> = {
      DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', REJECTED: '已驳回',
      OFFLINE: '已下架', EXPIRED: '已过期', APPEALING: '申诉中'
    }
    return labels[status] || status
  },
  formatDate(value: string) {
    if (!value) return '-'
    const date = new Date(value)
    if (Number.isNaN(date.valueOf())) return value
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  },
  openPost(event: WechatMiniprogram.TouchEvent) {
    wx.navigateTo({ url: `/pages/detail/index?id=${event.currentTarget.dataset.id}` })
  },
  openPin(event: WechatMiniprogram.TouchEvent) {
    if (!MONETIZATION_ENABLED) { wx.showToast({ title: '暂未开放在线支付', icon: 'none' }); return }
    wx.navigateTo({ url: `/pages/pin-purchase/index?postId=${event.currentTarget.dataset.id}` })
  },
  editPost(event: WechatMiniprogram.TouchEvent) {
    wx.navigateTo({ url: `/pages/publish/index?id=${event.currentTarget.dataset.id}` })
  },
  deletePost(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '删除信息',
      content: '删除后将从“我的发布”和首页移除，确定删除吗？',
      confirmText: '删除',
      confirmColor: '#d92d20',
      success: result => {
        if (!result.confirm) return
        api.deletePost(id)
          .then(() => { wx.showToast({ title: '已删除', icon: 'success' }); this.load() })
          .catch((error: any) => wx.showToast({ title: error?.message || '删除失败', icon: 'none' }))
      }
    })
  },
  renew(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '重新发布',
      content: '重新提交审核后，信息会重新获得 30 天有效期。',
      confirmText: '提交',
      success: result => {
        if (!result.confirm) return
        api.renewPost(id)
          .then(() => { wx.showToast({ title: '已提交审核', icon: 'success' }); this.load() })
          .catch((error: any) => wx.showToast({ title: error?.message || '提交失败', icon: 'none' }))
      }
    })
  }
})
