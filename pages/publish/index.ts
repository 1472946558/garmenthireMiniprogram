import { api, Category, FilterOption, Site } from '../../services/api'
import { PUBLISH_CATEGORY_META, PUBLISH_CATEGORY_ORDER, PublishCategoryCode } from './form-config'

Page({
  data: {
    categoryId: '', categoryCode: 'RECRUIT' as PublishCategoryCode, categoryName: '招工', formTitle: '发布招工', feeLabel: '¥10.00',
    categories: [] as Category[], categoryMeta: PUBLISH_CATEGORY_META,
    siteId: '2', siteName: '海珠区', sites: [] as Site[], siteIndex: 0,
    subSiteId: '', subSiteName: '', subSites: [] as Site[], subSiteIndex: 0,
    showSitePicker: false, pickerSiteIndex: 0, pickerSubSites: [] as Site[], pickerSubSiteIndex: 0,
    filterOptions: [] as FilterOption[], selectedFilterIndex: -1, selectedFilterIds: [] as string[], selectedFilterNames: [] as string[],
    title: '', content: '', addressText: '', contactName: '', contactPhone: '',
    jobPosition: '', jobCount: '', salary: '', transferType: '', area: '', price: '', garmentType: '', process: '', quantity: '', unitPrice: '', deliveryDate: '',
    sourceType: '', demandQuantity: '', priceRequirement: '', merchantName: '', service: '',
    resumeName: '', age: '', gender: '', jobSeeking: '', expectedLocation: '', experience: '',
    submitting: false, error: ''
  },
  onLoad(query: { categoryId?: string; categoryCode?: string }) {
    const initialCode = query.categoryCode as PublishCategoryCode
    if (PUBLISH_CATEGORY_ORDER.includes(initialCode)) {
      this.setData({ categoryCode: initialCode, formTitle: PUBLISH_CATEGORY_META[initialCode].title, feeLabel: PUBLISH_CATEGORY_META[initialCode].feeLabel })
      wx.setNavigationBarTitle({ title: PUBLISH_CATEGORY_META[initialCode].title.replace(/^发布/, '') })
    } else {
      wx.setNavigationBarTitle({ title: '招工' })
    }
    this.loadCategories(query.categoryId, query.categoryCode)
    this.loadSites()
  },
  loadCategories(categoryId?: string, categoryCode?: string) {
    api.categories().then(categories => {
      const ordered = PUBLISH_CATEGORY_ORDER.map(code => categories.find(item => item.code === code)).filter(Boolean) as Category[]
      const requested = categoryCode as PublishCategoryCode
      const requestedCode = PUBLISH_CATEGORY_ORDER.includes(requested) ? requested : ordered.find(item => String(item.id) === String(categoryId))?.code as PublishCategoryCode || 'RECRUIT'
      const category = ordered.find(item => item.code === requestedCode) || ordered[0]
      if (!category) return
      const code = category.code as PublishCategoryCode
      this.setData({ categories: ordered, categoryId: String(category.id), categoryCode: code, categoryName: category.name, formTitle: PUBLISH_CATEGORY_META[code].title, feeLabel: PUBLISH_CATEGORY_META[code].feeLabel })
      wx.setNavigationBarTitle({ title: category.name })
      this.loadFilters(category.code)
    }).catch(() => this.setData({ error: '分类加载失败，请稍后重试' }))
  },
  loadSites() {
    api.sites().then(sites => {
      const children = sites.filter(site => site.level === 2)
      const stored = wx.getStorageSync('selectedSite') as { id?: string; name?: string } | undefined
      const index = Math.max(0, children.findIndex(site => String(site.id) === String(stored?.id || '2')))
      const site = children[index]
      this.setData({ sites: children, siteIndex: index, siteId: String(site?.id || '2'), siteName: site?.name || '海珠区' })
      if (site) this.loadSubSites(String(site.id))
    }).catch(() => this.setData({ error: '站点加载失败，请稍后重试' }))
  },
  loadSubSites(siteId: string) {
    api.siteChildren(siteId).then(subSites => this.setData({ subSites, subSiteIndex: 0, subSiteId: '', subSiteName: '' })).catch(() => this.setData({ subSites: [], subSiteId: '', subSiteName: '' }))
  },
  openSitePicker() {
    this.setData({ showSitePicker: true, pickerSiteIndex: this.data.siteIndex, pickerSubSites: this.data.subSites, pickerSubSiteIndex: this.data.subSiteIndex })
  },
  closeSitePicker() { this.setData({ showSitePicker: false }) },
  noop() {},
  selectPickerSite(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index); const site = this.data.sites[index]
    if (!site) return
    this.setData({ pickerSiteIndex: index, pickerSubSites: [], pickerSubSiteIndex: 0 })
    api.siteChildren(String(site.id)).then(subSites => this.setData({ pickerSubSites: subSites })).catch(() => this.setData({ pickerSubSites: [] }))
  },
  selectPickerSubSite(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index); const subSite = this.data.pickerSubSites[index]; const parent = this.data.sites[this.data.pickerSiteIndex]
    if (!subSite || !parent) return
    this.setData({ siteIndex: this.data.pickerSiteIndex, siteId: String(subSite.id), siteName: parent.name, subSites: this.data.pickerSubSites, subSiteIndex: index, subSiteId: String(subSite.id), subSiteName: subSite.name, showSitePicker: false })
  },
  usePickerSiteOnly() {
    const parent = this.data.sites[this.data.pickerSiteIndex]
    if (!parent) return
    this.setData({ siteIndex: this.data.pickerSiteIndex, siteId: String(parent.id), siteName: parent.name, subSites: this.data.pickerSubSites, subSiteIndex: 0, subSiteId: '', subSiteName: '', showSitePicker: false })
  },
  loadFilters(categoryCode: string) {
    const needsDictionary = ['RENT_TRANSFER', 'OUTSOURCE'].includes(categoryCode)
    if (!needsDictionary) return this.setData({ filterOptions: [], selectedFilterIndex: -1, selectedFilterIds: [], selectedFilterNames: [] })
    api.filterDictionaries(categoryCode).then(groups => this.setData({ filterOptions: groups.flatMap(group => group.options), selectedFilterIndex: -1, selectedFilterIds: [], selectedFilterNames: [] })).catch(() => this.setData({ filterOptions: [], selectedFilterIndex: -1, error: '业务字典加载失败，请稍后重试' }))
  },
  switchCategory(e: WechatMiniprogram.TouchEvent) {
    const code = String(e.currentTarget.dataset.code || '') as PublishCategoryCode
    const category = this.data.categories.find(item => item.code === code)
    if (!category) return
    this.setData({ categoryId: String(category.id), categoryCode: code, categoryName: category.name, formTitle: PUBLISH_CATEGORY_META[code].title, feeLabel: PUBLISH_CATEGORY_META[code].feeLabel, title: '', content: '', filterOptions: [], selectedFilterIndex: -1, selectedFilterIds: [], selectedFilterNames: [], error: '' })
    wx.setNavigationBarTitle({ title: category.name })
    this.loadFilters(code)
  },
  onInput(e: WechatMiniprogram.Input) { this.setData({ [String(e.currentTarget.dataset.field)]: e.detail.value } as any) },
  toggleFilter(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index); const option = this.data.filterOptions[index]
    if (!option) return
    const id = String(option.id)
    console.info('[publish] filter tap', { index, id, name: option.name, categoryCode: this.data.categoryCode })
    const selected = this.data.selectedFilterIndex === index
    const singleSelect = ['RENT_TRANSFER', 'OUTSOURCE'].includes(this.data.categoryCode)
    const ids = singleSelect ? (selected ? [] : [id]) : selected ? this.data.selectedFilterIds.filter(item => item !== id) : [...this.data.selectedFilterIds, id]
    const names = ids.map(item => this.data.filterOptions.find(optionItem => optionItem.id === item)?.name).filter(Boolean) as string[]
    this.setData({ selectedFilterIndex: selected ? -1 : index, selectedFilterIds: ids, selectedFilterNames: names, transferType: this.data.categoryCode === 'RENT_TRANSFER' ? names[0] || '' : this.data.transferType, garmentType: this.data.categoryCode === 'OUTSOURCE' ? names[0] || '' : this.data.garmentType })
  },
  selectGender(e: WechatMiniprogram.TouchEvent) { const gender = String(e.currentTarget.dataset.value || ''); console.info('[publish] gender tap', gender); this.setData({ gender }) },
  valueForSubmit() {
    const code = this.data.categoryCode
    const title = code === 'RESUME' ? `${this.data.resumeName || '求职者'}${this.data.jobSeeking ? `｜求${this.data.jobSeeking}` : '｜求职信息'}` : this.data.title.trim()
    const contactName = code === 'RESUME' ? this.data.resumeName.trim() : code === 'PROMOTION' ? this.data.merchantName.trim() : this.data.contactName.trim()
    const extraData = {
      schemaVersion: 'T02-A', categoryCode: code, subSiteId: this.data.subSiteId || null, subSiteName: this.data.subSiteName || null,
      filterOptionIds: this.data.selectedFilterIds, filterOptionNames: this.data.selectedFilterNames,
      jobPosition: this.data.jobPosition, jobCount: this.data.jobCount, salary: this.data.salary, transferType: this.data.transferType, area: this.data.area, price: this.data.price,
      garmentType: this.data.garmentType, process: this.data.process, quantity: this.data.quantity, unitPrice: this.data.unitPrice, deliveryDate: this.data.deliveryDate,
      sourceType: this.data.sourceType, demandQuantity: this.data.demandQuantity, priceRequirement: this.data.priceRequirement,
      resumeName: this.data.resumeName, age: this.data.age, gender: this.data.gender, jobSeeking: this.data.jobSeeking, expectedLocation: this.data.expectedLocation, experience: this.data.experience,
      merchantName: this.data.merchantName, service: this.data.service
    }
    return { title, contactName, extraData: JSON.stringify(extraData) }
  },
  submit() {
    if (this.data.submitting) return
    const value = this.valueForSubmit()
    if (!this.data.categoryId || !value.title.trim() || !this.data.content.trim() || !this.data.contactPhone.trim()) { this.setData({ error: '请填写标题、正文和联系电话' }); return }
    this.setData({ submitting: true, error: '' })
    api.createPost({ userId: 1, siteId: Number(this.data.subSiteId || this.data.siteId), categoryId: Number(this.data.categoryId), title: value.title.trim(), content: this.data.content.trim(), addressText: this.data.addressText.trim(), contactName: value.contactName || '未填写', contactPhone: this.data.contactPhone.trim(), extraData: value.extraData }).then(() => wx.showModal({ title: '提交成功', content: '信息已提交审核，审核通过后会显示在对应站点首页。', showCancel: false, success: () => wx.switchTab({ url: '/pages/home/index' }) })).catch(() => this.setData({ error: '提交失败，请稍后重试' })).finally(() => this.setData({ submitting: false }))
  }
})
