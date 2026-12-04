const app = getApp<IAppOption>()

export class ApiRequestError extends Error {
  constructor(public statusCode: number, public businessCode: number | undefined, public requestId: string | undefined, message: string) {
    super(message)
    this.name = 'ApiRequestError'
  }
}

export interface ApiResponse<T> { code: number; message: string; data: T; requestId: string }
export interface Category { id: string; code: string; name: string; sortOrder: number; enabled: boolean }
export interface Site { id: string; parentId?: string; level: number; name: string; officialName?: string; siteCode?: string; administrativeCode?: string; geoType?: string; aliases?: string; sourceUrl?: string; sortOrder: number; enabled: boolean; featured?: boolean; children?: Site[] }
export interface PostSummary {
  id: string; categoryId: string; categoryCode: string; categoryName: string; siteId: string; siteName: string
  title: string; content: string; addressText?: string; contactName: string; contactPhone?: string
  extraData: string; images: string[]; isPinned: boolean; pinType: 'FREE' | 'PAID' | 'NONE'; refreshAt?: string; publishedAt: string; createdAt: string; isFavorited: boolean
}
export interface PageResult<T> { list: T[]; total: number; page: number; pageSize: number; hasMore: boolean }
export interface FilterOption { id: string; code: string; name: string; sortOrder: number; enabled: boolean }
export interface FilterGroup { id: string; code: string; name: string; sortOrder: number; options: FilterOption[] }
export interface WalletPackage { coins: number; amountFen: number; amountLabel?: string }
export interface WalletBalance { userId: string; balanceCoins: number }
export interface WalletOrder { userId?: string; orderNo: string; coins: number; amountFen: number; status: string; paymentMode: string; orderId?: string }

function request<T>(url: string, options: WechatMiniprogram.RequestOption = {}): Promise<T> {
  return new Promise((resolve, reject) => {
    const requestUrl = `${app.globalData.apiBaseUrl}${url}`
    const method = options.method || 'GET'
    wx.request({
      ...options, url: requestUrl,
      success: (res) => {
        const body = res.data as Partial<ApiResponse<T>>
        const requestId = typeof body?.requestId === 'string' ? body.requestId : undefined
        const businessCode = typeof body?.code === 'number' ? body.code : undefined
        console.info('[api]', method, requestUrl, 'HTTP', res.statusCode, 'code', businessCode ?? 'invalid', 'requestId', requestId ?? '-')
        if (res.statusCode < 200 || res.statusCode >= 300) {
          const message = res.statusCode === 401 ? '登录已失效，请重新登录' : res.statusCode === 403 ? '暂无操作权限' : res.statusCode === 404 ? '接口不存在，请检查后端服务地址' : res.statusCode >= 500 ? '服务器异常，请稍后重试' : '请求失败'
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
  categories: () => request<Category[]>('/categories').then(categories => categories.map(category => ({ ...category, id: String(category.id) }))),
  sites: () => request<Site[]>('/sites').then(sites => sites.map(site => ({
    ...site,
    id: String(site.id),
    parentId: site.parentId == null ? undefined : String(site.parentId)
  }))),
  siteChildren: (siteId: string) => request<Site[]>(`/sites/${encodeURIComponent(siteId)}/children`).then(sites => sites.map(site => ({ ...site, id: String(site.id), parentId: site.parentId == null ? undefined : String(site.parentId) }))),
  posts: (params: { siteId?: string; subSiteId?: string; categoryId?: string; categoryCode?: string; filterOptionId?: string; keyword?: string; userId?: string; page?: number; pageSize?: number }) => {
    const query = Object.entries(params).filter(([, value]) => value !== undefined && value !== '').map(([key, value]) => `${key}=${encodeURIComponent(String(value))}`).join('&')
    return request<PageResult<PostSummary>>(`/posts${query ? `?${query}` : ''}`)
  },
  postDetail: (postId: string, userId = '1') => request<PostSummary>(`/posts/${encodeURIComponent(postId)}?userId=${encodeURIComponent(userId)}`),
  favorite: (postId: string, userId = '1') => request<{ postId: string; favorited: boolean }>('/favorites', { method: 'POST', data: { postId, userId } }),
  unfavorite: (postId: string, userId = '1') => request<{ postId: string; favorited: boolean }>(`/favorites/${postId}?userId=${userId}`, { method: 'DELETE' }),
  report: (data: { postId: string; reason: string; description?: string; clientRequestId: string; userId?: string }) => request<{ reportId: string; status: string }>('/reports', { method: 'POST', data }),
  createPost: (data: { userId: number; siteId: number; categoryId: number; title: string; content: string; addressText: string; contactName: string; contactPhone: string; imagesJson?: string; extraData?: string }) => request<{ postId: string; status: string }>('/posts', { method: 'POST', data }),
  publicConfig: () => request<{ serviceWechatId: string; serviceWechatQrPath?: string }>('/config/public'),
  walletPackages: () => request<WalletPackage[]>('/wallet/packages'),
  walletBalance: (userId = '1') => request<WalletBalance>(`/wallet?userId=${encodeURIComponent(userId)}`),
  walletOrders: (userId = '1') => request<WalletOrder[]>(`/wallet/orders?userId=${encodeURIComponent(userId)}`),
  createWalletRecharge: (data: { userId: number; coins: number; idempotencyKey: string; paymentMode?: string }) => request<WalletOrder>('/wallet/recharge-orders', { method: 'POST', data }),
  filterDictionaries: (categoryCode: string) => request<FilterGroup[]>(`/filter-dictionaries?categoryCode=${encodeURIComponent(categoryCode)}`).then(groups => groups.map(group => ({ ...group, id: String(group.id), options: group.options.map(option => ({ ...option, id: String(option.id) })) }))),
  categoryFilters: (categoryId: string) => request<FilterGroup[]>(`/categories/${encodeURIComponent(categoryId)}/filters`).then(groups => groups.map(group => ({ ...group, id: String(group.id), options: group.options.map(option => ({ ...option, id: String(option.id) })) })))
}
