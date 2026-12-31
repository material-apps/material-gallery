package com.materialapps.gallery

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLocaleTest {

    @Test
    fun supportsThe20DesignLocalesInPickerOrder() {
        assertEquals(20, AppLocale.SUPPORTED_TAGS.size)
        assertEquals(AppLocale.SUPPORTED_TAGS.size, AppLocale.SUPPORTED_TAGS.toSet().size)
        assertEquals("en", AppLocale.SUPPORTED_TAGS.first())
        assertEquals(
            setOf(
                "en", "id", "de", "es", "it", "pt", "fr", "ja", "zh-CN", "hi",
                "ar", "tr", "nl", "zh-TW", "ko", "ru", "vi", "bn", "ur", "pl",
            ),
            AppLocale.SUPPORTED_TAGS.toSet(),
        )
        assertEquals(
            listOf(
                "en", "ar", "bn", "zh-CN", "zh-TW", "nl", "fr", "de", "hi",
                "id", "it", "ja", "ko", "pl", "pt", "ru", "es", "tr", "ur", "vi",
            ),
            AppLocale.SUPPORTED_TAGS,
        )
    }

    @Test
    fun normalizeMapsPlatformTagsToSupportedTags() {
        assertEquals("en", AppLocale.normalize("en-GB"))
        assertEquals("pt", AppLocale.normalize("pt-BR"))
        assertEquals("es", AppLocale.normalize("es-419"))
        assertEquals("id", AppLocale.normalize("in"))
        assertEquals("id", AppLocale.normalize("id-ID"))
        assertEquals("zh-CN", AppLocale.normalize("zh-Hans-CN"))
        assertEquals("zh-TW", AppLocale.normalize("zh-Hant-TW"))
        assertEquals("zh-TW", AppLocale.normalize("zh-HK"))
        assertEquals("ar", AppLocale.normalize("ar-EG"))
        assertEquals("en", AppLocale.normalize(null))
        assertEquals("en", AppLocale.normalize(""))
        assertEquals("en", AppLocale.normalize("xx-YY"))
    }

    @Test
    fun normalizeStoredKeepsSystemAndMapsExplicitTags() {
        assertEquals(AppLocale.SYSTEM_TAG, AppLocale.normalizeStored(null))
        assertEquals(AppLocale.SYSTEM_TAG, AppLocale.normalizeStored(""))
        assertEquals(AppLocale.SYSTEM_TAG, AppLocale.normalizeStored("system"))
        assertEquals("de", AppLocale.normalizeStored("de-DE"))
        assertEquals("zh-TW", AppLocale.normalizeStored("zh-TW"))
        assertEquals("en", AppLocale.normalizeStored("unsupported"))
    }

    @Test
    fun normalizeIsCaseInsensitiveAndHandlesZhAliases() {
        assertEquals("en", AppLocale.normalize("EN-gb"))
        assertEquals("pt", AppLocale.normalize("PT-br"))
        assertEquals("id", AppLocale.normalize("ID-ID"))
        assertEquals("id", AppLocale.normalize("IN"))
        assertEquals("id", AppLocale.normalize("in-ID"))
        assertEquals("zh-CN", AppLocale.normalize("zh"))
        assertEquals("zh-CN", AppLocale.normalize("zh-Hans"))
        assertEquals("zh-CN", AppLocale.normalize("zh-XX"))
        assertEquals("zh-TW", AppLocale.normalize("zh-Hant"))
        assertEquals("zh-TW", AppLocale.normalize("zh-TW"))
        assertEquals("zh-TW", AppLocale.normalize("zh-MO"))
        assertEquals("zh-TW", AppLocale.normalize("ZH-HANT-tw"))
        assertEquals("en", AppLocale.normalize("xx"))
    }

    @Test
    fun normalizeStoredTreatsWhitespaceAsSystemAndMapsAliases() {
        assertEquals(AppLocale.SYSTEM_TAG, AppLocale.normalizeStored("   "))
        assertEquals(AppLocale.SYSTEM_TAG, AppLocale.normalizeStored("\t\n"))
        assertEquals("id", AppLocale.normalizeStored("in"))
        assertEquals("id", AppLocale.normalizeStored("in-ID"))
        assertEquals("zh-TW", AppLocale.normalizeStored("zh-Hant"))
        assertEquals("zh-CN", AppLocale.normalizeStored("zh"))
    }
}
