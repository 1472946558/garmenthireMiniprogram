import { PostSummary } from './api'

// 这些分类不再提供标题输入框，发布页自动生成的标题只用于审核/搜索，不在前台重复展示。
export const TITLELESS_CATEGORIES = ['RESUME', 'RENT_TRANSFER', 'SOURCE', 'PROMOTION']

export interface ResumeField {
  label: string
  value: string
}

export interface ResumeDisplay {
  nameLine: string
  dateLabel: string
  fields: ResumeField[]
}

export interface PostDisplay {
  displayTitle: string
  showTitle: boolean
  resume: ResumeDisplay
}

export function parseExtraData(raw?: string): Record<string, any> {
  if (!raw) return {}
  try {
    const value = JSON.parse(raw)
    return value && typeof value === 'object' && !Array.isArray(value) ? value as Record<string, any> : {}
  } catch (_) {
    return {}
  }
}

function plainText(value?: string): string {
  return (value || '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
}

export function displayTitleFor(categoryCode: string, title: string, contentText?: string, content?: string): string {
  if (TITLELESS_CATEGORIES.includes(categoryCode)) return ''
  const normalizedTitle = (title || '').trim()
  if (!normalizedTitle) return ''
  const body = plainText(contentText || content)
  if (body && body.startsWith(normalizedTitle)) return ''
  return normalizedTitle
}

export function timeAgoLabel(value?: string, now = Date.now()): string {
  if (!value) return ''
  const timestamp = new Date(value).getTime()
  if (!Number.isFinite(timestamp)) return ''
  const diff = Math.max(0, now - timestamp)
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  if (diff < minute) return '刚刚'
  if (diff < hour) return `${Math.floor(diff / minute)}分钟前`
  if (diff < day) return `${Math.floor(diff / hour)}小时前`
  const days = Math.floor(diff / day)
  if (days < 7) return `${days}天前`
  if (days < 30) return `${Math.floor(days / 7)}周前`
  if (days < 365) return `${Math.floor(days / 30)}个月前`
  return `${Math.floor(days / 365)}年前`
}

export function resumeDisplayFor(post: PostSummary): ResumeDisplay {
  const extra = parseExtraData(post.extraData)
  const name = String(extra.resumeName || post.contactName || '').trim() || '求职者'
  const gender = String(extra.gender || '').trim()
  const showGender = gender && gender !== '不公开'
  const valueOf = (key: string) => String(extra[key] || '').trim() || '未填写'
  return {
    nameLine: `${name}${showGender ? `(${gender})` : ''}`,
    dateLabel: timeAgoLabel(post.publishedAt || post.createdAt),
    fields: [
      { label: '年龄', value: valueOf('age') },
      { label: '意向岗位', value: valueOf('jobSeeking') },
      { label: '籍贯', value: valueOf('nativePlace') },
      { label: '期望薪资', value: valueOf('expectedSalary') },
      { label: '期望地点', value: valueOf('expectedLocation') }
    ]
  }
}

export function decoratePost(post: PostSummary): PostSummary & PostDisplay {
  const displayTitle = displayTitleFor(post.categoryCode, post.title, post.contentText, post.content)
  return {
    ...post,
    displayTitle,
    showTitle: Boolean(displayTitle),
    resume: resumeDisplayFor(post)
  }
}

export function titleIsDuplicate(title: string, content: string): boolean {
  const normalizedTitle = (title || '').trim()
  const body = (content || '').trim()
  return Boolean(normalizedTitle && body && body.startsWith(normalizedTitle))
}
