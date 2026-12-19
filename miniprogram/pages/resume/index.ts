import { api, PostSummary } from '../../services/api'
import { DEFAULT_SITE_ID, DEFAULT_SITE_NAME } from '../../config/site'
import { decoratePost, PostDisplay } from '../../services/post-display'

Page({
  data: {
    siteId: DEFAULT_SITE_ID, siteName: DEFAULT_SITE_NAME,
    posts: [] as (PostSummary & PostDisplay)[], total: 0, page: 1, hasMore: true, loading: false, loadingMore: false, error: ''
  },
  requestSeq: 0,
  onLoad() {
    this.syncSite()
    this.reload()
  },
  onShow() {
    const app = getApp<IAppOption>()
    if (app.globalData.selectedSiteId !== this.data.siteId) {
      this.syncSite()
      this.reload()
    }
  },
  syncSite() {
    const app = getApp<IAppOption>()
    this.setData({ siteId: app.globalData.selectedSiteId || DEFAULT_SITE_ID, siteName: app.globalData.selectedSiteName || DEFAULT_SITE_NAME })
  },
  onPullDownRefresh() { this.reload().finally(() => wx.stopPullDownRefresh()) },
  onReachBottom() { if (this.data.hasMore) this.loadMore() },
  onShareAppMessage() {
    return { title: `衣衣服装圈｜${this.data.siteName}求职信息`, path: `/pages/resume/index` }
  },
  reload() {
    this.requestSeq += 1
    this.setData({ page: 1, posts: [], total: 0, hasMore: true, error: '', loading: false, loadingMore: false })
    return this.loadMore()
  },
  loadMore() {
    if (this.data.loading || this.data.loadingMore) return Promise.resolve()
    const firstPage = this.data.page === 1
    this.setData(firstPage ? { loading: true, error: '' } : { loadingMore: true, error: '' })
    const seq = this.requestSeq
    const page = this.data.page
    return api.posts({ siteId: this.data.siteId, categoryCode: 'RESUME', page, pageSize: 20 }).then(result => {
      if (seq !== this.requestSeq) return
      const known = new Set(this.data.posts.map(item => String(item.id)))
      const incoming = result.list.filter(item => !known.has(String(item.id))).map(item => decoratePost(item))
      this.setData({ posts: [...this.data.posts, ...incoming], total: result.total, page: page + 1, hasMore: result.hasMore && incoming.length > 0 })
    }).catch(() => {
      if (seq === this.requestSeq) this.setData({ error: '简历加载失败' })
    }).finally(() => {
      if (seq === this.requestSeq) this.setData({ loading: false, loadingMore: false })
    })
  },
  openPost(e: WechatMiniprogram.TouchEvent) { wx.navigateTo({ url: `/pages/detail/index?id=${e.currentTarget.dataset.id}` }) }
})
