export type PublishCategoryCode = 'RECRUIT' | 'RENT_TRANSFER' | 'OUTSOURCE' | 'SOURCE' | 'RESUME' | 'PROMOTION'

export const PUBLISH_CATEGORY_ORDER: PublishCategoryCode[] = ['RECRUIT', 'RENT_TRANSFER', 'OUTSOURCE', 'SOURCE', 'RESUME', 'PROMOTION']

export const PUBLISH_CATEGORY_META: Record<PublishCategoryCode, { title: string; feeLabel: string }> = {
  RECRUIT: { title: '发布招工', feeLabel: '¥10.00' },
  RENT_TRANSFER: { title: '发布出租/转让', feeLabel: '免费' },
  OUTSOURCE: { title: '发布裁片外发', feeLabel: '免费' },
  SOURCE: { title: '发布寻找货源', feeLabel: '免费' },
  RESUME: { title: '发布求职信息', feeLabel: '免费' },
  PROMOTION: { title: '发布商业推广', feeLabel: '¥10.00' }
}
