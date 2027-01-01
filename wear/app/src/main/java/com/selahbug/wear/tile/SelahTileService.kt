package com.selahbug.wear.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.selahbug.shared.NapPredictor
import com.selahbug.shared.TimeFormat
import com.selahbug.wear.MainActivity
import com.selahbug.wear.data.PrefsStateStore

class SelahTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val store = PrefsStateStore(this)
        val state = store.load()
        val now = System.currentTimeMillis()
        val sleeping = state.currentSleepStart != null
        val title = if (sleeping) "Sleeping" else "Awake"
        val detail = if (sleeping) {
            "Started ${TimeFormat.timeOfDay(state.currentSleepStart!!)}"
        } else {
            val prediction = NapPredictor.predict(state, now)
            val next = prediction.nextNapAt
            when {
                next == null -> "Log a sleep to predict"
                next > now -> "Next Nap ${TimeFormat.timeOfDay(next)}"
                else -> "Next Nap: ready now"
            }
        }

        val launch = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(MainActivity::class.java.name)
                    .build()
            )
            .build()
        val clickable = ModifiersBuilders.Clickable.Builder()
            .setOnClick(launch)
            .setId("open_app")
            .build()

        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(clickable).build())
            .addContent(
                Text.Builder(this, "Selah Bug")
                    .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                    .setColor(argb(0xFFC08B92.toInt()))
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder().setHeight(dp(6f)).build()
            )
            .addContent(
                Text.Builder(this, title)
                    .setTypography(Typography.TYPOGRAPHY_TITLE2)
                    .setColor(argb(0xFFF8F1F2.toInt()))
                    .build()
            )
            .addContent(
                Text.Builder(this, detail)
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .setColor(argb(0xFFC08B92.toInt()))
                    .build()
            )
            .build()

        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(
                        LayoutElementBuilders.Layout.Builder().setRoot(column).build()
                    )
                    .build()
            )
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(timeline)
            .setFreshnessIntervalMillis(60_000)
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(
            ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build()
        )
    }

    companion object {
        private const val RESOURCES_VERSION = "1"

        fun requestUpdate(context: Context) {
            getUpdater(context).requestUpdate(SelahTileService::class.java)
        }
    }
}
