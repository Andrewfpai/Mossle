package com.personal.finance.domain

import com.personal.finance.data.CategoryEntity
import com.personal.finance.data.Defaults
import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CategoryTreeTest {
    private val transport = CategoryEntity(id = 3, name = "Transport", iconKey = "transport", kind = EntryType.EXPENSE)
    private val taxi = CategoryEntity(id = 17, name = "Taxi", iconKey = "taxi", kind = EntryType.EXPENSE, parentId = 3)
    private val metro = CategoryEntity(id = 18, name = "Metro", iconKey = "transport", kind = EntryType.EXPENSE, parentId = 3)
    private val food = CategoryEntity(id = 1, name = "Food", iconKey = "food", kind = EntryType.EXPENSE)
    private val byId = listOf(transport, taxi, metro, food).associateBy { it.id }

    @Test
    fun subcategoriesCountUnderTheirMainCategory() {
        assertEquals(3, CategoryTree.mainId(17, byId))
        assertEquals(3, CategoryTree.mainId(3, byId))
        assertEquals("Transport · Taxi", CategoryTree.label(17, byId))
        assertEquals("Food", CategoryTree.label(1, byId))
        assertTrue(CategoryTree.isUnder(17, 3, byId))
        assertTrue(!CategoryTree.isUnder(1, 3, byId))
        assertEquals(listOf(3L, 17L, 18L, 1L), CategoryTree.ordered(listOf(transport, food, taxi, metro)).map { it.id })
    }

    @Test
    fun reportsFoldSubcategoriesIntoTheMainOne() {
        val lines = listOf(
            CategoryLine(1, Money(6_000), Money.ZERO),
            CategoryLine(17, Money(5_500), Money(1_000)),
            CategoryLine(18, Money(2_000), Money.ZERO),
            CategoryLine(3, Money(500), Money.ZERO),
        )
        val folded = Reports.byMainCategory(lines, byId)
        assertEquals(listOf(3L, 1L), folded.map { it.categoryId })
        assertEquals(Money(8_000), folded[0].spent)
        assertEquals(Money(1_000), folded[0].previous)
        assertEquals(listOf(17L, 18L, 3L), folded[0].subs.map { it.categoryId })
        assertEquals(emptyList(), folded[1].subs)
    }

    @Test
    fun subcategoryIdeasPutTheMatchingGroupFirst() {
        val ideas = Defaults.subTemplates(transport)
        assertEquals("Suggested for Transport", ideas.first().name)
        assertTrue(ideas.first().subs.any { it.name == "Taxi" })
        val names = ideas.flatMap { it.subs }.map { it.name.lowercase() }
        assertEquals(names.size, names.toSet().size)
    }
}
