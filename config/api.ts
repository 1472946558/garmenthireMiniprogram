export type ApiEnvironment = 'local' | 'lan' | 'production'

// 微信开发者工具使用 local；真机联调时切换为 lan 并填写局域网地址；正式环境切换为 production。
export const API_ENV: ApiEnvironment = 'local'

const API_BASE_URLS: Record<ApiEnvironment, string> = {
  local: 'http://127.0.0.1:18085/api/v1',
  lan: 'http://192.168.1.100:18085/api/v1',
  production: 'https://api.example.com/api/v1'
}

export const API_BASE_URL = API_BASE_URLS[API_ENV]
