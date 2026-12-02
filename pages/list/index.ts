import { api, Category, PostSummary, Site } from '../../services/api'

Page({
  data: { categories: [] as Category[], sites: [] as Site[], siteIndex: 0, siteId: '2', siteName: '海珠区', activeCategory: '', keyword: '', posts: [] as (PostSummary & { timeLabel: string })[], page: 1, total: 0, hasMore: true, loading: false, error: '' },
  onLoad(query: { categoryCode?: string; siteId?: string; keyword?: string }) { this.setData({ activeCategory: query.categoryCode || '', siteId: query.siteId || '2', keyword: query.keyword || '' }); api.categories().then(categories => this.setData({ categories })); api.sites().then(sites => { const children = sites.filter(site => site.level === 2); const index = Math.max(0, children.findIndex(site => String(site.id) === String(query.siteId || '2'))); this.setData({ sites: children, siteIndex: index, siteName: children[index]?.name || '海珠区' }) }); this.reload() },
  onReachBottom() { if (this.data.hasMore) this.loadMore() },
  chooseCategory(e: WechatMiniprogram.TouchEvent) { const code = String(e.currentTarget.dataset.code || ''); this.setData({ activeCategory: this.data.activeCategory === code ? '' : code }); this.reload() },
  onKeywordInput(e: WechatMiniprogram.Input) { this.setData({ keyword: e.detail.value }) },
  search() { this.reload() },
  onSiteChange(e: WechatMiniprogram.PickerChange) { const index = Number(e.detail.value); const site = this.data.sites[index]; if (site) { this.setData({ siteIndex: index, siteId: String(site.id), siteName: site.name }); this.reload() } },
  reload() { this.setData({ page: 1, posts: [], total: 0, hasMore: true }); this.loadMore() },
  loadMore() { if (this.data.loading || !this.data.hasMore) return; const page = this.data.page; this.setData({ loading: true, error: '' }); api.posts({ siteId: this.data.siteId, categoryCode: this.data.activeCategory, keyword: this.data.keyword.trim(), userId: '1', page, pageSize: 20 }).then(result => { const known = new Set(this.data.posts.map(item => String(item.id))); const incoming = result.list.filter(item => !known.has(String(item.id))).map(item => ({ ...item, timeLabel: this.formatTime(item.publishedAt) })); this.setData({ posts: [...this.data.posts, ...incoming], total: result.total, page: page + 1, hasMore: result.hasMore && incoming.length > 0 }) }).catch(() => this.setData({ error: '信息加载失败' })).finally(() => this.setData({ loading: false })) },
  openPost(e: WechatMiniprogram.TouchEvent) { wx.navigateTo({ url: `/pages/detail/index?id=${e.currentTarget.dataset.id}` }) },
  formatTime(value: string) { const date = new Date(value); const diff = Date.now() - date.valueOf(); if (diff < 3600000) return `${Math.max(1, Math.floor(diff / 60000))}分钟前`; if (diff < 86400000) return `${Math.floor(diff / 3600000)}小时前`; return `${date.getMonth() + 1}月${date.getDate()}日` }
})
