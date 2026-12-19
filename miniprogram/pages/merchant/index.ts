import { api, MerchantIdentity, MerchantPost } from '../../services/api'
import { ensureLogin, getToken } from '../../services/session'

type MerchantItem = MerchantPost & { statusLabel: string; securityLabel: string; timeLabel: string }

Page({
  data: {
    identity: null as MerchantIdentity | null,
    posts: [] as MerchantItem[],
    activeStatus: '',
    tabs: [
      { key: '', label: '全部' },
      { key: 'PENDING', label: '待审核' },
      { key: 'PUBLISHED', label: '已发布' },
      { key: 'REJECTED', label: '已驳回' },
      { key: 'OFFLINE', label: '已下架' }
    ],
    machinePassCount: 0,
    loading: true,
    error: ''
  },
  onShow() {
    if (!getToken()) { this.setData({ loading: false }); ensureLogin(); return }
    this.load()
  },
  load() {
    this.setData({ loading: true, error: '' })
    Promise.all([api.merchantMe(), api.merchantPosts(this.data.activeStatus)])
      .then(([identity, posts]) => this.setData({ identity, posts: posts.map(item => this.decorate(item)), machinePassCount: posts.filter(item => item.status === 'PENDING' && item.securityStatus === 'PASS' && (!item.imagesJson || item.imagesJson === '[]') && !item.videoUrl).length, loading: false }))
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '商家信息加载失败' }))
  },
  decorate(post: MerchantPost): MerchantItem {
    return {
      ...post,
      statusLabel: this.statusLabel(post.status),
      securityLabel: this.securityLabel(post.securityStatus),
      timeLabel: this.formatDate(post.publishedAt || post.createdAt || '')
    }
  },
  statusLabel(status: string) {
    const labels: Record<string, string> = { PENDING: '待审核', PUBLISHED: '已发布', REJECTED: '已驳回', OFFLINE: '已下架', EXPIRED: '已过期', DELETED: '已删除' }
    return labels[status] || status
  },
  securityLabel(status?: string) {
    const labels: Record<string, string> = { PASS: '机器通过', REVIEW: '建议复核', RISKY: '风险', PENDING: '检测中', ERROR: '检测异常', MANUAL: '人工', ADMIN: '后台发布', UNKNOWN: '未检测' }
    return labels[status || 'UNKNOWN'] || status || '未检测'
  },
  formatDate(value: string) {
    if (!value) return ''
    const date = new Date(value)
    return Number.isNaN(date.valueOf()) ? value : `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  },
  selectTab(event: WechatMiniprogram.TouchEvent) {
    this.setData({ activeStatus: String(event.currentTarget.dataset.status || '') }, () => this.load())
  },
  openPost(event: WechatMiniprogram.TouchEvent) {
    wx.navigateTo({ url: `/pages/detail/index?id=${event.currentTarget.dataset.id}` })
  },
  bulkApprove() {
    const count = this.data.machinePassCount
    if (!count) return
    wx.showModal({
      title: '一键通过',
      content: `将一次通过 ${count} 条机器审核通过的信息，确认？`,
      confirmText: '全部通过',
      success: result => {
        if (!result.confirm) return
        api.merchantBulkApprove()
          .then(res => { wx.showToast({ title: `通过 ${res.approved} 条，跳过 ${res.skipped} 条`, icon: 'none' }); this.load() })
          .catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  },
  pin(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '置顶信息', content: '置顶 30 天，让信息排到前面。确认？', confirmText: '置顶',
      success: result => {
        if (!result.confirm) return
        api.merchantPin(id, 30).then(() => { wx.showToast({ title: '已置顶', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '置顶失败', icon: 'none' }))
      }
    })
  },
  cancelPin(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '取消置顶', content: '取消后不再排在前面，确认？', confirmText: '取消置顶',
      success: result => {
        if (!result.confirm) return
        api.merchantCancelPin(id).then(() => { wx.showToast({ title: '已取消置顶', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  },
  refresh(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    api.merchantRefresh(id).then(() => { wx.showToast({ title: '已刷新', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '刷新失败', icon: 'none' }))
  },
  approve(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '审核通过', content: '确认通过这条信息？', confirmText: '通过',
      success: result => {
        if (!result.confirm) return
        api.merchantApprove(id).then(() => { wx.showToast({ title: '已通过', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  },
  reject(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '驳回信息', editable: true, placeholderText: '请输入驳回原因', confirmText: '驳回',
      success: result => {
        if (!result.confirm) return
        const reason = (result.content || '').trim()
        if (!reason) { wx.showToast({ title: '请填写驳回原因', icon: 'none' }); return }
        api.merchantReject(id, reason).then(() => { wx.showToast({ title: '已驳回', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  },
  offline(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '下架信息', content: '下架后首页不再展示，确认？', confirmText: '下架',
      success: result => {
        if (!result.confirm) return
        api.merchantOffline(id, '商家管理下架').then(() => { wx.showToast({ title: '已下架', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  },
  remove(event: WechatMiniprogram.TouchEvent) {
    const id = String(event.currentTarget.dataset.id)
    wx.showModal({
      title: '删除信息', content: '删除后首页和我的发布都不再展示，确认？', confirmText: '删除', confirmColor: '#d92d20',
      success: result => {
        if (!result.confirm) return
        api.merchantDelete(id).then(() => { wx.showToast({ title: '已删除', icon: 'success' }); this.load() }).catch((error: any) => wx.showToast({ title: error?.message || '操作失败', icon: 'none' }))
      }
    })
  }
})
