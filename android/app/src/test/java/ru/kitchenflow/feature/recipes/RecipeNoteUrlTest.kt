package ru.kitchenflow.feature.recipes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.RecipeNote

class RecipeNoteUrlTest {

    @Test
    fun `video and link notes expose their url for opening`() {
        val video = RecipeNote(id = "n1", type = NoteType.VIDEO, title = "Видео", url = "https://youtu.be/abc")
        val link = RecipeNote(id = "n2", type = NoteType.LINK, title = "Ссылка", url = "https://example.com/recipe")

        assertEquals("https://youtu.be/abc", video.openableUrl())
        assertEquals("https://example.com/recipe", link.openableUrl())
    }

    @Test
    fun `blank url is trimmed and whitespace-only url is not openable`() {
        val padded = RecipeNote(id = "n1", type = NoteType.LINK, title = "Ссылка", url = "  https://example.com  ")
        val empty = RecipeNote(id = "n2", type = NoteType.LINK, title = "Пустая", url = "")
        val whitespace = RecipeNote(id = "n3", type = NoteType.VIDEO, title = "Пробелы", url = "   ")
        val missing = RecipeNote(id = "n4", type = NoteType.VIDEO, title = "Без url")

        assertEquals("https://example.com", padded.openableUrl())
        assertNull(empty.openableUrl())
        assertNull(whitespace.openableUrl())
        assertNull(missing.openableUrl())
    }

    @Test
    fun `text note without url is not openable`() {
        val note = RecipeNote(id = "n1", type = NoteType.TEXT, title = "Заметка", text = "Без ссылки")

        assertNull(note.openableUrl())
    }
}
