import { api, Category, FilterGroup, FilterOption, PostSummary, Site } from '../../services/api'
import { ensureLogin, getToken, getUser } from '../../services/session'
import { parseCertBadges } from '../../services/cert-badges'
import { MONETIZATION_ENABLED } from '../../config/features'
import { DEFAULT_SITE_NAME } from '../../config/site'
import { buildSiteGroups, canHaveThirdLevel, SiteGroup } from '../../services/sites'
import { decoratePost, PostDisplay } from '../../services/post-display'

Page({
  data: { monetizationEnabled: MONETIZATION_ENABLED, siteName: DEFAULT_SITE_NAME, siteId: '', tempSiteId: '', activeSubSiteId: '', keyword: '', currentUserId: '', categories: [] as Category[], categoryTop: [] as Category[], categoryBottom: [] as Category[], siteGroups: [] as SiteGroup[], siteChildren: [] as Site[], showSitePicker: false, sitesLoading: false, sitesError: '', activeCategory: '', activeCategoryId: '', activeCategoryName: '首页', feedTitle: '附近信息', filterGroups: [] as FilterGroup[], filterOptions: [] as FilterOption[], visibleFilterOptions: [] as FilterOption[], activeFilterOptionId: '', filterExpanded: false, filterLoading: false, filterError: '', posts: [] as (PostSummary & PostDisplay & { timeLabel: string; certBadgeList: ReturnType<typeof parseCertBadges> })[], total: 0, page: 1, hasMore: true, loading: false, loadingMore: false, error: '' },
  requestSeq: 0,
  lastToken: '',
  autoRefreshTimer: 0 as any,
  onLoad() { this.lastToken = getToken(); this.setData({ currentUserId: getUser()?.id || '' }); this.syncSite(); this.loadCategories(); this.loadSites(); this.resetAndLoad(); wx.showShareMenu({ withShareTicket: true }) },
  onShow() {
    const previousSiteId = this.data.siteId
    this.syncSite()
    const token = getToken()
    const tokenChanged = token !== this.lastToken
    this.lastToken = token
    this.setData({ currentUserId: getUser()?.id || '' })
    if (tokenChanged || (previousSiteId && previousSiteId !== this.data.siteId)) this.resetAndLoad()
    this.startAutoRefresh()
  },
  onHide() { this.stopAutoRefresh() },
  onUnload() { this.stopAutoRefresh() },
  startAutoRefresh() {
    if (this.autoRefreshTimer) return
    this.autoRefreshTimer = setInterval(() => { if (!this.data.loading) this.resetAndLoad() }, 60000)
  },
  stopAutoRefresh() {
    if (this.autoRefreshTimer) { clearInterval(this.autoRefreshTimer); this.autoRefreshTimer = 0 }
  },
  onShareAppMessage(options: any) {
    const id = options?.target?.dataset?.id
    if (id) {
      const post = this.data.posts.find(item => String(item.id) === String(id))
      return { title: post?.title || '衣衣服装圈信息', path: `/pages/detail/index?id=${id}` }
    }
    return { title: '衣衣服装圈 · 服装行业信息', path: '/pages/home/index' }
  },
  onShareTimeline() {
    return { title: '衣衣服装圈 · 服装行业信息' }
  },
  onPullDownRefresh() { this.resetAndLoad().finally(() => wx.stopPullDownRefresh()) },
  onReachBottom() { if (this.data.hasMore) this.loadPosts(false) },
  syncSite() { const app = getApp<IAppOption>(); this.setData({ siteId: app.globalData.selectedSiteId, siteName: app.globalData.selectedSiteName || DEFAULT_SITE_NAME }) },
  loadCategories() { api.categories().then(categories => { const order = ['RECRUIT', 'OUTSOURCE', 'SOURCE', 'RENT_TRANSFER', 'RESUME', 'PROMOTION']; const sorted = order.map(code => categories.find(item => item.code === code)).filter(Boolean) as Category[]; this.setData({ categories: sorted, categoryTop: sorted.filter(item => ['RECRUIT', 'OUTSOURCE'].includes(item.code)), categoryBottom: sorted.filter(item => ['SOURCE', 'RENT_TRANSFER', 'RESUME', 'PROMOTION'].includes(item.code)) }) }).catch(() => this.setData({ error: '分类加载失败' })) },
  loadSites() {
    this.setData({ sitesLoading: true, sitesError: '' })
    return api.sites().then(sites => {
      const siteGroups = buildSiteGroups(sites)
      const selected = sites.find(site => String(site.id) === String(this.data.siteId))
      const siteChildren = canHaveThirdLevel(selected) ? sites.filter(site => String(site.parentId || '') === this.data.siteId && site.level === 3) : []
      this.setData({ siteGroups, siteChildren, sitesLoading: false })
    }).catch(() => this.setData({ sitesLoading: false, sitesError: '站点加载失败，请检查后端服务后重试' }))
  },
  resetAndLoad() { this.requestSeq += 1; this.setData({ page: 1, posts: [], total: 0, hasMore: true, error: '', loading: false, loadingMore: false }); return this.loadPosts(true) },
  loadPosts(reset = false) {
    if (reset ? this.data.loading : (this.data.loading || this.data.loadingMore)) return Promise.resolve()
    const seq = this.requestSeq
    const page = reset ? 1 : this.data.page
    this.setData(reset ? { loading: true, error: '' } : { loadingMore: true, error: '' })
    return api.posts({ siteId: this.data.siteId, subSiteId: this.data.activeSubSiteId, categoryId: this.data.activeCategoryId, categoryCode: this.data.activeCategory, filterOptionId: this.data.activeFilterOptionId, keyword: this.data.keyword.trim(), page, pageSize: 20 }).then(result => {
      if (seq !== this.requestSeq) return
      const current = reset ? [] : this.data.posts
      const known = new Set(current.map(item => String(item.id)))
      const incoming = result.list.filter(item => !known.has(String(item.id))).map(item => ({ ...decoratePost(item), timeLabel: this.formatTime(item.publishedAt || item.createdAt), certBadgeList: parseCertBadges(item.certBadges) }))
      const posts = [...current, ...incoming]
      this.setData({ posts, total: result.total, page: page + 1, hasMore: result.hasMore && incoming.length > 0 })
    }).catch(() => { if (seq === this.requestSeq) this.setData({ error: '信息加载失败' }) }).finally(() => { if (seq === this.requestSeq) this.setData(reset ? { loading: false } : { loadingMore: false }) })
  },
  onKeywordInput(e: WechatMiniprogram.Input) { this.setData({ keyword: e.detail.value }) },
  search() { this.resetAndLoad() },
  loadFilters(categoryCode = this.data.activeCategory) {
    if (!categoryCode || ['RECRUIT', 'RENT_TRANSFER', 'RESUME'].includes(categoryCode)) { this.setData({ filterGroups: [], filterOptions: [], visibleFilterOptions: [], filterError: '' }); return Promise.resolve() }
    this.setData({ filterLoading: true, filterError: '', activeFilterOptionId: '', filterExpanded: false })
    return api.filterDictionaries(categoryCode).then(groups => {
      const options = groups.flatMap(group => group.options)
      this.setData({ filterGroups: groups, filterOptions: options, visibleFilterOptions: options.slice(0, 7), filterLoading: false })
    }).catch(() => this.setData({ filterLoading: false, filterError: '筛选项加载失败，请点击重试' }))
  },
  retryFilters() { this.loadFilters() },
  selectCategory(e: WechatMiniprogram.TouchEvent) { const code = String(e.currentTarget.dataset.code || ''); const category = this.data.categories.find(item => item.code === code); this.setData({ activeCategory: code, activeCategoryId: category?.id || '', activeCategoryName: category?.name || '首页', feedTitle: code === 'RESUME' ? '求职信息' : '附近信息', activeFilterOptionId: '', filterExpanded: false }); this.loadFilters(code); this.resetAndLoad() },
  expandFilters() { this.setData({ filterExpanded: true, visibleFilterOptions: this.data.filterOptions }) },
  selectFilter(e: WechatMiniprogram.TouchEvent) { const id = String(e.currentTarget.dataset.filterId || ''); this.setData({ activeFilterOptionId: this.data.activeFilterOptionId === id ? '' : id }); this.resetAndLoad() },
  selectSubSite(e: WechatMiniprogram.TouchEvent) { const id = String(e.currentTarget.dataset.siteId || ''); this.setData({ activeSubSiteId: this.data.activeSubSiteId === id ? '' : id }); this.resetAndLoad() },
  chooseSite() { this.setData({ showSitePicker: true, tempSiteId: this.data.siteId }); if (!this.data.siteGroups.length && !this.data.sitesLoading) this.loadSites() },
  retrySites() { this.loadSites() },
  stopPickerTap() {},
  closeSitePicker() { this.setData({ showSitePicker: false }) },
  selectSite(e: WechatMiniprogram.TouchEvent) { this.applySite(String(e.currentTarget.dataset.siteId)) },
  confirmSite() { if (this.data.tempSiteId) this.applySite(this.data.tempSiteId) },
  applySite(siteId: string) {
    const group = this.data.siteGroups.find(item => item.children.some(site => String(site.id) === siteId))
    const selected = group?.children.find(site => String(site.id) === siteId)
    if (!selected) return this.closeSitePicker()
    const displayName = selected.name === '全市' && group ? group.name : selected.name
    const app = getApp<IAppOption>(); app.globalData.selectedSiteId = String(selected.id); app.globalData.selectedSiteName = displayName
    wx.setStorageSync('selectedSite', { id: String(selected.id), name: displayName })
    this.requestSeq += 1
    this.setData({ siteId: String(selected.id), siteName: displayName, siteChildren: [], activeSubSiteId: '', showSitePicker: false, page: 1, posts: [], total: 0, hasMore: true })
    this.loadSites(); this.loadPosts(true)
  },
  noop() {},
  openPost(e: WechatMiniprogram.TouchEvent) { wx.navigateTo({ url: `/pages/detail/index?id=${e.currentTarget.dataset.id}` }) },
  openMyPosts() {
    if (!ensureLogin()) return
    wx.navigateTo({ url: '/pages/my-posts/index' })
  },
  openPin(e: WechatMiniprogram.TouchEvent) {
    if (!MONETIZATION_ENABLED) return
    if (!ensureLogin()) return
    wx.navigateTo({ url: `/pages/pin-purchase/index?postId=${e.currentTarget.dataset.id}` })
  },
  callPhone(e: WechatMiniprogram.TouchEvent) {
    if (!ensureLogin()) return
    const phone = String(e.currentTarget.dataset.phone || '')
    if (!phone || phone.includes('****')) { wx.showToast({ title: '请先登录查看完整电话', icon: 'none' }); return }
    wx.makePhoneCall({ phoneNumber: phone })
  },
  toggleFavorite(e: WechatMiniprogram.TouchEvent) {
    if (!ensureLogin()) return
    const id = String(e.currentTarget.dataset.id)
    const post = this.data.posts.find(item => String(item.id) === id)
    if (!post) return
    const request = post.isFavorited ? api.unfavorite(id) : api.favorite(id)
    request.then(result => this.setData({ posts: this.data.posts.map(item => String(item.id) === id ? { ...item, isFavorited: result.favorited } : item) })).catch(() => wx.showToast({ title: '收藏失败', icon: 'none' }))
  },
  reportPost(e: WechatMiniprogram.TouchEvent) {
    if (!ensureLogin()) return
    const id = String(e.currentTarget.dataset.id)
    wx.showActionSheet({ itemList: ['虚假招聘', '违法违规', '广告骚扰', '其他'], success: result => {
      const reasons = ['虚假招聘', '违法违规', '广告骚扰', '其他']
      api.report({ postId: id, reason: reasons[result.tapIndex], clientRequestId: `report-${id}-${Date.now()}` }).then(() => wx.showToast({ title: '举报已提交', icon: 'success' })).catch(() => wx.showToast({ title: '举报失败', icon: 'none' }))
    } })
  },
  formatTime(value: string) { const date = new Date(value); if (Number.isNaN(date.valueOf())) return '刚刚'; const diff = Date.now() - date.valueOf(); if (diff < 3600000) return `${Math.max(1, Math.floor(diff / 60000))}分钟前`; if (diff < 86400000) return `${Math.floor(diff / 3600000)}小时前`; return `${date.getMonth() + 1}月${date.getDate()}日` }
})
