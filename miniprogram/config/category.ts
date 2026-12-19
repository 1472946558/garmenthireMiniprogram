export type CategoryCode = 'RECRUIT' | 'OUTSOURCE' | 'SOURCE' | 'RENT_TRANSFER' | 'RESUME' | 'PROMOTION'

export const DEFAULT_CATEGORY_CODE: CategoryCode = 'RECRUIT'

// 首页与发布页共用的分类顺序，必须与后端categories.sort_order保持一致。
export const CATEGORY_ORDER: CategoryCode[] = ['RECRUIT', 'OUTSOURCE', 'SOURCE', 'RENT_TRANSFER', 'RESUME', 'PROMOTION']

// 需要用户手填标题的分类；其他分类由内容自动生成，不在前台重复展示标题。
export const TITLE_INPUT_CATEGORIES: string[] = ['RECRUIT', 'OUTSOURCE']
export const TITLELESS_CATEGORIES: string[] = ['SOURCE', 'RENT_TRANSFER', 'RESUME', 'PROMOTION']

// 这些分类不请求额外筛选字典。
export const NO_FILTER_CATEGORIES: string[] = ['RECRUIT', 'RENT_TRANSFER', 'RESUME']
