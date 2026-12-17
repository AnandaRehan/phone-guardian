package com.ehan.phoneguardian

import com.ehan.phoneguardian.data.ActionEntry
import com.ehan.phoneguardian.data.ActionType
import com.ehan.phoneguardian.data.disabledByGuardian
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionLogLogicTest {

    private fun entry(
        type: ActionType,
        packageName: String,
        success: Boolean = true,
        reverted: Boolean = false,
    ) = ActionEntry(
        id = "$type-$packageName-$reverted",
        timestamp = 0L,
        type = type,
        packageName = packageName,
        label = packageName,
        success = success,
        output = "",
        reverted = reverted,
    )

    @Test
    fun `disabledByGuardian keeps latest successful disable`() {
        val log = listOf(
            entry(ActionType.DISABLE, "com.example.a"),
            entry(ActionType.DISABLE, "com.example.b"),
        )
        assertEquals(
            mapOf("com.example.a" to "com.example.a", "com.example.b" to "com.example.b"),
            log.disabledByGuardian(),
        )
    }

    @Test
    fun `disabledByGuardian drops package after enable`() {
        val log = listOf(
            entry(ActionType.ENABLE, "com.example.a"),
            entry(ActionType.DISABLE, "com.example.a"),
        )
        assertEquals(emptyMap<String, String>(), log.disabledByGuardian())
    }

    @Test
    fun `disabledByGuardian ignores failed and reverted entries`() {
        val log = listOf(
            entry(ActionType.DISABLE, "com.example.a", success = false),
            entry(ActionType.DISABLE, "com.example.b", reverted = true),
        )
        assertEquals(emptyMap<String, String>(), log.disabledByGuardian())
    }
}
