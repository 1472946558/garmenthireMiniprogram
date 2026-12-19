import { Site } from './api'
import { SITE_ROOT_ORDER, THIRD_LEVEL_PARENT_NAME } from '../config/site'

export interface SiteGroup {
  id: string
  name: string
  children: Site[]
}

function numericId(value: string): number {
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : Number.MAX_SAFE_INTEGER
}

function sortByDisplayOrder(sites: Site[]): Site[] {
  return [...sites].sort((left, right) => {
    const order = (left.sortOrder || 0) - (right.sortOrder || 0)
    if (order !== 0) return order
    return numericId(left.id) - numericId(right.id)
  })
}

export function buildSiteGroups(sites: Site[]): SiteGroup[] {
  const roots = sites.filter(site => site.level === 1)
  const orderedRoots = roots.sort((left, right) => {
    const leftIndex = SITE_ROOT_ORDER.indexOf(left.name)
    const rightIndex = SITE_ROOT_ORDER.indexOf(right.name)
    const leftOrder = leftIndex === -1 ? SITE_ROOT_ORDER.length : leftIndex
    const rightOrder = rightIndex === -1 ? SITE_ROOT_ORDER.length : rightIndex
    if (leftOrder !== rightOrder) return leftOrder - rightOrder
    const order = (left.sortOrder || 0) - (right.sortOrder || 0)
    return order !== 0 ? order : numericId(left.id) - numericId(right.id)
  })
  return orderedRoots.map(root => ({
    id: root.id,
    name: root.name,
    children: sortByDisplayOrder(sites.filter(site => site.level === 2 && String(site.parentId || '') === String(root.id)))
  }))
}

export function findSite(sites: Site[], siteId: string): Site | undefined {
  return sites.find(site => String(site.id) === String(siteId))
}

export function canHaveThirdLevel(site: Site | undefined): boolean {
  return Boolean(site && site.level === 2 && site.name === THIRD_LEVEL_PARENT_NAME)
}

