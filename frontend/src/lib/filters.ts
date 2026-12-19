import { CATEGORIES, CONFIDENCES, SEVERITIES, type Category, type Confidence, type Defect, type RuleId, type Severity } from '@/types/contract'

/** Dashboard filters (CG-37). An empty set means "any"; the text matches title, description and rule ID. */
export interface DefectFilters {
  severities: ReadonlySet<Severity>
  categories: ReadonlySet<Category>
  confidences: ReadonlySet<Confidence>
  ruleId: RuleId | null
  text: string
}

export const NO_FILTERS: DefectFilters = Object.freeze({
  severities: new Set<Severity>(),
  categories: new Set<Category>(),
  confidences: new Set<Confidence>(),
  ruleId: null,
  text: '',
})

export function isFiltering(filters: DefectFilters): boolean {
  return filters.severities.size + filters.categories.size + filters.confidences.size > 0 || filters.ruleId !== null || filters.text.trim() !== ''
}

/** Defects that match every active filter, in the result's own order. */
export function filterDefects(defects: readonly Defect[], filters: DefectFilters): Defect[] {
  const text = filters.text.trim().toLowerCase()
  return defects.filter(
    (d) =>
      (filters.severities.size === 0 || filters.severities.has(d.severity)) &&
      (filters.categories.size === 0 || filters.categories.has(d.category)) &&
      (filters.confidences.size === 0 || filters.confidences.has(d.confidence)) &&
      (filters.ruleId === null || d.ruleId === filters.ruleId) &&
      (text === '' || [d.title, d.description, d.ruleId].some((s) => s.toLowerCase().includes(text))),
  )
}

/** Returns a copy of the set with the value added or removed. */
export function toggle<T>(set: ReadonlySet<T>, value: T): ReadonlySet<T> {
  const next = new Set(set)
  if (next.has(value)) next.delete(value)
  else next.add(value)
  return next
}

export interface Facets {
  severity: Record<Severity, number>
  category: Record<Category, number>
  confidence: Record<Confidence, number>
  /** Rule IDs present in the defects, sorted, with their counts. */
  rules: [RuleId, number][]
}

/** How many of the given defects fall into each filter option. */
export function facets(defects: readonly Defect[]): Facets {
  const zero = <K extends string>(keys: readonly K[]) => Object.fromEntries(keys.map((k) => [k, 0])) as Record<K, number>
  const result: Facets = { severity: zero(SEVERITIES), category: zero(CATEGORIES), confidence: zero(CONFIDENCES), rules: [] }
  const rules = new Map<RuleId, number>()
  for (const d of defects) {
    result.severity[d.severity]++
    result.category[d.category]++
    result.confidence[d.confidence]++
    rules.set(d.ruleId, (rules.get(d.ruleId) ?? 0) + 1)
  }
  result.rules = [...rules.entries()].sort(([a], [b]) => a.localeCompare(b))
  return result
}
