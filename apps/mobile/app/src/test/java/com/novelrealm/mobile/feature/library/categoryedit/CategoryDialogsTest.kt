package com.novelrealm.mobile.feature.library.categoryedit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryDialogsTest {

    private val names = listOf("Summer", "Winter")

    @Test
    fun aNameIsRequiredUniqueAndShortEnoughForTheSync() {
        assertEquals(CategoryNameProblem.Required, categoryNameProblem("", names))
        assertEquals(CategoryNameProblem.Taken, categoryNameProblem("Winter", names))
        assertEquals(CategoryNameProblem.TooLong, categoryNameProblem("a".repeat(MAX_CATEGORY_NAME_LENGTH + 1), names))
        assertNull(categoryNameProblem("Autumn", names))
    }
}
