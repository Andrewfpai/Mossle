package com.personal.finance.domain

import com.personal.finance.data.CategoryEntity

/** Main categories and the subcategories inside them (Transport › Taxi). Two levels only. */
object CategoryTree {
    /** The main category an entry counts under: a subcategory's parent, or the category itself. */
    fun mainId(id: Long, byId: Map<Long, CategoryEntity>): Long = byId[id]?.parentId ?: id

    /** "Transport · Taxi" for a subcategory, "Transport" for a main one. */
    fun label(id: Long, byId: Map<Long, CategoryEntity>): String {
        val category = byId[id] ?: return ""
        val parent = category.parentId?.let(byId::get) ?: return category.name
        return "${parent.name} · ${category.name}"
    }

    /** True when [id] is [mainId] or one of its subcategories, for filters like "Transport". */
    fun isUnder(id: Long?, mainId: Long, byId: Map<Long, CategoryEntity>): Boolean =
        id != null && (id == mainId || byId[id]?.parentId == mainId)

    /** Main categories in order, each followed by its subcategories. */
    fun ordered(categories: List<CategoryEntity>): List<CategoryEntity> {
        val subs = categories.filter { !it.isMain }.groupBy { it.parentId }
        return categories.filter { it.isMain }.flatMap { main -> listOf(main) + subs[main.id].orEmpty() }
    }
}
