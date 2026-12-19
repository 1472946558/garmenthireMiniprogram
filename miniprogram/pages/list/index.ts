import { api, Category, PostSummary, Site } from '../../services/api'
import { DEFAULT_SITE_ID, DEFAULT_SITE_NAME } from '../../config/site'
import { buildSiteGroups } from '../../services/sites'
import { decoratePost, PostDisplay } from '../../services/post-display'

Page({
  data: {
    categories: [] as Category[], sites: [] as Site[], siteIndex: 0,
    siteId: DEFAULT_SITE_ID, siteName: DEFAULT_SITE_NAME, activeCategory: '', keyword: '',
    posts: [] as (PostSummary & PostDisplay & { timeLabel: string })[], page: 1, total: 0, hasMore: true, loading: false, error: ''
  },
  onLoad(query: { categoryCode?: string; siteId?: string; keyword?: string }) {
    this.setData({ activeCategory: query.categoryCode || '', siteId: query.siteId || DEFAULT_SITE_ID, keyword: query.keyword || '' })
    wx.showShareMenu({ withShareTicket: true })
    api.categories().then(categories => this.setData({ categories }))
    api.sites().then(sites => {
      const children = buildSiteGroups(sites).flatMap(group => group.children)
      const requestedId = String(query.siteId || DEFAULT_SITE_ID)
      let index = children.findIndex(site => String(site.id) === requestedId)
      if (index < 0) index = children.findIndex(site => String(site.id) === DEFAULT_SITE_ID)
      if (index < 0) index = 0
      this.setData({ sites: children, siteIndex: index, siteId: String(children[index]?.id || DEFAULT_SITE_ID), siteName: children[index]?.name || DEFAULT_SITE_NAME })
    })
    this.reload()
  },
  onShareAppMessage(options: any) {
    const id = options?.target?.dataset?.id
    if (id) {
      const post = this.data.posts.find(item => String(item.id) === String(id))
      return { title: post?.title || '衣衣服装圈信息', path: `/pages/detail/index?id=${id}` }
    }
    return { title: `衣衣服装圈｜${this.data.siteName}`, path: `/pages/list/index?siteId=${encodeURIComponent(this.data.siteId)}&categoryCode=${encodeURIComponent(this.data.activeCategory)}` }
  },
  onShareTimeline() {
    return { title: `衣衣服装圈｜${this.data.siteName}`, query: `siteId=${encodeURIComponent(this.data.siteId)}&categoryCode=${encodeURIComponent(this.data.activeCategory)}` }
  },
  onReachBottom() { if (this.data.hasMore) this.loadMore() },
  chooseCategory(e: WechatMiniprogram.TouchEvent) { const code = String(e.currentTarget.dataset.code || ''); this.setData({ activeCategory: this.data.activeCategory === code ? '' : code }); this.reload() },
  onKeywordInput(e: WechatMiniprogram.Input) { this.setData({ keyword: e.detail.value }) },
  search() { this.reload() },
  onSiteChange(e: WechatMiniprogram.PickerChange) { const index = Number(e.detail.value); const site = this.data.sites[index]; if (site) { this.setData({ siteIndex: index, siteId: String(site.id), siteName: site.name }); this.reload() } },
  reload() { this.setData({ page: 1, posts: [], total: 0, hasMore: true }); this.loadMore() },
  loadMore() {
    if (this.data.loading || !this.data.hasMore) return
    const page = this.data.page
    this.setData({ loading: true, error: '' })
    api.posts({ siteId: this.data.siteId, categoryCode: this.data.activeCategory, keyword: this.data.keyword.trim(), page, pageSize: 20 }).then(result => {
      const known = new Set(this.data.posts.map(item => String(item.id)))
      const incoming = result.list.filter(item => !known.has(String(item.id))).map(item => ({ ...decoratePost(item), timeLabel: this.formatTime(item.publishedAt) }))
      this.setData({ posts: [...this.data.posts, ...incoming], total: result.total, page: page + 1, hasMore: result.hasMore && incoming.length > 0 })
    }).catch(() => this.setData({ error: '信息加载失败' })).finally(() => this.setData({ loading: false }))
  },
  noop() {},
  openPost(e: WechatMiniprogram.TouchEvent) { wx.navigateTo({ url: `/pages/detail/index?id=${e.currentTarget.dataset.id}` }) },
  formatTime(value: string) { const date = new Date(value); const diff = Date.now() - date.valueOf(); if (!Number.isFinite(diff)) return '刚刚'; if (diff < 3600000) return `${Math.max(1, Math.floor(diff / 60000))}分钟前`; if (diff < 86400000) return `${Math.floor(diff / 3600000)}小时前`; return `${date.getMonth() + 1}月${date.getDate()}日` }
})
