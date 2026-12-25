package com.selahbug.shared

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateJsonMergeTest {
    private val remoteBlob = """
        {
          "name": "Selah",
          "birthdate": "2026-03-10",
          "feedInterval": 180,
          "wakeWindow": 95,
          "wakeWindowMode": "auto",
          "manualWakeWindow": null,
          "notifyLeadMin": 15,
          "ageMonths": 3.2,
          "wakeWindowInfo": {"mode":"auto","gaps":2,"factor":1},
          "customRemoteFlag": "keep-me",
          "feeds": [{"time": 1710000000000, "type": "bottle", "amount": 3}],
          "sleeps": [
            {"start": 1710000000000, "end": 1710003600000, "durationMin": 60, "note": "night"},
            {"start": 1710010000000, "end": 1710015400000, "durationMin": 90}
          ],
          "currentSleepStart": null,
          "syncUrl": "https://example.invalid/exec",
          "lastSync": 1710020000000
        }
    """.trimIndent()

    @Test
    fun parsePreservesUnknownFieldsAndSleepExtras() {
        val state = StateJson.parseState(remoteBlob)
        assertEquals("Selah", state.name)
        assertEquals("2026-03-10", state.birthdate)
        assertEquals("keep-me", state.json.getString("customRemoteFlag"))
        assertEquals(1, state.feedsArray().length())
        assertEquals(2, state.sleeps().size)
        assertEquals("night", state.sleeps()[0].raw.getString("note"))
        assertEquals(15, state.notifyLeadMin)
        assertEquals("auto", state.wakeWindowMode)
    }

    @Test
    fun roundTripKeepsAllRemoteFields() {
        val parsed = StateJson.parseState(remoteBlob)
        val again = StateJson.parseState(parsed.toJsonString())
        assertEquals("keep-me", again.json.getString("customRemoteFlag"))
        assertEquals(180, again.feedInterval)
        assertEquals(95, again.wakeWindow)
        assertEquals(3.2, again.ageMonths!!, 0.001)
        assertEquals("night", again.sleeps()[0].toJson().getString("note"))
        assertEquals(1, again.feedsArray().length())
        assertEquals("bottle", again.feedsArray().getJSONObject(0).getString("type"))
        assertTrue(again.json.has("wakeWindowInfo"))
        assertEquals(2, again.json.getJSONObject("wakeWindowInfo").getInt("gaps"))
    }

    @Test
    fun mergeUnionsSleepsAndKeepsRemoteOnlyFields() {
        val remote = StateJson.parseState(remoteBlob)
        val localJson = JSONObject(remoteBlob)
        localJson.put(
            "sleeps",
            JSONArray().put(
                JSONObject()
                    .put("start", 1710030000000L)
                    .put("end", 1710033600000L)
                    .put("durationMin", 60)
            )
        )
        localJson.put("currentSleepStart", 1710040000000L)
        localJson.put("syncUrl", "https://local.example/exec")
        val local = SelahState(localJson)

        val merged = StateMerge.merge(local, remote, deletedStarts = emptySet(), preferLocalClock = true)
        val starts = merged.sleeps().map { it.start }.toSet()
        assertTrue(starts.contains(1710000000000L))
        assertTrue(starts.contains(1710010000000L))
        assertTrue(starts.contains(1710030000000L))
        assertEquals(3, merged.sleeps().size)
        assertEquals("keep-me", merged.json.getString("customRemoteFlag"))
        assertEquals(1, merged.feedsArray().length())
        assertEquals("2026-03-10", merged.birthdate)
        assertEquals(15, merged.notifyLeadMin)
        assertEquals(1710040000000L, merged.currentSleepStart)
        assertEquals("https://local.example/exec", merged.syncUrl)
        assertEquals("night", merged.sleeps().first { it.start == 1710000000000L }.raw.getString("note"))
    }

    @Test
    fun mergeHonorsLocalDeletionsWithoutDroppingOtherSleeps() {
        val remote = StateJson.parseState(remoteBlob)
        val local = StateJson.parseState(remoteBlob)
        val merged = StateMerge.merge(
            local,
            remote,
            deletedStarts = setOf(1710000000000L),
            preferLocalClock = false
        )
        assertEquals(1, merged.sleeps().size)
        assertEquals(1710010000000L, merged.sleeps()[0].start)
        assertEquals("keep-me", merged.json.getString("customRemoteFlag"))
        assertEquals(1, merged.feedsArray().length())
    }

    @Test
    fun adoptRemoteKeepsLocalSyncUrl() {
        val local = SelahState().also { it.syncUrl = "https://local.example/exec" }
        val remote = StateJson.parseState(remoteBlob)
        val adopted = StateMerge.adoptRemote(local, remote, 99L)
        assertEquals("https://local.example/exec", adopted.syncUrl)
        assertEquals(99L, adopted.lastSync)
        assertEquals("keep-me", adopted.json.getString("customRemoteFlag"))
        assertEquals(2, adopted.sleeps().size)
    }

    @Test
    fun pullAndPushResponseParsing() {
        val pull = StateJson.parsePullResponse(
            """{"success":true,"updated":123,"data":$remoteBlob}"""
        )
        assertTrue(pull.success)
        assertEquals(123L, pull.updated)
        assertNotNull(pull.data)
        assertEquals("Selah", pull.data!!.name)

        val push = StateJson.parsePushResponse("""{"success":true,"updated":456}""")
        assertTrue(push.success)
        assertEquals(456L, push.updated)

        val body = JSONObject(StateJson.pushBody(pull.data!!, "Pixel Watch"))
        assertEquals("sync", body.getString("action"))
        assertEquals("keep-me", body.getJSONObject("data").getString("customRemoteFlag"))
        assertEquals("Pixel Watch", body.getString("device"))
    }

    @Test
    fun sleepActionsPreserveUnrelatedFields() {
        val state = StateJson.parseState(remoteBlob)
        val started = SleepActions.startSleep(state, 1710050000000L)
        assertEquals(1710050000000L, started.currentSleepStart)
        assertEquals("keep-me", started.json.getString("customRemoteFlag"))
        val ended = SleepActions.endSleep(started, 1710053600000L)
        assertEquals(null, ended.currentSleepStart)
        assertEquals(3, ended.sleeps().size)
        assertEquals("keep-me", ended.json.getString("customRemoteFlag"))
        val cancelled = SleepActions.cancelSleep(started, 1710051000000L)
        assertEquals(null, cancelled.currentSleepStart)
        assertEquals(2, cancelled.sleeps().size)
        assertFalse(cancelled.json.getString("customRemoteFlag").isEmpty())
    }
}
