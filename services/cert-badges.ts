export interface CertBadge { code: string; label: string }

const LABELS: Record<string, string> = {
  FACTORY: '工厂认证',
  ENTERPRISE: '企业认证',
  REAL_NAME: '实名认证'
}

export function parseCertBadges(raw?: string): CertBadge[] {
  if (!raw) return []
  return raw.split(',').map(item => item.trim()).filter(Boolean).map(code => ({ code, label: LABELS[code] || code }))
}
