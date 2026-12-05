package com.openswipe.model

import org.junit.Assert.*
import org.junit.Test

class CustomActionTest {
    private val valid = ActionNode.HttpAction(url = "https://example.com/hook")

    @Test fun httpValidationAcceptsOnlyBoundedHttpUrls() {
        assertNull(valid.validationError())
        assertNotNull(valid.copy(url = "").validationError())
        assertNotNull(valid.copy(url = "ftp://example.com").validationError())
        assertNotNull(valid.copy(url = "https:///no-host").validationError())
        assertNotNull(valid.copy(url = "not a url").validationError())
        assertNotNull(valid.copy(timeoutMs = ActionDefaults.HTTP_TIMEOUT_MIN_MS - 1).validationError())
        assertNotNull(valid.copy(timeoutMs = ActionDefaults.HTTP_TIMEOUT_MAX_MS + 1).validationError())
        assertNotNull(valid.copy(headers = listOf(HttpHeader("X", "a\nb"))).validationError())
        assertNotNull(valid.copy(body = "x".repeat(ActionDefaults.HTTP_BODY_MAX_CHARS + 1)).validationError())
        assertNull(valid.copy(timeoutMs = ActionDefaults.HTTP_TIMEOUT_MIN_MS).validationError())
        assertNull(valid.copy(timeoutMs = ActionDefaults.HTTP_TIMEOUT_MAX_MS).validationError())
    }

    @Test fun normalizedTrimsAndClampsWithoutSilentlyDroppingTheUrl() {
        val normalized = valid.copy(
            url = "  https://example.com/hook  ",
            headers = listOf(HttpHeader(" X-Token ", " value "), HttpHeader(" ", "ignored")),
            body = "x".repeat(ActionDefaults.HTTP_BODY_MAX_CHARS + 10),
            timeoutMs = ActionDefaults.HTTP_TIMEOUT_MAX_MS + 5000,
        ).normalized()
        assertEquals("https://example.com/hook", normalized.url)
        assertEquals(listOf(HttpHeader("X-Token", "value")), normalized.headers)
        assertEquals(ActionDefaults.HTTP_BODY_MAX_CHARS, normalized.body.length)
        assertEquals(ActionDefaults.HTTP_TIMEOUT_MAX_MS, normalized.timeoutMs)
    }

    @Test fun bodyIsOnlyAdvertisedForMethodsThatCarryOne() {
        assertTrue(HttpMethod.POST.supportsBody)
        assertTrue(HttpMethod.PUT.supportsBody)
        assertTrue(HttpMethod.PATCH.supportsBody)
        assertFalse(HttpMethod.GET.supportsBody)
        assertFalse(HttpMethod.HEAD.supportsBody)
        assertFalse(HttpMethod.DELETE.supportsBody)
    }

    @Test fun notificationValidationAndNormalization() {
        val notify = ActionNode.Notify()
        assertNull(notify.validationError())
        assertNotNull(notify.copy(title = " ").validationError())
        assertNotNull(notify.copy(title = "x".repeat(ActionDefaults.NOTIFY_TITLE_MAX + 1)).validationError())
        assertEquals("标题", notify.copy(title = " 标题 ").normalized().title)
        assertEquals("通知：标题", notify.copy(title = " 标题 ").normalized().label)
    }
}
