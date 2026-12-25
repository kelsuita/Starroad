package com.kelsuita.starroad.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.sync.ReminderNotifications

abstract class BaseStarroadTileService(
    private val deepRoute: String,
    private val requestCode: Int,
) : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(ReminderNotifications.EXTRA_OPEN_ROUTE, deepRoute)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}

class DetailCreateTileService : BaseStarroadTileService("detail_create", 3101)

class DetailTemplateTileService : BaseStarroadTileService("template_list", 3102)

class SearchTileService : BaseStarroadTileService("detail_search", 3103)
