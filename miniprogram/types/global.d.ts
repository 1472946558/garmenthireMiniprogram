import type { AuthUser } from '../services/session'

declare global {
  interface IAppOption {
    globalData: {
      apiBaseUrl: string
      selectedSiteId: string
      selectedSiteName: string
      token: string
      user: AuthUser | null
    }
  }
}

export {}
