import { api, Category, Site } from '../../services/api'

Page({
  data: { categoryId: '', categoryName: '', siteId: '2', siteName: '海珠区', sites: [] as Site[], siteIndex: 0, title: '', content: '', addressText: '', contactName: '', contactPhone: '', submitting: false, error: '' },
  onLoad(query: { categoryId?: string; categoryCode?: string }) {
    api.categories().then(categories => {
      const category = categories.find(item => String(item.id) === String(query.categoryId) || item.code === query.categoryCode)
      if (category) this.setData({ categoryId: String(category.id), categoryName: category.name })
    })
    api.sites().then(sites => {
      const children = sites.filter(site => site.level === 2)
      const index = Math.max(0, children.findIndex(site => String(site.id) === '2'))
      this.setData({ sites: children, siteIndex: index, siteId: String(children[index]?.id || 2), siteName: children[index]?.name || '海珠区' })
    })
  },
  onInput(e: WechatMiniprogram.Input) { this.setData({ [e.currentTarget.dataset.field]: e.detail.value } as Partial<typeof this.data>) },
  onSiteChange(e: WechatMiniprogram.PickerChange) { const index = Number(e.detail.value); const site = this.data.sites[index]; if (site) this.setData({ siteIndex: index, siteId: String(site.id), siteName: site.name }) },
  submit() {
    if (this.data.submitting) return
    if (!this.data.categoryId || !this.data.title.trim() || !this.data.content.trim() || !this.data.contactName.trim()) { this.setData({ error: '请填写分类、标题、正文和联系人' }); return }
    this.setData({ submitting: true, error: '' })
    api.createPost({ userId: 1, siteId: Number(this.data.siteId), categoryId: Number(this.data.categoryId), title: this.data.title.trim(), content: this.data.content.trim(), addressText: this.data.addressText.trim(), contactName: this.data.contactName.trim(), contactPhone: this.data.contactPhone.trim() }).then(() => wx.showModal({ title: '提交成功', content: '信息已提交审核，审核通过后会显示在对应站点首页。', showCancel: false, success: () => wx.switchTab({ url: '/pages/home/index' }) })).catch(() => this.setData({ error: '提交失败，请稍后重试' })).finally(() => this.setData({ submitting: false }))
  }
})
