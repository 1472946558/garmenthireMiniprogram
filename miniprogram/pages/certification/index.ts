import { api, MyCertification } from '../../services/api'
import { ensureLogin, getToken } from '../../services/session'

const TYPES = [
  { code: 'REAL_NAME', name: '实名认证', desc: '核验个人身份，展示“实名认证”标签' },
  { code: 'ENTERPRISE', name: '企业认证', desc: '核验营业执照，展示“企业认证”标签' },
  { code: 'FACTORY', name: '工厂认证', desc: '核验工厂地址/设备，展示“工厂认证”标签' }
]

Page({
  data: {
    types: TYPES,
    activeType: 'REAL_NAME',
    my: [] as (MyCertification & { typeName: string; statusLabel: string; expireLabel: string })[],
    realName: '', idNo: '', idFrontUrl: '', idBackUrl: '',
    companyName: '', creditCode: '', licenseUrl: '', legalPerson: '',
    factoryName: '', factoryAddress: '', photos: [] as string[], contactPhone: '',
    uploading: false, submitting: false, error: '', loading: true
  },
  onShow() {
    if (!getToken()) { this.setData({ loading: false }); ensureLogin(); return }
    this.load()
  },
  load() {
    this.setData({ loading: true, error: '' })
    api.myCertifications()
      .then(my => this.setData({ my: my.map(item => this.decorate(item)), loading: false }))
      .catch((error: any) => this.setData({ loading: false, error: error?.message || '认证状态加载失败' }))
  },
  decorate(item: MyCertification) {
    return {
      ...item,
      typeName: this.typeName(item.type),
      statusLabel: this.statusLabel(item.status),
      expireLabel: item.expireAt ? this.formatDate(item.expireAt) : ''
    }
  },
  typeName(type: string) {
    return TYPES.find(item => item.code === type)?.name || type
  },
  statusLabel(status: string) {
    const labels: Record<string, string> = { PENDING: '审核中', APPROVED: '已通过', REJECTED: '已驳回', EXPIRED: '已过期', REVOKED: '已撤销' }
    return labels[status] || status
  },
  formatDate(value: string) {
    const date = new Date(value)
    return Number.isNaN(date.valueOf()) ? value : `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  },
  selectType(event: WechatMiniprogram.TouchEvent) {
    this.setData({ activeType: String(event.currentTarget.dataset.type), error: '' })
  },
  onInput(event: WechatMiniprogram.Input) {
    this.setData({ [String(event.currentTarget.dataset.field)]: event.detail.value } as any)
  },
  chooseDoc(event: WechatMiniprogram.TouchEvent) {
    if (this.data.uploading) return
    const field = String(event.currentTarget.dataset.field)
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: result => {
        const path = result.tempFiles?.[0]?.tempFilePath
        if (!path) return
        this.setData({ uploading: true })
        api.uploadFile(path, 'image')
          .then(uploaded => this.setData({ [field]: uploaded.url, uploading: false } as any))
          .catch((error: any) => this.setData({ uploading: false, error: error?.message || '图片上传失败' }))
      }
    })
  },
  chooseFactoryPhoto() {
    if (this.data.uploading || this.data.photos.length >= 6) return
    wx.chooseMedia({
      count: 6 - this.data.photos.length,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: result => {
        const paths = (result.tempFiles || []).map((item: any) => item.tempFilePath).filter(Boolean)
        if (!paths.length) return
        this.setData({ uploading: true })
        Promise.all(paths.map((path: string) => api.uploadFile(path, 'image')))
          .then(uploaded => this.setData({ photos: [...this.data.photos, ...uploaded.map(item => item.url)], uploading: false }))
          .catch((error: any) => this.setData({ uploading: false, error: error?.message || '图片上传失败' }))
      }
    })
  },
  removePhoto(event: WechatMiniprogram.TouchEvent) {
    const index = Number(event.currentTarget.dataset.index)
    this.setData({ photos: this.data.photos.filter((_, itemIndex) => itemIndex !== index) })
  },
  submit() {
    if (this.data.submitting) return
    const type = this.data.activeType
    if (!this.data.contactPhone.trim()) { this.setData({ error: '请填写联系电话' }); return }
    if (type === 'REAL_NAME') {
      if (!this.data.realName.trim() || !this.data.idNo.trim()) { this.setData({ error: '请填写姓名和身份证号' }); return }
      if (!this.data.idFrontUrl || !this.data.idBackUrl) { this.setData({ error: '请上传身份证正反面' }); return }
    }
    if (type === 'ENTERPRISE') {
      if (!this.data.companyName.trim() || !this.data.creditCode.trim() || !this.data.licenseUrl) { this.setData({ error: '请填写企业名称、信用代码并上传营业执照' }); return }
    }
    if (type === 'FACTORY') {
      if (!this.data.factoryName.trim() || !this.data.factoryAddress.trim()) { this.setData({ error: '请填写工厂名称和地址' }); return }
    }
    this.setData({ submitting: true, error: '' })
    api.submitCertification({
      type,
      realName: this.data.realName.trim(), idNo: this.data.idNo.trim(),
      idFrontUrl: this.data.idFrontUrl, idBackUrl: this.data.idBackUrl,
      companyName: this.data.companyName.trim(), creditCode: this.data.creditCode.trim(),
      licenseUrl: this.data.licenseUrl, legalPerson: this.data.legalPerson.trim(),
      factoryName: this.data.factoryName.trim(), factoryAddress: this.data.factoryAddress.trim(),
      factoryPhotosJson: JSON.stringify(this.data.photos),
      contactPhone: this.data.contactPhone.trim()
    }).then(() => {
      wx.showToast({ title: '已提交审核', icon: 'success' })
      this.setData({ submitting: false })
      this.load()
    }).catch((error: any) => this.setData({ submitting: false, error: error?.message || '提交失败' }))
  }
})
