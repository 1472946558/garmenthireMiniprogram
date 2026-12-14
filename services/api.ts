import { clearSession, getToken } from './session'

const app = getApp<IAppOption>()

export class ApiRequestError extends Error {
  constructor(public statusCode: number, public businessCode: number | undefined, public requestId: string | undefined, message: string) {
    super(message)
    this.name = 'ApiRequestError'
  }
}

export interface ApiResponse<T> { code: number; message: string; data: T; requestId: string }
export interface AuthUser { id: string; openid: string; nickname?: string; phone?: string; avatarUrl?: string; status?: string; merchantRole?: string }
export interface LoginResult { token: string; user: AuthUser; needPhone: boolean }
export interface Category { id: string; code: string; name: string; sortOrder: number; enabled: boolean }
export interface Site { id: string; parentId?: string; level: number; name: string; officialName?: string; siteCode?: string; administrativeCode?: string; geoType?: string; aliases?: string; sourceUrl?: string; sortOrder: number; enabled: boolean; featured?: boolean; children?: Site[] }
export interface PostSummary {
  id: string; userId: string; categoryId: string; categoryCode: string; categoryName: string; siteId: string; siteName: string
  title: string; content: string; contentText?: string; contentFormat?: 'PLAIN' | 'RICH'; certBadges?: string; status?: string; addressText?: string; contactName: string; contactPhone?: string
  extraData: string; images: string[]; videoUrl?: string; isPinned: boolean; pinType: 'FREE' | 'PAID' | 'NONE'; refreshAt?: string; publishedAt: string; expireAt?: string; createdAt: string; isFavorited: boolean
}
export interface PageResult<T> { list: T[]; total: number; page: number; pageSize: number; hasMore: boolean }
export interface FilterOption { id: string; code: string; name: string; sortOrder: number; enabled: boolean }
export interface FilterGroup { id: string; code: string; name: string; sortOrder: number; options: FilterOption[] }
export interface WalletPackage { coins: number; amountFen: number; amountLabel?: string }
export interface WalletBalance { userId: string; balanceCoins: number }
export interface WalletOrder { userId?: string; orderNo: string; coins: number; amountFen: number; status: string; paymentMode: string; orderId?: string }
export interface PinConfig { priceFen: number; dayHours: number; intervalMinutes: number; maxDays: number; maxTotalDays: number; shareTip: string }
export interface PinStatus { postId: string; pinned: boolean; pinType: string; endAt?: string; remainingDays: number; config: PinConfig }
export interface PinOrder { orderId: string; orderNo: string; postId: string; title: string; days: number; amountFen: number; status: string; paymentMode: string; createdAt?: string; paidAt?: string; pinEndAt?: string }
export interface MerchantIdentity { phone: string; name: string; role: string }
export interface MerchantPost { id: string; userId: string; title: string; content: string; contactName: string; contactPhone?: string; addressText?: string; status: string; securityStatus?: string; imagesJson?: string; videoUrl?: string; extraData?: string; categoryName: string; siteName: string; isPinned?: boolean; createdAt?: string; publishedAt?: string; expireAt?: string }
export interface CategoryField { id: string; categoryId: string; key: string; label: string; fieldType: 'TEXT' | 'TEXTAREA' | 'NUMBER' | 'SELECT'; required: boolean; placeholder?: string; options?: string[]; sortOrder: number; enabled: boolean }
export interface MyPost { id: string; title: string; contentText: string; status: string; categoryName: string; siteName: string; createdAt?: string; publishedAt?: string; expireAt?: string; pinEndAt?: string; rejectReason?: string }
export interface UploadResult { url: string; mediaType: string; size: number }
export interface MyCertification { id: number; type: string; status: string; rejectReason?: string; expireAt?: string; createdAt?: string; reviewedAt?: string }
export interface CertificationPayload { type: string; realName?: string; idNo?: string; idFrontUrl?: string; idBackUrl?: string; companyName?: string; creditCode?: string; licenseUrl?: string; legalPerson?: string; factoryName?: string; factoryAddress?: string; factoryPhotosJson?: string; contactPhone?: string; fieldVisit?: boolean }

type RequestOptions = WechatMiniprogram.RequestOption & { auth?: boolean }
function absoluteMediaUrl(value?: string): string | undefined {
  if (!value) return value
  if (/^(https?:|wxfile:|data:)/.test(value)) return value
  const origin = app.globalData.apiBaseUrl.replace(/\/api\/v1$/, '')
  return `${origin}${value.startsWith('/') ? '' : '/'}${value}`
}

function normalizePost(post: PostSummary): PostSummary {
  return {
    ...post,
    images: (post.images || []).map(image => absoluteMediaUrl(image) || image),
    videoUrl: absoluteMediaUrl(post.videoUrl)
  }
}


function request<T>(url: string, options: RequestOptions = {}): Promise<T> {
  return new Promise((resolve, reject) => {
    const { auth = true, ...requestOptions } = options
    const requestUrl = `${app.globalData.apiBaseUrl}${url}`
    const method = requestOptions.method || 'GET'
    const header: Record<string, string> = { ...(requestOptions.header as Record<string, string> || {}) }
    const token = auth ? getToken() : ''
    if (token) header.Authorization = `Bearer ${token}`
    wx.request({
      ...requestOptions, url: requestUrl, header,
      success: (res) => {
        const body = res.data as Partial<ApiResponse<T>>
        const requestId = typeof body?.requestId === 'string' ? body.requestId : undefined
        const businessCode = typeof body?.code === 'number' ? body.code : undefined
        console.info('[api]', method, requestUrl, 'HTTP', res.statusCode, 'code', businessCode ?? 'invalid', 'requestId', requestId ?? '-')
        if (res.statusCode === 401) clearSession()
        if (res.statusCode < 200 || res.statusCode >= 300) {
          const message = res.statusCode === 401 ? '登录已失效，请重新登录'
            : res.statusCode === 403 ? '请先登录或暂无操作权限'
              : res.statusCode === 404 ? '接口不存在，请检查后端服务地址'
                : res.statusCode >= 500 ? '服务器异常，请稍后重试' : '请求失败'
          reject(new ApiRequestError(res.statusCode, businessCode, requestId, message))
          return
        }
        if (businessCode !== 0 || !body || !('data' in body)) {
          reject(new ApiRequestError(res.statusCode, businessCode, requestId, body?.message || '响应数据格式错误'))
          return
        }
        resolve(body.data as T)
      }, fail: error => {
        console.error('[api]', method, requestUrl, 'NETWORK_ERROR', error)
        reject(new ApiRequestError(0, undefined, undefined, '网络连接失败，请检查后端是否已启动'))
      }
    })
  })
}

export const api = {
  login: (code: string) => request<LoginResult>('/auth/login', { method: 'POST', data: { code }, auth: false }),
  bindPhone: (code: string, phone?: string) => request<AuthUser>('/auth/phone', { method: 'POST', data: { code, phone } }),
  me: () => request<AuthUser>('/me'),
  logout: () => request<void>('/auth/logout', { method: 'POST' }),
  categories: () => request<Category[]>('/categories').then(categories => categories.map(category => ({ ...category, id: String(category.id) }))),
  categoryFields: (categoryId: string) => request<CategoryField[]>(`/categories/${encodeURIComponent(categoryId)}/fields`).then(fields => fields.map(field => ({ ...field, id: String(field.id), categoryId: String(field.categoryId), options: field.options || [] }))),
  sites: () => request<Site[]>('/sites').then(sites => sites.map(site => ({
    ...site,
    id: String(site.id),
    parentId: site.parentId == null ? undefined : String(site.parentId)
  }))),
  siteChildren: (siteId: string) => request<Site[]>(`/sites/${encodeURIComponent(siteId)}/children`).then(sites => sites.map(site => ({ ...site, id: String(site.id), parentId: site.parentId == null ? undefined : String(site.parentId) }))),
  posts: (params: { siteId?: string; subSiteId?: string; categoryId?: string; categoryCode?: string; filterOptionId?: string; keyword?: string; page?: number; pageSize?: number }) => {
    const query = Object.entries(params).filter(([, value]) => value !== undefined && value !== '').map(([key, value]) => `${key}=${encodeURIComponent(String(value))}`).join('&')
    return request<PageResult<PostSummary>>(`/posts${query ? `?${query}` : ''}`).then(result => ({ ...result, list: result.list.map(normalizePost) }))
  },
  postDetail: (postId: string) => request<PostSummary>(`/posts/${encodeURIComponent(postId)}`).then(normalizePost),
  favorite: (postId: string) => request<{ postId: string; favorited: boolean }>('/favorites', { method: 'POST', data: { postId } }),
  unfavorite: (postId: string) => request<{ postId: string; favorited: boolean }>(`/favorites/${postId}`, { method: 'DELETE' }),
  report: (data: { postId: string; reason: string; description?: string; clientRequestId: string }) => request<{ reportId: string; status: string }>('/reports', { method: 'POST', data }),
  createPost: (data: { siteId: number; categoryId: number; title: string; content: string; contentFormat?: 'PLAIN' | 'RICH'; addressText: string; contactName: string; contactPhone: string; imagesJson?: string; videoUrl?: string; extraData?: string }) => request<{ postId: string; status: string }>('/posts', { method: 'POST', data }),
  updatePost: (postId: string, data: { siteId: number; categoryId: number; title: string; content: string; contentFormat?: 'PLAIN' | 'RICH'; addressText: string; contactName: string; contactPhone: string; imagesJson?: string; videoUrl?: string; extraData?: string }) => request<{ postId: string; status: string }>(`/posts/${encodeURIComponent(postId)}`, { method: 'PUT', data }),
  deletePost: (postId: string) => request<void>(`/posts/${encodeURIComponent(postId)}`, { method: 'DELETE' }),
  publicConfig: () => request<{ serviceWechatId: string; serviceWechatQrPath?: string; serviceWechatPoster?: string }>('/config/public'),
  pinConfig: () => request<PinConfig>('/pin/config'),
  pinStatus: (postId: string) => request<PinStatus>(`/posts/${encodeURIComponent(postId)}/pin`),
  pinOrders: () => request<PinOrder[]>('/orders/pin'),
  createPinOrder: (data: { postId: number; days: number; idempotencyKey: string; paymentMode?: string }) => request<{ orderId: string; orderNo: string; days: number; amountFen: number; status: string }>('/orders/pin', { method: 'POST', data }),
  walletPackages: () => request<WalletPackage[]>('/wallet/packages'),
  walletBalance: () => request<WalletBalance>('/wallet'),
  walletOrders: () => request<WalletOrder[]>('/wallet/orders'),
  createWalletRecharge: (data: { coins: number; idempotencyKey: string; paymentMode?: string }) => request<WalletOrder>('/wallet/recharge-orders', { method: 'POST', data }),
  myCertifications: () => request<MyCertification[]>('/me/certifications'),
  submitCertification: (data: CertificationPayload) => request<void>('/certifications', { method: 'POST', data }),
  merchantMe: () => request<MerchantIdentity>('/merchant/me'),
  merchantPosts: (status?: string) => request<MerchantPost[]>(`/merchant/posts${status ? `?status=${encodeURIComponent(status)}` : ''}`),
  merchantApprove: (postId: string, note?: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}/approve`, { method: 'POST', data: { note } }),
  merchantReject: (postId: string, reason: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}/reject`, { method: 'POST', data: { reason } }),
  merchantBulkApprove: () => request<{ approved: number; skipped: number }>('/merchant/posts/approve-machine-passed', { method: 'POST' }),
  merchantPin: (postId: string, days = 30) => request<unknown>(`/merchant/posts/${encodeURIComponent(postId)}/pin`, { method: 'POST', data: { days } }),
  merchantCancelPin: (postId: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}/pin`, { method: 'DELETE' }),
  merchantRefresh: (postId: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}/refresh`, { method: 'POST' }),
  merchantOffline: (postId: string, reason?: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}/offline`, { method: 'POST', data: { reason } }),
  merchantDelete: (postId: string) => request<void>(`/merchant/posts/${encodeURIComponent(postId)}`, { method: 'DELETE' }),
  uploadFile: (filePath: string, mediaType: 'image' | 'video') => new Promise<UploadResult>((resolve, reject) => {
    const token = getToken()
    const origin = app.globalData.apiBaseUrl.replace(/\/api\/v1$/, '')
    wx.uploadFile({
      url: `${app.globalData.apiBaseUrl}/uploads`,
      filePath,
      name: 'file',
      formData: { mediaType },
      header: token ? { Authorization: `Bearer ${token}` } : {},
      success: res => {
        let body: Partial<ApiResponse<UploadResult>> = {}
        try { body = JSON.parse(res.data) } catch (_) {}
        if (res.statusCode === 401) clearSession()
        if (res.statusCode < 200 || res.statusCode >= 300 || body.code !== 0 || !body.data) {
          reject(new ApiRequestError(res.statusCode, body.code, body.requestId, body.message || '上传失败'))
          return
        }
        const url = body.data.url.startsWith('http') ? body.data.url : `${origin}${body.data.url}`
        resolve({ ...body.data, url })
      },
      fail: () => reject(new ApiRequestError(0, undefined, undefined, '上传失败，请检查网络'))
    })
  }),
  myPosts: () => request<MyPost[]>('/me/posts'),
  renewPost: (postId: string) => request<{ postId: string; status: string }>(`/posts/${encodeURIComponent(postId)}/renew`, { method: 'POST' }),
  filterDictionaries: (categoryCode: string) => request<FilterGroup[]>(`/filter-dictionaries?categoryCode=${encodeURIComponent(categoryCode)}`).then(groups => groups.map(group => ({ ...group, id: String(group.id), options: group.options.map(option => ({ ...option, id: String(option.id) })) }))),
  categoryFilters: (categoryId: string) => request<FilterGroup[]>(`/categories/${encodeURIComponent(categoryId)}/filters`).then(groups => groups.map(group => ({ ...group, id: String(group.id), options: group.options.map(option => ({ ...option, id: String(option.id) })) })))
}
