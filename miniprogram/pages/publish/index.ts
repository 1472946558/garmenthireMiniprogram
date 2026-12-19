import { api, Category, CategoryField, FilterOption, Site } from '../../services/api'
import { ensureLogin } from '../../services/session'
import { PUBLISH_CATEGORY_META, PUBLISH_CATEGORY_ORDER, PublishCategoryCode } from './form-config'
import { DEFAULT_SITE_ID, DEFAULT_SITE_NAME } from '../../config/site'
import { buildSiteGroups, canHaveThirdLevel, findSite, SiteGroup } from '../../services/sites'

Page({
  data: {
    categoryId: '', categoryCode: 'RECRUIT' as PublishCategoryCode, categoryName: '招工', formTitle: '发布招工', feeLabel: '免费',
    categories: [] as Category[], categoryMeta: PUBLISH_CATEGORY_META, businessFields: [] as Array<CategoryField & { value: string; optionIndex: number }>,
    siteId: DEFAULT_SITE_ID, siteName: DEFAULT_SITE_NAME, parentSiteId: DEFAULT_SITE_ID, siteGroups: [] as SiteGroup[],
    subSiteId: '', subSiteName: '', subSites: [] as Site[],
    showSitePicker: false, pickerSiteId: '', pickerSiteName: '', pickerSubSites: [] as Site[],
    filterOptions: [] as FilterOption[], selectedFilterIndex: -1, selectedFilterIds: [] as string[], selectedFilterNames: [] as string[],
    title: '', content: '', contentText: '', contentFormat: 'PLAIN' as 'PLAIN' | 'RICH', addressText: '', contactName: '', contactPhone: '',
    jobPosition: '', jobCount: '', salary: '', transferType: '', area: '', price: '', garmentType: '', process: '', quantity: '', unitPrice: '', deliveryDate: '',
    sourceType: '', demandQuantity: '', priceRequirement: '', merchantName: '', service: '',
    resumeName: '', age: '', gender: '', jobSeeking: '', nativePlace: '', expectedSalary: '', expectedLocation: '', experience: '',
    images: [] as string[], videoUrl: '', videoName: '', uploadingImage: false, uploadingVideo: false,
    editPostId: '', submitting: false, error: ''
  },
  onLoad(query: { id?: string; categoryId?: string; categoryCode?: string }) {
    if (query.id) {
      this.setData({ editPostId: query.id })
      this.loadEdit(query.id)
      return
    }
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
  loadEdit(postId: string) {
    Promise.all([api.postDetail(postId), api.categories(), api.sites()])
      .then(([post, categories, sites]) => {
        const ordered = PUBLISH_CATEGORY_ORDER.map(code => categories.find(item => item.code === code)).filter(Boolean) as Category[]
        const code = (post.categoryCode || 'RECRUIT') as PublishCategoryCode
        const category = ordered.find(item => item.code === code) || ordered[0]
        const postSite = sites.find(site => String(site.id) === String(post.siteId))
        const parent = postSite?.level === 3 ? sites.find(site => String(site.id) === String(postSite.parentId)) : postSite
        const siteGroups = buildSiteGroups(sites)
        const parentId = parent ? String(parent.id) : String(post.siteId)
        const hasThird = canHaveThirdLevel(parent)
        let extra: Record<string, any> = {}
        try { extra = post.extraData ? JSON.parse(post.extraData) : {} } catch (_) { extra = {} }
        const selectedIds = Array.isArray(extra.filterOptionIds) ? extra.filterOptionIds.map(String) : []
        const selectedNames = Array.isArray(extra.filterOptionNames) ? extra.filterOptionNames.map(String) : []
        const contactName = post.contactName === '未填写' ? '' : (post.contactName || '')
        this.setData({
          editPostId: postId,
          categories: ordered,
          categoryId: String(post.categoryId), categoryCode: code, categoryName: post.categoryName,
          formTitle: `编辑${post.categoryName}`, feeLabel: '免费',
          siteGroups, siteId: parentId, siteName: parent?.name || post.siteName, parentSiteId: parentId,
          subSiteId: hasThird && postSite?.level === 3 ? String(post.siteId) : '', subSiteName: hasThird && postSite?.level === 3 ? postSite.name : '',
          subSites: [],
          title: post.title, content: post.content, contentText: post.contentText || '', contentFormat: post.contentFormat || 'PLAIN',
          addressText: post.addressText || '', contactName, contactPhone: post.contactPhone || '',
          images: post.images || [], videoUrl: post.videoUrl || '', videoName: '',
          jobPosition: extra.jobPosition || '', jobCount: extra.jobCount || '', salary: extra.salary || '',
          transferType: extra.transferType || '', area: extra.area || '', price: extra.price || '',
          garmentType: extra.garmentType || '', process: extra.process || '', quantity: extra.quantity || '',
          unitPrice: extra.unitPrice || '', deliveryDate: extra.deliveryDate || '',
          sourceType: extra.sourceType || '', demandQuantity: extra.demandQuantity || '', priceRequirement: extra.priceRequirement || '',
          merchantName: extra.merchantName || (code === 'PROMOTION' ? contactName : ''), service: extra.service || '',
          resumeName: extra.resumeName || (code === 'RESUME' ? contactName : ''), age: extra.age || '', gender: extra.gender || '',
          jobSeeking: extra.jobSeeking || '', nativePlace: extra.nativePlace || '', expectedSalary: extra.expectedSalary || '', expectedLocation: extra.expectedLocation || '', experience: extra.experience || '',
          selectedFilterIds: selectedIds, selectedFilterNames: selectedNames, selectedFilterIndex: -1
        })
        wx.setNavigationBarTitle({ title: `编辑${post.categoryName}` })
        this.loadFields(String(post.categoryId), extra)
        this.loadFilters(code)
        if (hasThird && parent) api.siteChildren(String(parent.id)).then(subSites => this.setData({ subSites })).catch(() => {})
      })
      .catch((error: any) => this.setData({ error: error?.message || '信息加载失败' }))
  },

  loadCategories(categoryId?: string, categoryCode?: string) {
    api.categories().then(categories => {
      const ordered = PUBLISH_CATEGORY_ORDER.map(code => categories.find(item => item.code === code)).filter(Boolean) as Category[]
      const requested = categoryCode as PublishCategoryCode
      const requestedCode = PUBLISH_CATEGORY_ORDER.includes(requested) ? requested : ordered.find(item => String(item.id) === String(categoryId))?.code as PublishCategoryCode || 'RECRUIT'
      const category = ordered.find(item => item.code === requestedCode) || ordered[0]
      if (!category) return
      const code = category.code as PublishCategoryCode
      this.setData({ categories: ordered, categoryId: String(category.id), categoryCode: code, categoryName: category.name, formTitle: PUBLISH_CATEGORY_META[code].title, feeLabel: '免费' })
      wx.setNavigationBarTitle({ title: category.name })
      this.loadFields(String(category.id))
      this.loadFilters(category.code)
    }).catch(() => this.setData({ error: '分类加载失败，请稍后重试' }))
  },
  loadSites() {
    api.sites().then(sites => {
      const siteGroups = buildSiteGroups(sites)
      const stored = wx.getStorageSync('selectedSite') as { id?: string; name?: string } | undefined
      let selected = stored?.id ? findSite(sites, String(stored.id)) : undefined
      if (selected?.level === 1) selected = undefined
      if (!selected) selected = findSite(sites, DEFAULT_SITE_ID)
      if (!selected) selected = sites.find(site => site.level === 2 && site.name === DEFAULT_SITE_NAME)
      if (!selected) selected = siteGroups[0]?.children[0]
      const parent = selected?.level === 3 ? findSite(sites, String(selected.parentId || '')) : selected
      const parentId = parent ? String(parent.id) : DEFAULT_SITE_ID
      this.setData({
        siteGroups,
        siteId: parentId,
        siteName: parent?.name || DEFAULT_SITE_NAME,
        parentSiteId: parentId,
        subSiteId: '',
        subSiteName: '',
        subSites: []
      })
      if (canHaveThirdLevel(parent)) this.loadSubSites(parentId)
    }).catch(() => this.setData({ error: '站点加载失败，请稍后重试' }))
  },
  loadSubSites(siteId: string) {
    api.siteChildren(siteId).then(subSites => this.setData({ subSites, subSiteId: '', subSiteName: '' })).catch(() => this.setData({ subSites: [], subSiteId: '', subSiteName: '' }))
  },
  openSitePicker() {
    const parentSiteId = this.data.parentSiteId || this.data.siteId
    const parent = this.data.siteGroups.flatMap(group => group.children).find(site => String(site.id) === String(parentSiteId))
    this.setData({
      showSitePicker: true,
      pickerSiteId: parentSiteId,
      pickerSiteName: parent?.name || this.data.siteName,
      pickerSubSites: canHaveThirdLevel(parent) ? this.data.subSites : []
    })
  },
  closeSitePicker() { this.setData({ showSitePicker: false }) },
  noop() {},
  selectPickerSite(e: WechatMiniprogram.TouchEvent) {
    const siteId = String(e.currentTarget.dataset.siteId || '')
    const site = this.data.siteGroups.flatMap(group => group.children).find(item => String(item.id) === siteId)
    if (!site) return
    this.setData({ pickerSiteId: siteId, pickerSiteName: site.name, pickerSubSites: [] })
    if (canHaveThirdLevel(site)) {
      api.siteChildren(siteId).then(subSites => this.setData({ pickerSubSites: subSites })).catch(() => this.setData({ pickerSubSites: [] }))
    }
  },
  selectPickerSubSite(e: WechatMiniprogram.TouchEvent) {
    const subSiteId = String(e.currentTarget.dataset.siteId || '')
    const subSite = this.data.pickerSubSites.find(item => String(item.id) === subSiteId)
    if (!subSite) return
    this.setData({
      siteId: this.data.pickerSiteId,
      siteName: this.data.pickerSiteName,
      parentSiteId: this.data.pickerSiteId,
      subSites: this.data.pickerSubSites,
      subSiteId,
      subSiteName: subSite.name,
      showSitePicker: false
    })
  },
  usePickerSiteOnly() {
    if (!this.data.pickerSiteId) return
    this.setData({
      siteId: this.data.pickerSiteId,
      siteName: this.data.pickerSiteName,
      parentSiteId: this.data.pickerSiteId,
      subSites: this.data.pickerSubSites,
      subSiteId: '',
      subSiteName: '',
      showSitePicker: false
    })
  },
  loadFields(categoryId: string, values: Record<string, any> = {}) {
    api.categoryFields(categoryId).then(fields => {
      const businessFields = fields.map(field => {
        const value = String(values[field.key] == null ? '' : values[field.key])
        const optionIndex = field.fieldType === 'SELECT' ? Math.max(0, (field.options || []).indexOf(value)) : 0
        return { ...field, value, optionIndex }
      })
      this.setData({ businessFields })
    }).catch(() => this.setData({ error: '业务字段加载失败，请稍后重试' }))
  },
  onBusinessInput(event: WechatMiniprogram.Input) {
    const index = Number(event.currentTarget.dataset.index)
    this.setData({ [`businessFields[${index}].value`]: event.detail.value })
  },
  onBusinessPicker(event: WechatMiniprogram.PickerChange) {
    const index = Number(event.currentTarget.dataset.index)
    const field = this.data.businessFields[index]
    if (!field) return
    const optionIndex = Number(event.detail.value)
    this.setData({
      [`businessFields[${index}].optionIndex`]: optionIndex,
      [`businessFields[${index}].value`]: field.options?.[optionIndex] || ''
    })
  },
  loadFilters(categoryCode: string) {
    const needsDictionary = categoryCode === 'OUTSOURCE'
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
  onInput(e: WechatMiniprogram.Input) {
    const field = String(e.currentTarget.dataset.field)
    this.setData({ [field]: e.detail.value, ...(field === 'content' ? { contentText: e.detail.value } : {}) } as any)
  },
  selectFormat(event: WechatMiniprogram.TouchEvent) {
    const format = String(event.currentTarget.dataset.format) as 'PLAIN' | 'RICH'
    if (format === this.data.contentFormat) return
    if (format === 'PLAIN') {
      const plain = this.data.contentText || this.data.content.replace(/<[^>]+>/g, '')
      this.setData({ contentFormat: 'PLAIN', content: plain, contentText: plain })
      return
    }
    this.setData({ contentFormat: 'RICH' })
    setTimeout(() => {
      wx.createSelectorQuery().select('#editor').context((result: any) => {
        if (result?.context) result.context.setContents({ html: this.data.content || '<p></p>' })
      }).exec()
    }, 120)
  },
  onEditorInput(event: any) {
    this.setData({ content: event.detail.html || '', contentText: event.detail.text || '' })
  },
  formatEditor(event: WechatMiniprogram.TouchEvent) {
    const command = String(event.currentTarget.dataset.command)
    wx.createSelectorQuery().select('#editor').context((result: any) => {
      if (result?.context) result.context.format(command)
    }).exec()
  },
  toggleFilter(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index); const option = this.data.filterOptions[index]
    if (!option) return
    const id = String(option.id)
    console.info('[publish] filter tap', { index, id, name: option.name, categoryCode: this.data.categoryCode })
    const selected = this.data.selectedFilterIndex === index
    const singleSelect = this.data.categoryCode === 'OUTSOURCE'
    const ids = singleSelect ? (selected ? [] : [id]) : selected ? this.data.selectedFilterIds.filter(item => item !== id) : [...this.data.selectedFilterIds, id]
    const names = ids.map(item => this.data.filterOptions.find(optionItem => optionItem.id === item)?.name).filter(Boolean) as string[]
    this.setData({ selectedFilterIndex: selected ? -1 : index, selectedFilterIds: ids, selectedFilterNames: names, transferType: this.data.categoryCode === 'RENT_TRANSFER' ? names[0] || '' : this.data.transferType, garmentType: this.data.categoryCode === 'OUTSOURCE' ? names[0] || '' : this.data.garmentType })
  },
  selectGender(e: WechatMiniprogram.TouchEvent) { const gender = String(e.currentTarget.dataset.value || ''); console.info('[publish] gender tap', gender); this.setData({ gender }) },
  chooseImages() {
    if (!ensureLogin() || this.data.uploadingImage) return
    const remain = 6 - this.data.images.length
    if (remain <= 0) { wx.showToast({ title: '最多 6 张图片', icon: 'none' }); return }
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: result => {
        const files = (result.tempFiles || []).map((file: any) => file.tempFilePath).filter(Boolean)
        if (!files.length) return
        this.setData({ uploadingImage: true })
        Promise.all(files.map((file: string) => api.uploadFile(file, 'image')))
          .then(uploaded => this.setData({ images: [...this.data.images, ...uploaded.map(item => item.url)], uploadingImage: false }))
          .catch((error: any) => this.setData({ uploadingImage: false, error: error?.message || '图片上传失败' }))
      }
    })
  },
  previewImage(event: WechatMiniprogram.TouchEvent) {
    const index = Number(event.currentTarget.dataset.index)
    if (this.data.images[index]) wx.previewImage({ current: this.data.images[index], urls: this.data.images })
  },
  removeImage(event: WechatMiniprogram.TouchEvent) {
    const index = Number(event.currentTarget.dataset.index)
    this.setData({ images: this.data.images.filter((_, itemIndex) => itemIndex !== index) })
  },
  chooseVideo() {
    if (!ensureLogin() || this.data.uploadingVideo) return
    if (this.data.videoUrl) { wx.showToast({ title: '最多 1 个视频', icon: 'none' }); return }
    wx.chooseMedia({
      count: 1,
      mediaType: ['video'],
      sourceType: ['album', 'camera'],
      maxDuration: 60,
      success: result => {
        const file = result.tempFiles?.[0] as any
        if (!file?.tempFilePath) return
        if (Number(file.duration || 0) > 60) { this.setData({ error: '视频不能超过 60 秒' }); return }
        if (Number(file.size || 0) > 100 * 1024 * 1024) { this.setData({ error: '视频不能超过 100MB' }); return }
        this.setData({ uploadingVideo: true })
        api.uploadFile(file.tempFilePath, 'video')
          .then(uploaded => this.setData({ videoUrl: uploaded.url, videoName: file.name || '视频', uploadingVideo: false }))
          .catch((error: any) => this.setData({ uploadingVideo: false, error: error?.message || '视频上传失败' }))
      }
    })
  },
  removeVideo() { this.setData({ videoUrl: '', videoName: '' }); },
  valueForSubmit() {
    const code = this.data.categoryCode
    const dynamic: Record<string, string> = {}
    this.data.businessFields.forEach(field => { dynamic[field.key] = String(field.value || '').trim() })
    const resumeName = dynamic.resumeName || ''
    const jobSeeking = dynamic.jobSeeking || ''
    const plain = (this.data.contentFormat === 'RICH' ? this.data.contentText : this.data.content).replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
    const hasTitleInput = code === 'RECRUIT' || code === 'OUTSOURCE'
    const autoTitle = plain.slice(0, 30) || '信息'
    const title = code === 'RESUME'
      ? `${resumeName || '求职者'}${jobSeeking ? `｜求${jobSeeking}` : '｜求职信息'}`
      : (hasTitleInput ? (this.data.title.trim() || autoTitle) : autoTitle)
    const contactName = code === 'RESUME' ? resumeName : this.data.contactName.trim()
    const extraData = {
      ...dynamic,
      schemaVersion: 'T02-A', categoryCode: code, subSiteId: this.data.subSiteId || null, subSiteName: this.data.subSiteName || null,
      filterOptionIds: this.data.selectedFilterIds, filterOptionNames: this.data.selectedFilterNames
    }
    return { title, contactName, extraData: JSON.stringify(extraData) }
  },
  submit() {
    if (this.data.submitting) return
    if (this.data.uploadingImage || this.data.uploadingVideo) { this.setData({ error: '请等待图片/视频上传完成' }); return }
    if (!ensureLogin()) return
    const value = this.valueForSubmit()
    const bodyText = this.data.contentFormat === 'RICH' ? this.data.contentText : this.data.content
    const missingField = this.data.businessFields.find(field => field.required && !String(field.value || '').trim())
    const missingContact = this.data.categoryCode === 'PROMOTION' && !value.contactName.trim()
    if (!this.data.categoryId || !bodyText.trim() || missingField || missingContact) {
      this.setData({ error: missingField ? `请填写${missingField.label}` : missingContact ? '请填写联系人' : '请填写正文' })
      return
    }
    this.setData({ submitting: true, error: '' })
    const payload = { siteId: Number(this.data.subSiteId || this.data.siteId), categoryId: Number(this.data.categoryId), title: value.title.trim(), content: this.data.content.trim(), contentFormat: this.data.contentFormat, addressText: this.data.categoryCode === 'RESUME' ? '' : this.data.addressText.trim(), contactName: value.contactName || '', contactPhone: this.data.contactPhone.trim(), imagesJson: JSON.stringify(this.data.categoryCode === 'RESUME' ? [] : this.data.images), videoUrl: this.data.categoryCode === 'RESUME' ? '' : this.data.videoUrl, extraData: value.extraData }
    const request = this.data.editPostId ? api.updatePost(this.data.editPostId, payload) : api.createPost(payload)
    request
      .then(result => wx.showModal({
        title: result.status === 'PUBLISHED' ? (this.data.editPostId ? '修改成功' : '发布成功') : (this.data.editPostId ? '修改已提交' : '提交成功'),
        content: result.status === 'PUBLISHED' ? '信息已通过低风险自动审核，已展示在首页。' : '信息已提交审核，审核通过后会显示在对应站点首页。',
        showCancel: false,
        success: () => this.data.editPostId ? wx.navigateBack({ delta: 1 }) : wx.switchTab({ url: '/pages/home/index' })
      }))
      .catch((error: any) => {
        const expired = error?.statusCode === 401
        this.setData({ error: expired ? '登录已失效，请重新登录后再提交' : (error?.message || '提交失败，请稍后重试') })
        if (expired) wx.showModal({ title: '登录已失效', content: '请重新登录后再提交。', showCancel: false, success: () => wx.navigateTo({ url: '/pages/login/index' }) })
      })
      .finally(() => this.setData({ submitting: false }))
  }
})
