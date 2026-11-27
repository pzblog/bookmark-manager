import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import {
  createCategoryApi,
  deleteCategoryApi,
  favoriteCategoryApi,
  listCategoriesApi,
  sortCategoriesApi,
  sortFavoriteCategoriesApi,
  updateCategoryApi,
} from '@/api/category'
import {
  createWebsiteApi,
  deleteWebsiteApi,
  getWebsiteStatsApi,
  listWebsitesApi,
  pinWebsiteApi,
  sortWebsiteOrdersApi,
  sortWebsitesApi,
  updateWebsiteApi,
} from '@/api/website'
import type {
  Category,
  Level1Filter,
  Website,
  WebsiteForm,
  WebsiteGroup,
  WebsiteStats,
} from '@/types'

/** 与后端 MAX_PAGE_SIZE 对齐；若仍不足则自动翻页拉全 */
const PAGE_SIZE = 2000
const UNCATEGORIZED_SORT = Number.MAX_SAFE_INTEGER
const UNDIVIDED_CHILD_SORT = Number.MAX_SAFE_INTEGER - 1
/** 首页快捷栏最多展示的常用一级分类数 */
export const MAX_SHORTCUT_LEVEL1 = 4

type WebsitePlacement = {
  level1Id: number | null
  level1Name: string | null
  level2Id: number | null
  level2Name: string | null
  undivided: boolean
  uncategorized: boolean
  parentSort: number
  childSort: number
}

export const useBookmarkStore = defineStore('bookmark', () => {
  const categories = ref<Category[]>([])
  const websites = ref<Website[]>([])
  const stats = ref<WebsiteStats>({ totalCount: 0, lastUpdatedAt: null })
  const loading = ref(false)
  const keyword = ref('')
  const selectedLevel1Id = ref<Level1Filter>('all')
  const collapsedGroups = ref<Record<string, boolean>>({})
  const level1Categories = computed(() =>
    categories.value
      .filter((item) => !item.parentId || item.parentId === 0)
      .slice()
      .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id),
  )

  /** 常用一级分类 ID，顺序即快捷栏 / 常用区顺序（来自后端 isFavorite + favoriteSort） */
  const favoriteLevel1Ids = computed(() =>
    level1Categories.value
      .filter((item) => item.isFavorite === 1)
      .slice()
      .sort(
        (a, b) =>
          (a.favoriteSort ?? 0) - (b.favoriteSort ?? 0) || a.id - b.id,
      )
      .map((item) => item.id),
  )

  const shortcutLevel1Categories = computed(() => {
    const map = new Map(level1Categories.value.map((item) => [item.id, item]))
    return favoriteLevel1Ids.value
      .map((id) => map.get(id))
      .filter((item): item is Category => !!item)
      .slice(0, MAX_SHORTCUT_LEVEL1)
  })

  const moreLevel1Categories = computed(() => {
    const shortcutSet = new Set(shortcutLevel1Categories.value.map((item) => item.id))
    return level1Categories.value.filter((item) => !shortcutSet.has(item.id))
  })

  const isSearching = computed(() => !!keyword.value.trim())

  const isAllView = computed(
    () => selectedLevel1Id.value === 'all' || isSearching.value,
  )

  const categoryMap = computed(() => {
    const map = new Map<number, Category>()
    for (const item of categories.value) {
      map.set(item.id, item)
    }
    return map
  })

  function childrenOf(parentId: number) {
    return categories.value
      .filter((item) => item.parentId === parentId)
      .slice()
      .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
  }

  function categoryById(id?: number | null) {
    if (!id) return null
    return categoryMap.value.get(id) || null
  }

  function resolvePlacement(website: Website): WebsitePlacement {
    const category = categoryById(website.categoryId)
    if (!category) {
      return {
        level1Id: null,
        level1Name: null,
        level2Id: null,
        level2Name: null,
        undivided: false,
        uncategorized: true,
        parentSort: UNCATEGORIZED_SORT,
        childSort: 0,
      }
    }

    if (category.parentId && category.parentId > 0) {
      const parent = categoryById(category.parentId)
      return {
        level1Id: category.parentId,
        level1Name: parent?.categoryName || website.parentCategoryName || '未命名',
        level2Id: category.id,
        level2Name: category.categoryName,
        undivided: false,
        uncategorized: false,
        parentSort: parent?.sortOrder ?? 99999,
        childSort: category.sortOrder ?? 99999,
      }
    }

    return {
      level1Id: category.id,
      level1Name: category.categoryName,
      level2Id: null,
      level2Name: null,
      undivided: true,
      uncategorized: false,
      parentSort: category.sortOrder ?? 99999,
      childSort: UNDIVIDED_CHILD_SORT,
    }
  }

  const filteredWebsites = computed(() => {
    if (isAllView.value) return websites.value
    const level1Id = selectedLevel1Id.value
    if (typeof level1Id !== 'number') return websites.value
    return websites.value.filter((item) => resolvePlacement(item).level1Id === level1Id)
  })

  const groupedWebsites = computed<WebsiteGroup[]>(() => {
    const showFullPath = isAllView.value
    const map = new Map<string, WebsiteGroup>()

    for (const website of filteredWebsites.value) {
      const placement = resolvePlacement(website)
      let key: string
      let pathParts: string[]

      if (placement.uncategorized) {
        key = 'uncategorized'
        pathParts = ['未分类']
      } else if (placement.undivided) {
        // 直接挂在一级：全部视图只显示一级名；单分类视图不造「未细分」标题，直接展示卡片
        key = `l1:${placement.level1Id}:undivided`
        pathParts = showFullPath ? [placement.level1Name || '未命名'] : []
      } else {
        key = `l1:${placement.level1Id}:l2:${placement.level2Id}`
        pathParts = showFullPath
          ? [placement.level1Name || '未命名', placement.level2Name || '未命名']
          : [placement.level2Name || '未命名']
      }

      let group = map.get(key)
      if (!group) {
        group = {
          key,
          pathParts,
          categoryId: website.categoryId ?? null,
          level1Id: placement.level1Id,
          parentSort: placement.parentSort,
          childSort: placement.childSort,
          websites: [],
        }
        map.set(key, group)
      }
      group.websites.push(website)
    }

    // 组内严格按 sortOrder 排，避免「置顶」打乱拖拽结果
    for (const group of map.values()) {
      group.websites.sort(
        (a, b) =>
          (a.sortOrder ?? 0) - (b.sortOrder ?? 0) || (b.id ?? 0) - (a.id ?? 0),
      )
    }

    return Array.from(map.values()).sort((a, b) => {
      if (a.parentSort !== b.parentSort) return a.parentSort - b.parentSort
      if (a.childSort !== b.childSort) return a.childSort - b.childSort
      return a.key.localeCompare(b.key, 'zh-CN')
    })
  })

  function isFavoriteLevel1(id: number) {
    return favoriteLevel1Ids.value.includes(id)
  }

  async function toggleFavoriteLevel1(id: number) {
    if (!level1Categories.value.some((item) => item.id === id)) return
    const next = !isFavoriteLevel1(id)
    await favoriteCategoryApi(id, next)
    await loadCategories()
  }

  async function reorderFavorites(ids: number[]) {
    const valid = new Set(level1Categories.value.map((item) => item.id))
    const next = ids.filter((id) => valid.has(id))
    if (next.length === 0) return
    // 乐观更新本地字段，失败再回拉
    const orderMap = new Map(next.map((id, index) => [id, index]))
    categories.value = categories.value.map((item) => {
      const sort = orderMap.get(item.id)
      if (sort == null) return item
      return { ...item, isFavorite: 1, favoriteSort: sort }
    })
    try {
      await sortFavoriteCategoriesApi(next)
    } catch (error) {
      await loadCategories()
      throw error
    }
  }

  async function loadCategories() {
    categories.value = await listCategoriesApi()
    if (
      typeof selectedLevel1Id.value === 'number' &&
      !level1Categories.value.some((item) => item.id === selectedLevel1Id.value)
    ) {
      selectedLevel1Id.value = 'all'
    }
  }

  async function loadStats() {
    stats.value = await getWebsiteStatsApi()
  }

  async function loadWebsites(options?: { silent?: boolean }) {
    const silent = options?.silent === true
    if (!silent) loading.value = true
    try {
      const keywordParam = keyword.value.trim() || undefined
      const all: Website[] = []
      const seen = new Set<number>()
      let pageNum = 1
      let total = Number.POSITIVE_INFINITY
      const maxPages = 20

      while (all.length < total && pageNum <= maxPages) {
        const page = await listWebsitesApi({
          keyword: keywordParam,
          pageNum,
          pageSize: PAGE_SIZE,
        })
        total = page.total
        for (const item of page.list) {
          if (seen.has(item.id)) continue
          seen.add(item.id)
          all.push(item)
        }
        if (page.list.length === 0 || page.list.length < PAGE_SIZE) break
        pageNum += 1
      }

      websites.value = all
    } finally {
      if (!silent) loading.value = false
    }
  }

  async function refreshAll(options?: { silent?: boolean }) {
    await Promise.all([loadCategories(), loadWebsites(options), loadStats()])
  }

  /** 全局搜索；不清空已选一级分类，清空关键词后自动恢复 */
  async function search(nextKeyword?: string) {
    if (typeof nextKeyword === 'string') {
      keyword.value = nextKeyword
    }
    // 搜索过程静默刷新，避免整页骨架闪烁
    await loadWebsites({ silent: true })
  }

  async function selectLevel1(id: Level1Filter) {
    selectedLevel1Id.value = id
    if (keyword.value.trim()) {
      keyword.value = ''
      await loadWebsites()
    }
  }

  async function createCategory(categoryName: string, categoryIcon?: string, parentId?: number | null) {
    await createCategoryApi({ categoryName, categoryIcon, parentId: parentId ?? 0 })
    await loadCategories()
  }

  async function updateCategory(
    id: number,
    categoryName: string,
    categoryIcon?: string,
    parentId?: number | null,
  ) {
    await updateCategoryApi(id, {
      categoryName,
      categoryIcon,
      parentId: parentId ?? undefined,
    })
    await loadCategories()
  }

  async function removeCategory(id: number) {
    await deleteCategoryApi(id)
    await refreshAll()
  }

  async function sortCategories(ids: number[]) {
    await sortCategoriesApi(ids)
    await loadCategories()
  }

  async function saveWebsite(form: WebsiteForm) {
    if (form.id) {
      await updateWebsiteApi(form.id, form)
    } else {
      await createWebsiteApi(form)
    }
    await Promise.all([loadWebsites({ silent: true }), loadStats()])
  }

  async function removeWebsite(id: number) {
    await deleteWebsiteApi(id)
    await Promise.all([loadWebsites({ silent: true }), loadStats()])
  }

  async function togglePin(id: number, pinned: boolean) {
    await pinWebsiteApi(id, pinned)
    await loadWebsites({ silent: true })
  }

  async function sortWebsites(ids: number[]) {
    await sortWebsitesApi(ids)
    await loadWebsites({ silent: true })
  }

  /**
   * 仅重排某一分组：复用组内原有 sortOrder 槽位，只把变更项提交给后端（一条批量 SQL）。
   */
  async function sortWebsitesInGroup(reorderedGroupIds: number[]) {
    if (reorderedGroupIds.length <= 1) return

    const groupSet = new Set(reorderedGroupIds)
    const members = websites.value.filter((item) => groupSet.has(item.id))
    if (members.length !== reorderedGroupIds.length) {
      await loadWebsites({ silent: true })
      throw new Error('排序数据已变化，请重试')
    }

    const slots = members
      .map((item) => item.sortOrder ?? 0)
      .sort((a, b) => a - b)

    const items = reorderedGroupIds.map((id, index) => ({
      id,
      sortOrder: slots[index] ?? index,
    }))
    const orderMap = new Map(items.map((item) => [item.id, item.sortOrder]))

    websites.value = websites.value.map((item) => {
      const nextSort = orderMap.get(item.id)
      if (nextSort == null) return item
      return { ...item, sortOrder: nextSort }
    })

    try {
      await sortWebsiteOrdersApi(items)
    } catch (error) {
      await loadWebsites({ silent: true })
      throw error
    }
  }

  async function moveWebsite(website: Website, categoryId: number | null) {
    await updateWebsiteApi(website.id, {
      websiteName: website.websiteName,
      websiteUrl: website.websiteUrl,
      categoryId,
      description: website.description || undefined,
      faviconUrl: website.faviconUrl,
    })
    await loadWebsites({ silent: true })
  }

  function setWebsitesLocal(list: Website[]) {
    websites.value = list
  }

  function toggleGroup(key: string) {
    collapsedGroups.value = {
      ...collapsedGroups.value,
      [key]: !collapsedGroups.value[key],
    }
  }

  function isGroupCollapsed(key: string) {
    return !!collapsedGroups.value[key]
  }

  return {
    categories,
    websites,
    stats,
    loading,
    keyword,
    selectedLevel1Id,
    collapsedGroups,
    favoriteLevel1Ids,
    level1Categories,
    shortcutLevel1Categories,
    moreLevel1Categories,
    isSearching,
    isAllView,
    childrenOf,
    categoryById,
    filteredWebsites,
    groupedWebsites,
    isFavoriteLevel1,
    toggleFavoriteLevel1,
    reorderFavorites,
    loadCategories,
    loadStats,
    loadWebsites,
    refreshAll,
    search,
    selectLevel1,
    createCategory,
    updateCategory,
    removeCategory,
    sortCategories,
    saveWebsite,
    removeWebsite,
    togglePin,
    sortWebsites,
    sortWebsitesInGroup,
    moveWebsite,
    setWebsitesLocal,
    toggleGroup,
    isGroupCollapsed,
  }
})
