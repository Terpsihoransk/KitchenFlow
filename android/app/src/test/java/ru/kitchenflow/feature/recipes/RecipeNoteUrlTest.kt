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

    @Test
    fun `url without http scheme or with another scheme is not openable`() {
        val noScheme = RecipeNote(id = "n1", type = NoteType.LINK, title = "Без схемы", url = "www.youtube.com/watch?v=abc")
        val ftp = RecipeNote(id = "n2", type = NoteType.LINK, title = "FTP", url = "ftp://example.com/file")
        val script = RecipeNote(id = "n3", type = NoteType.LINK, title = "Скрипт", url = "javascript:alert(1)")
        val path = RecipeNote(id = "n4", type = NoteType.LINK, title = "Путь", url = "/recipes/1")

        assertNull(noScheme.openableUrl())
        assertNull(ftp.openableUrl())
        assertNull(script.openableUrl())
        assertNull(path.openableUrl())
    }

    @Test
    fun `http scheme check is case insensitive`() {
        val upper = RecipeNote(id = "n1", type = NoteType.LINK, title = "Ссылка", url = "HTTPS://example.com/a")

        assertEquals("HTTPS://example.com/a", upper.openableUrl())
    }
}
