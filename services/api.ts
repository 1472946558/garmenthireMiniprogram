const app = getApp<IAppOption>()

export interface ApiResponse<T> { code: number; message: string; data: T; requestId: string }
export interface Category { id: string; code: string; name: string; sortOrder: number; enabled: boolean }
export interface Site { id: string; parentId?: string; level: number; name: string; sortOrder: number; enabled: boolean; children?: Site[] }
export interface PostSummary {
  id: string; categoryId: string; categoryCode: string; categoryName: string; siteId: string; siteName: string
  title: string; content: string; addressText?: string; contactName: string; contactPhone?: string
  extraData: string; images: string[]; isPinned: boolean; pinType: 'FREE' | 'PAID' | 'NONE'; refreshAt?: string; publishedAt: string; createdAt: string; isFavorited: boolean
}
export interface PageResult<T> { list: T[]; total: number; page: number; pageSize: number; hasMore: boolean }

function request<T>(url: string, options: WechatMiniprogram.RequestOption = {}): Promise<T> {
  return new Promise((resolve, reject) => {
    wx.request({
      ...options, url: `${app.globalData.apiBaseUrl}${url}`,
      success: (res) => {
        const body = res.data as ApiResponse<T>
        if (body?.code === 0) resolve(body.data)
        else reject(new Error(body?.message || '请求失败'))
      }, fail: reject
    })
  })
}

export const api = {
  categories: () => request<Category[]>('/categories'),
  sites: () => request<Site[]>('/sites').then(sites => sites.map(site => ({
    ...site,
    id: String(site.id),
    parentId: site.parentId == null ? undefined : String(site.parentId)
  }))),
  posts: (params: { siteId?: string; categoryId?: string; categoryCode?: string; keyword?: string; userId?: string; page?: number; pageSize?: number }) => {
    const query = Object.entries(params).filter(([, value]) => value !== undefined && value !== '').map(([key, value]) => `${key}=${encodeURIComponent(String(value))}`).join('&')
    return request<PageResult<PostSummary>>(`/posts${query ? `?${query}` : ''}`)
  },
  favorite: (postId: string, userId = '1') => request<{ postId: string; favorited: boolean }>('/favorites', { method: 'POST', data: { postId, userId } }),
  unfavorite: (postId: string, userId = '1') => request<{ postId: string; favorited: boolean }>(`/favorites/${postId}?userId=${userId}`, { method: 'DELETE' }),
  report: (data: { postId: string; reason: string; description?: string; clientRequestId: string; userId?: string }) => request<{ reportId: string; status: string }>('/reports', { method: 'POST', data }),
  createPost: (data: { userId: number; siteId: number; categoryId: number; title: string; content: string; addressText: string; contactName: string; contactPhone: string; imagesJson?: string; extraData?: string }) => request<{ postId: string; status: string }>('/posts', { method: 'POST', data }),
  publicConfig: () => request<{ serviceWechatId: string }>('/config/public')
}
