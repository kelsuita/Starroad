package com.kelsuita.starroad.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified open-source style (24x24, 2dp rounded stroke) semantic vector icon pack for categories.
 * Maps all 168 Xiaoxing built-in category keys, legacy enum keys, Starroad keys, and custom
 * Chinese/English category keywords to crisp monochrome glyphs tinted inside category badges.
 */
internal object CategoryIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    // ---------------------------------------------------------------- Food & Drink
    val utensils: ImageVector by lazy {
        strokeIcon("utensils") {
            // Fork
            moveTo(5f, 3f); lineTo(5f, 9f)
            moveTo(8f, 3f); lineTo(8f, 9f)
            moveTo(11f, 3f); lineTo(11f, 9f)
            moveTo(5f, 9f); curveTo(5f, 11.2f, 6.3f, 12.5f, 8f, 12.5f)
            curveTo(9.7f, 12.5f, 11f, 11.2f, 11f, 9f)
            moveTo(8f, 12.5f); lineTo(8f, 21f)
            // Knife
            moveTo(18f, 3f); lineTo(18f, 21f)
            moveTo(18f, 3f); curveTo(15.5f, 4.5f, 15f, 8f, 15f, 12f); lineTo(18f, 12f)
        }
    }

    val coffee: ImageVector by lazy {
        strokeIcon("coffee") {
            moveTo(4f, 9f); lineTo(16f, 9f); lineTo(16f, 16f)
            curveTo(16f, 18.8f, 13.8f, 21f, 11f, 21f); lineTo(9f, 21f)
            curveTo(6.2f, 21f, 4f, 18.8f, 4f, 16f); close()
            moveTo(16f, 10f); lineTo(18.5f, 10f)
            curveTo(20f, 10f, 21f, 11.1f, 21f, 12.5f)
            curveTo(21f, 13.9f, 20f, 15f, 18.5f, 15f); lineTo(16f, 15f)
            moveTo(7f, 4f); lineTo(7f, 6f)
            moveTo(10f, 3f); lineTo(10f, 6f)
            moveTo(13f, 4f); lineTo(13f, 6f)
        }
    }

    val cupSoda: ImageVector by lazy {
        strokeIcon("cup_soda") {
            moveTo(6f, 8f); lineTo(18f, 8f); lineTo(16.5f, 20f)
            curveTo(16.4f, 20.6f, 15.9f, 21f, 15.3f, 21f); lineTo(8.7f, 21f)
            curveTo(8.1f, 21f, 7.6f, 20.6f, 7.5f, 20f); close()
            moveTo(5f, 8f); lineTo(19f, 8f)
            moveTo(12f, 8f); lineTo(14f, 3f); lineTo(17f, 3f)
        }
    }

    val apple: ImageVector by lazy {
        strokeIcon("apple") {
            moveTo(12f, 7f)
            curveTo(10f, 5.5f, 6.5f, 6.5f, 5.5f, 9.8f)
            curveTo(4.5f, 13.5f, 6.8f, 19.8f, 9.5f, 20.5f)
            curveTo(10.7f, 20.8f, 11.4f, 20f, 12f, 20f)
            curveTo(12.6f, 20f, 13.3f, 20.8f, 14.5f, 20.5f)
            curveTo(17.2f, 19.8f, 19.5f, 13.5f, 18.5f, 9.8f)
            curveTo(17.5f, 6.5f, 14f, 5.5f, 12f, 7f); close()
            moveTo(12f, 7f); curveTo(12f, 4.8f, 13.5f, 3.3f, 15.5f, 3f)
        }
    }

    val basket: ImageVector by lazy {
        strokeIcon("basket") {
            moveTo(3f, 10f); lineTo(21f, 10f); lineTo(19f, 19f)
            curveTo(18.8f, 20.1f, 17.8f, 21f, 16.7f, 21f); lineTo(7.3f, 21f)
            curveTo(6.2f, 21f, 5.2f, 20.1f, 5f, 19f); close()
            moveTo(7f, 10f); lineTo(10f, 4f)
            moveTo(17f, 10f); lineTo(14f, 4f)
            moveTo(9f, 14f); lineTo(9f, 17f)
            moveTo(12f, 14f); lineTo(12f, 17f)
            moveTo(15f, 14f); lineTo(15f, 17f)
        }
    }

    val wine: ImageVector by lazy {
        strokeIcon("wine") {
            moveTo(8f, 3f); lineTo(16f, 3f); lineTo(16.8f, 8.5f)
            curveTo(17.1f, 11.2f, 14.9f, 13.5f, 12f, 13.5f)
            curveTo(9.1f, 13.5f, 6.9f, 11.2f, 7.2f, 8.5f); close()
            moveTo(12f, 13.5f); lineTo(12f, 21f)
            moveTo(8f, 21f); lineTo(16f, 21f)
            moveTo(7.5f, 8.5f); lineTo(16.5f, 8.5f)
        }
    }

    val cake: ImageVector by lazy {
        strokeIcon("cake") {
            moveTo(4f, 13f); lineTo(20f, 13f); lineTo(20f, 20f)
            curveTo(20f, 20.6f, 19.6f, 21f, 19f, 21f); lineTo(5f, 21f)
            curveTo(4.4f, 21f, 4f, 20.6f, 4f, 20f); close()
            moveTo(4f, 16f); curveTo(6f, 17.5f, 8f, 17.5f, 10f, 16f)
            curveTo(11.3f, 15f, 12.7f, 15f, 14f, 16f)
            curveTo(16f, 17.5f, 18f, 17.5f, 20f, 16f)
            moveTo(8f, 13f); lineTo(8f, 9f)
            moveTo(12f, 13f); lineTo(12f, 9f)
            moveTo(16f, 13f); lineTo(16f, 9f)
            moveTo(12f, 6f); lineTo(12f, 5f)
        }
    }

    // ---------------------------------------------------------------- Transport
    val bus: ImageVector by lazy {
        strokeIcon("bus") {
            moveTo(5f, 6f); curveTo(5f, 4.3f, 6.3f, 3f, 8f, 3f); lineTo(16f, 3f)
            curveTo(17.7f, 3f, 19f, 4.3f, 19f, 6f); lineTo(19f, 17f)
            curveTo(19f, 18.1f, 18.1f, 19f, 17f, 19f); lineTo(7f, 19f)
            curveTo(5.9f, 19f, 5f, 18.1f, 5f, 17f); close()
            moveTo(5f, 11f); lineTo(19f, 11f)
            moveTo(8f, 15f); lineTo(8.5f, 15f)
            moveTo(15.5f, 15f); lineTo(16f, 15f)
            moveTo(7f, 19f); lineTo(7f, 21f)
            moveTo(17f, 19f); lineTo(17f, 21f)
        }
    }

    val car: ImageVector by lazy {
        strokeIcon("car") {
            moveTo(5f, 11f); lineTo(6.8f, 6.3f)
            curveTo(7.1f, 5.5f, 7.9f, 5f, 8.7f, 5f); lineTo(15.3f, 5f)
            curveTo(16.1f, 5f, 16.9f, 5.5f, 17.2f, 6.3f); lineTo(19f, 11f)
            moveTo(3f, 11f); lineTo(21f, 11f); lineTo(21f, 17f)
            curveTo(21f, 17.6f, 20.6f, 18f, 20f, 18f); lineTo(4f, 18f)
            curveTo(3.4f, 18f, 3f, 17.6f, 3f, 17f); close()
            moveTo(6f, 18f); lineTo(6f, 20f)
            moveTo(18f, 18f); lineTo(18f, 20f)
            moveTo(7f, 14.5f); lineTo(8f, 14.5f)
            moveTo(16f, 14.5f); lineTo(17f, 14.5f)
        }
    }

    val train: ImageVector by lazy {
        strokeIcon("train") {
            moveTo(6f, 4f); curveTo(6f, 3.4f, 6.4f, 3f, 7f, 3f); lineTo(17f, 3f)
            curveTo(17.6f, 3f, 18f, 3.4f, 18f, 4f); lineTo(18f, 15f)
            curveTo(18f, 16.7f, 16.7f, 18f, 15f, 18f); lineTo(9f, 18f)
            curveTo(7.3f, 18f, 6f, 16.7f, 6f, 15f); close()
            moveTo(6f, 10f); lineTo(18f, 10f)
            moveTo(12f, 3f); lineTo(12f, 10f)
            moveTo(9f, 14f); lineTo(9.5f, 14f)
            moveTo(14.5f, 14f); lineTo(15f, 14f)
            moveTo(8f, 18f); lineTo(6f, 21f)
            moveTo(16f, 18f); lineTo(18f, 21f)
        }
    }

    val plane: ImageVector by lazy {
        strokeIcon("plane") {
            moveTo(21f, 16f); lineTo(21f, 14f); lineTo(13f, 9f); lineTo(13f, 4.5f)
            curveTo(13f, 3.7f, 12.6f, 3f, 12f, 3f); curveTo(11.4f, 3f, 11f, 3.7f, 11f, 4.5f)
            lineTo(11f, 9f); lineTo(3f, 14f); lineTo(3f, 16f); lineTo(11f, 13.5f)
            lineTo(11f, 18.5f); lineTo(8.5f, 20f); lineTo(8.5f, 21f); lineTo(12f, 20f)
            lineTo(15.5f, 21f); lineTo(15.5f, 20f); lineTo(13f, 18.5f); lineTo(13f, 13.5f); close()
        }
    }

    val fuel: ImageVector by lazy {
        strokeIcon("fuel") {
            moveTo(4f, 21f); lineTo(14f, 21f); lineTo(14f, 5f)
            curveTo(14f, 3.9f, 13.1f, 3f, 12f, 3f); lineTo(6f, 3f)
            curveTo(4.9f, 3f, 4f, 3.9f, 4f, 5f); close()
            moveTo(7f, 7f); lineTo(11f, 7f); lineTo(11f, 11f); lineTo(7f, 11f); close()
            moveTo(14f, 10f); lineTo(17f, 10f); curveTo(18.1f, 10f, 19f, 10.9f, 19f, 12f)
            lineTo(19f, 17f); curveTo(19f, 18.1f, 19.9f, 19f, 21f, 19f)
            moveTo(18f, 4f); lineTo(21f, 7f); lineTo(21f, 12f)
        }
    }

    val bike: ImageVector by lazy {
        strokeIcon("bike") {
            // Left wheel
            moveTo(9f, 16.5f); arcTo(3.5f, 3.5f, 0f, true, true, 2f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 9f, 16.5f)
            // Right wheel
            moveTo(22f, 16.5f); arcTo(3.5f, 3.5f, 0f, true, true, 15f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 22f, 16.5f)
            // Frame
            moveTo(5.5f, 16.5f); lineTo(10f, 9f); lineTo(16f, 9f); lineTo(18.5f, 16.5f)
            moveTo(10f, 9f); lineTo(12f, 16.5f); lineTo(16f, 9f)
            moveTo(15f, 6f); lineTo(18f, 6f)
        }
    }

    val ship: ImageVector by lazy {
        strokeIcon("ship") {
            moveTo(4f, 14f); lineTo(12f, 11f); lineTo(20f, 14f); lineTo(18.5f, 19f)
            lineTo(5.5f, 19f); close()
            moveTo(7f, 12.8f); lineTo(7f, 7f); lineTo(17f, 7f); lineTo(17f, 12.8f)
            moveTo(12f, 7f); lineTo(12f, 3f)
            moveTo(3f, 21f); curveTo(5f, 20f, 7f, 20f, 9f, 21f)
            curveTo(11f, 22f, 13f, 22f, 15f, 21f); curveTo(17f, 20f, 19f, 20f, 21f, 21f)
        }
    }

    val parking: ImageVector by lazy {
        strokeIcon("parking") {
            moveTo(4f, 6f); curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f); lineTo(18f, 4f)
            curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f); lineTo(20f, 18f)
            curveTo(20f, 19.1f, 19.1f, 20f, 18f, 20f); lineTo(6f, 20f)
            curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f); close()
            moveTo(9f, 16f); lineTo(9f, 8f); lineTo(13f, 8f)
            curveTo(14.7f, 8f, 16f, 9.1f, 16f, 10.5f)
            curveTo(16f, 11.9f, 14.7f, 13f, 13f, 13f); lineTo(9f, 13f)
        }
    }

    val truck: ImageVector by lazy {
        strokeIcon("truck") {
            moveTo(2f, 6f); lineTo(15f, 6f); lineTo(15f, 16f); lineTo(2f, 16f); close()
            moveTo(15f, 9f); lineTo(19f, 9f); lineTo(22f, 12.5f); lineTo(22f, 16f); lineTo(15f, 16f)
            moveTo(8.5f, 17.5f); arcTo(2f, 2f, 0f, true, true, 4.5f, 17.5f)
            arcTo(2f, 2f, 0f, true, true, 8.5f, 17.5f)
            moveTo(19.5f, 17.5f); arcTo(2f, 2f, 0f, true, true, 15.5f, 17.5f)
            arcTo(2f, 2f, 0f, true, true, 19.5f, 17.5f)
        }
    }

    // ---------------------------------------------------------------- Shopping
    val shoppingBag: ImageVector by lazy {
        strokeIcon("shopping_bag") {
            moveTo(5f, 8f); lineTo(19f, 8f); lineTo(20f, 20f)
            curveTo(20f, 20.6f, 19.6f, 21f, 19f, 21f); lineTo(5f, 21f)
            curveTo(4.4f, 21f, 4f, 20.6f, 4f, 20f); close()
            moveTo(8.5f, 8f); curveTo(8.5f, 5.2f, 10f, 3.5f, 12f, 3.5f)
            curveTo(14f, 3.5f, 15.5f, 5.2f, 15.5f, 8f)
        }
    }

    val shoppingCart: ImageVector by lazy {
        strokeIcon("shopping_cart") {
            moveTo(3f, 4f); lineTo(6f, 4f); lineTo(8.5f, 15f); lineTo(18.5f, 15f)
            lineTo(20.5f, 7f); lineTo(6.8f, 7f)
            moveTo(10.5f, 19.5f); arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 19.5f)
            arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 19.5f)
            moveTo(18.5f, 19.5f); arcTo(1.5f, 1.5f, 0f, true, true, 15.5f, 19.5f)
            arcTo(1.5f, 1.5f, 0f, true, true, 18.5f, 19.5f)
        }
    }

    val shirt: ImageVector by lazy {
        strokeIcon("shirt") {
            moveTo(9f, 4f); curveTo(9.8f, 5.5f, 11f, 6f, 12f, 6f)
            curveTo(13f, 6f, 14.2f, 5.5f, 15f, 4f); lineTo(20f, 6f)
            lineTo(21.5f, 10.5f); lineTo(18f, 12f); lineTo(17.5f, 10.5f)
            lineTo(17.5f, 20f); lineTo(6.5f, 20f); lineTo(6.5f, 10.5f)
            lineTo(6f, 12f); lineTo(2.5f, 10.5f); lineTo(4f, 6f); close()
        }
    }

    val smartphone: ImageVector by lazy {
        strokeIcon("smartphone") {
            moveTo(7f, 3f); lineTo(17f, 3f); curveTo(17.6f, 3f, 18f, 3.4f, 18f, 4f)
            lineTo(18f, 20f); curveTo(18f, 20.6f, 17.6f, 21f, 17f, 21f); lineTo(7f, 21f)
            curveTo(6.4f, 21f, 6f, 20.6f, 6f, 20f); lineTo(6f, 4f)
            curveTo(6f, 3.4f, 6.4f, 3f, 7f, 3f); close()
            moveTo(11f, 18f); lineTo(13f, 18f)
        }
    }

    val sparkles: ImageVector by lazy {
        strokeIcon("sparkles") {
            moveTo(12f, 3f); lineTo(13.8f, 9.2f); lineTo(20f, 11f)
            lineTo(13.8f, 12.8f); lineTo(12f, 19f); lineTo(10.2f, 12.8f)
            lineTo(4f, 11f); lineTo(10.2f, 9.2f); close()
            moveTo(18.5f, 4f); lineTo(18.5f, 6.5f)
            moveTo(17.2f, 5.2f); lineTo(19.8f, 5.2f)
            moveTo(5.5f, 17f); lineTo(5.5f, 19.5f)
            moveTo(4.2f, 18.2f); lineTo(6.8f, 18.2f)
        }
    }

    val baby: ImageVector by lazy {
        strokeIcon("baby") {
            moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 4f, 12f)
            arcTo(8f, 8f, 0f, true, true, 20f, 12f)
            moveTo(9f, 11f); lineTo(9.2f, 11f)
            moveTo(14.8f, 11f); lineTo(15f, 11f)
            moveTo(9.5f, 15f); curveTo(10.5f, 16.5f, 13.5f, 16.5f, 14.5f, 15f)
            moveTo(12f, 4f); curveTo(11f, 5.5f, 12f, 6.8f, 13.5f, 6.5f)
        }
    }

    val glasses: ImageVector by lazy {
        strokeIcon("glasses") {
            moveTo(9.5f, 14f); arcTo(3.5f, 3.5f, 0f, true, true, 2.5f, 14f)
            arcTo(3.5f, 3.5f, 0f, true, true, 9.5f, 14f)
            moveTo(21.5f, 14f); arcTo(3.5f, 3.5f, 0f, true, true, 14.5f, 14f)
            arcTo(3.5f, 3.5f, 0f, true, true, 21.5f, 14f)
            moveTo(9.5f, 13.5f); curveTo(10.5f, 12.2f, 13.5f, 12.2f, 14.5f, 13.5f)
            moveTo(2.5f, 13f); lineTo(5f, 7f)
            moveTo(21.5f, 13f); lineTo(19f, 7f)
        }
    }

    val sofa: ImageVector by lazy {
        strokeIcon("sofa") {
            moveTo(5f, 11f); lineTo(5f, 7f); curveTo(5f, 5.9f, 5.9f, 5f, 7f, 5f)
            lineTo(17f, 5f); curveTo(18.1f, 5f, 19f, 5.9f, 19f, 7f); lineTo(19f, 11f)
            moveTo(3f, 11f); lineTo(6f, 11f); lineTo(6f, 14f); lineTo(18f, 14f)
            lineTo(18f, 11f); lineTo(21f, 11f); lineTo(21f, 18f); lineTo(3f, 18f); close()
            moveTo(5f, 18f); lineTo(5f, 20f)
            moveTo(19f, 18f); lineTo(19f, 20f)
        }
    }

    val crown: ImageVector by lazy {
        strokeIcon("crown") {
            moveTo(3f, 18f); lineTo(21f, 18f)
            moveTo(4f, 15f); lineTo(3f, 7f); lineTo(8.5f, 11f); lineTo(12f, 5f)
            lineTo(15.5f, 11f); lineTo(21f, 7f); lineTo(20f, 15f); close()
        }
    }

    val tv: ImageVector by lazy {
        strokeIcon("tv") {
            moveTo(3f, 7f); curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f); lineTo(19f, 5f)
            curveTo(20.1f, 5f, 21f, 5.9f, 21f, 7f); lineTo(21f, 16f)
            curveTo(21f, 17.1f, 20.1f, 18f, 19f, 18f); lineTo(5f, 18f)
            curveTo(3.9f, 18f, 3f, 17.1f, 3f, 16f); close()
            moveTo(8f, 21f); lineTo(16f, 21f)
            moveTo(12f, 18f); lineTo(12f, 21f)
        }
    }

    // ---------------------------------------------------------------- Entertainment
    val film: ImageVector by lazy {
        strokeIcon("film") {
            moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(7f, 5f); lineTo(7f, 19f)
            moveTo(17f, 5f); lineTo(17f, 19f)
            moveTo(3f, 12f); lineTo(21f, 12f)
            moveTo(3f, 8.5f); lineTo(7f, 8.5f); moveTo(17f, 8.5f); lineTo(21f, 8.5f)
            moveTo(3f, 15.5f); lineTo(7f, 15.5f); moveTo(17f, 15.5f); lineTo(21f, 15.5f)
        }
    }

    val gamepad: ImageVector by lazy {
        strokeIcon("gamepad") {
            moveTo(6f, 7f); lineTo(18f, 7f)
            curveTo(20.2f, 7f, 21.8f, 9f, 21.4f, 11.3f); lineTo(20.5f, 16.5f)
            curveTo(20.2f, 18f, 18.8f, 18.8f, 17.5f, 18f); lineTo(15f, 16f)
            lineTo(9f, 16f); lineTo(6.5f, 18f)
            curveTo(5.2f, 18.8f, 3.8f, 18f, 3.5f, 16.5f); lineTo(2.6f, 11.3f)
            curveTo(2.2f, 9f, 3.8f, 7f, 6f, 7f); close()
            moveTo(7f, 11.5f); lineTo(10f, 11.5f)
            moveTo(8.5f, 10f); lineTo(8.5f, 13f)
            moveTo(15.5f, 10.5f); lineTo(15.7f, 10.5f)
            moveTo(17.5f, 12.5f); lineTo(17.7f, 12.5f)
        }
    }

    val dumbbell: ImageVector by lazy {
        strokeIcon("dumbbell") {
            moveTo(6f, 12f); lineTo(18f, 12f)
            moveTo(6f, 7f); lineTo(6f, 17f)
            moveTo(18f, 7f); lineTo(18f, 17f)
            moveTo(3f, 9f); lineTo(3f, 15f)
            moveTo(21f, 9f); lineTo(21f, 15f)
        }
    }

    val pawPrint: ImageVector by lazy {
        strokeIcon("paw_print") {
            moveTo(12f, 13f); curveTo(9.5f, 13f, 7.5f, 15.2f, 7.5f, 17.3f)
            curveTo(7.5f, 19f, 9f, 20f, 12f, 20f)
            curveTo(15f, 20f, 16.5f, 19f, 16.5f, 17.3f)
            curveTo(16.5f, 15.2f, 14.5f, 13f, 12f, 13f); close()
            moveTo(7.5f, 9.5f); arcTo(1.5f, 1.8f, 0f, true, true, 4.5f, 9.5f)
            arcTo(1.5f, 1.8f, 0f, true, true, 7.5f, 9.5f)
            moveTo(11f, 6.5f); arcTo(1.5f, 1.8f, 0f, true, true, 8f, 6.5f)
            arcTo(1.5f, 1.8f, 0f, true, true, 11f, 6.5f)
            moveTo(16f, 6.5f); arcTo(1.5f, 1.8f, 0f, true, true, 13f, 6.5f)
            arcTo(1.5f, 1.8f, 0f, true, true, 16f, 6.5f)
            moveTo(19.5f, 9.5f); arcTo(1.5f, 1.8f, 0f, true, true, 16.5f, 9.5f)
            arcTo(1.5f, 1.8f, 0f, true, true, 19.5f, 9.5f)
        }
    }

    val music: ImageVector by lazy {
        strokeIcon("music") {
            moveTo(9f, 18f); lineTo(9f, 6f); lineTo(19f, 4f); lineTo(19f, 16f)
            moveTo(9f, 18f); arcTo(2.5f, 2.5f, 0f, true, true, 4f, 18f)
            arcTo(2.5f, 2.5f, 0f, true, true, 9f, 18f)
            moveTo(19f, 16f); arcTo(2.5f, 2.5f, 0f, true, true, 14f, 16f)
            arcTo(2.5f, 2.5f, 0f, true, true, 19f, 16f)
        }
    }

    val luggage: ImageVector by lazy {
        strokeIcon("luggage") {
            moveTo(6f, 7f); lineTo(18f, 7f); curveTo(19.1f, 7f, 20f, 7.9f, 20f, 9f)
            lineTo(20f, 18f); curveTo(20f, 19.1f, 19.1f, 20f, 18f, 20f); lineTo(6f, 20f)
            curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f); lineTo(4f, 9f)
            curveTo(4f, 7.9f, 4.9f, 7f, 6f, 7f); close()
            moveTo(9f, 7f); lineTo(9f, 4.5f); curveTo(9f, 3.7f, 9.7f, 3f, 10.5f, 3f)
            lineTo(13.5f, 3f); curveTo(14.3f, 3f, 15f, 3.7f, 15f, 4.5f); lineTo(15f, 7f)
            moveTo(9f, 11f); lineTo(9f, 16f)
            moveTo(15f, 11f); lineTo(15f, 16f)
        }
    }

    // ---------------------------------------------------------------- Medical & Education
    val heartPulse: ImageVector by lazy {
        strokeIcon("heart_pulse") {
            moveTo(12f, 20.5f)
            curveTo(6.5f, 16.5f, 3f, 13f, 3f, 8.8f)
            curveTo(3f, 5.8f, 5.3f, 3.8f, 8f, 3.8f)
            curveTo(9.7f, 3.8f, 11.2f, 4.8f, 12f, 6.2f)
            curveTo(12.8f, 4.8f, 14.3f, 3.8f, 16f, 3.8f)
            curveTo(18.7f, 3.8f, 21f, 5.8f, 21f, 8.8f)
            curveTo(21f, 13f, 17.5f, 16.5f, 12f, 20.5f); close()
            moveTo(7.5f, 11.5f); lineTo(9.8f, 11.5f); lineTo(11f, 9f)
            lineTo(13f, 14f); lineTo(14.2f, 11.5f); lineTo(16.5f, 11.5f)
        }
    }

    val pill: ImageVector by lazy {
        strokeIcon("pill") {
            moveTo(10.5f, 5.5f); lineTo(18.5f, 13.5f)
            curveTo(20.2f, 15.2f, 20.2f, 17.8f, 18.5f, 19.5f)
            curveTo(16.8f, 21.2f, 14.2f, 21.2f, 12.5f, 19.5f); lineTo(4.5f, 11.5f)
            curveTo(2.8f, 9.8f, 2.8f, 7.2f, 4.5f, 5.5f)
            curveTo(6.2f, 3.8f, 8.8f, 3.8f, 10.5f, 5.5f); close()
            moveTo(8.5f, 15.5f); lineTo(14.5f, 9.5f)
        }
    }

    val medicalCross: ImageVector by lazy {
        strokeIcon("medical_cross") {
            moveTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 9f); lineTo(21f, 9f)
            lineTo(21f, 15f); lineTo(15f, 15f); lineTo(15f, 21f); lineTo(9f, 21f)
            lineTo(9f, 15f); lineTo(3f, 15f); lineTo(3f, 9f); lineTo(9f, 9f); close()
        }
    }

    val graduationCap: ImageVector by lazy {
        strokeIcon("graduation_cap") {
            moveTo(2f, 10f); lineTo(12f, 5f); lineTo(22f, 10f); lineTo(12f, 15f); close()
            moveTo(6f, 12f); lineTo(6f, 17f)
            curveTo(6f, 18.5f, 8.7f, 20f, 12f, 20f)
            curveTo(15.3f, 20f, 18f, 18.5f, 18f, 17f); lineTo(18f, 12f)
            moveTo(21f, 11f); lineTo(21f, 17f)
        }
    }

    val bookOpen: ImageVector by lazy {
        strokeIcon("book_open") {
            moveTo(2f, 5f); lineTo(9f, 5f); curveTo(10.7f, 5f, 12f, 6.3f, 12f, 8f); lineTo(12f, 20f)
            curveTo(12f, 18.7f, 10.9f, 17.5f, 9.5f, 17.5f); lineTo(2f, 17.5f); close()
            moveTo(22f, 5f); lineTo(15f, 5f); curveTo(13.3f, 5f, 12f, 6.3f, 12f, 8f); lineTo(12f, 20f)
            curveTo(12f, 18.7f, 13.1f, 17.5f, 14.5f, 17.5f); lineTo(22f, 17.5f); close()
        }
    }

    val shield: ImageVector by lazy {
        strokeIcon("shield") {
            moveTo(12f, 3f); lineTo(19.5f, 6f); lineTo(19.5f, 11.5f)
            curveTo(19.5f, 16.2f, 16.3f, 19.6f, 12f, 21f)
            curveTo(7.7f, 19.6f, 4.5f, 16.2f, 4.5f, 11.5f); lineTo(4.5f, 6f); close()
        }
    }

    // ---------------------------------------------------------------- Home & Living
    val home: ImageVector by lazy {
        strokeIcon("home") {
            moveTo(3f, 10.5f); lineTo(12f, 3.5f); lineTo(21f, 10.5f)
            moveTo(5.5f, 9f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 9f)
            moveTo(9.5f, 20f); lineTo(9.5f, 14f); lineTo(14.5f, 14f); lineTo(14.5f, 20f)
        }
    }

    val zap: ImageVector by lazy {
        strokeIcon("zap") {
            moveTo(13f, 2.5f); lineTo(4.5f, 13.5f); lineTo(11.5f, 13.5f)
            lineTo(11f, 21.5f); lineTo(19.5f, 10.5f); lineTo(12.5f, 10.5f); close()
        }
    }

    val droplet: ImageVector by lazy {
        strokeIcon("droplet") {
            moveTo(12f, 3f)
            curveTo(12f, 3f, 6f, 10f, 6f, 14.5f)
            curveTo(6f, 17.8f, 8.7f, 20.5f, 12f, 20.5f)
            curveTo(15.3f, 20.5f, 18f, 17.8f, 18f, 14.5f)
            curveTo(18f, 10f, 12f, 3f, 12f, 3f); close()
        }
    }

    val phone: ImageVector by lazy {
        strokeIcon("phone") {
            moveTo(6.5f, 4f); lineTo(9.5f, 4f); lineTo(11f, 8.5f); lineTo(8.8f, 10f)
            curveTo(10f, 12.4f, 11.6f, 14f, 14f, 15.2f); lineTo(15.5f, 13f)
            lineTo(20f, 14.5f); lineTo(20f, 17.5f)
            curveTo(20f, 19.2f, 18.6f, 20.5f, 16.8f, 20.3f)
            curveTo(10.5f, 19.5f, 4.5f, 13.5f, 3.7f, 7.2f)
            curveTo(3.5f, 5.4f, 4.8f, 4f, 6.5f, 4f); close()
        }
    }

    val wifi: ImageVector by lazy {
        strokeIcon("wifi") {
            moveTo(3f, 9f); curveTo(8f, 4.5f, 16f, 4.5f, 21f, 9f)
            moveTo(6.5f, 12.8f); curveTo(9.5f, 10f, 14.5f, 10f, 17.5f, 12.8f)
            moveTo(10f, 16.5f); curveTo(11.1f, 15.4f, 12.9f, 15.4f, 14f, 16.5f)
            moveTo(12f, 19.5f); lineTo(12.1f, 19.5f)
        }
    }

    val packageBox: ImageVector by lazy {
        strokeIcon("package_box") {
            moveTo(12f, 3f); lineTo(20f, 7.5f); lineTo(20f, 16.5f)
            lineTo(12f, 21f); lineTo(4f, 16.5f); lineTo(4f, 7.5f); close()
            moveTo(4f, 7.5f); lineTo(12f, 12f); lineTo(20f, 7.5f)
            moveTo(12f, 12f); lineTo(12f, 21f)
            moveTo(8f, 5.2f); lineTo(16f, 9.8f)
        }
    }

    val wrench: ImageVector by lazy {
        strokeIcon("wrench") {
            moveTo(14.7f, 6.3f); curveTo(16.3f, 4.7f, 18.6f, 4.4f, 20.3f, 5.3f)
            lineTo(17.5f, 8.1f); lineTo(19f, 9.6f); lineTo(21.8f, 6.8f)
            curveTo(22.7f, 8.5f, 22.4f, 10.8f, 20.8f, 12.4f)
            curveTo(19.2f, 14f, 16.8f, 14.2f, 15f, 13.1f)
            lineTo(7.5f, 20.6f); curveTo(6.7f, 21.4f, 5.3f, 21.4f, 4.5f, 20.6f)
            curveTo(3.7f, 19.8f, 3.7f, 18.4f, 4.5f, 17.6f); lineTo(12f, 10.1f)
            curveTo(10.9f, 8.3f, 11.1f, 5.9f, 12.7f, 4.3f)
        }
    }

    val camera: ImageVector by lazy {
        strokeIcon("camera") {
            moveTo(3f, 8f); curveTo(3f, 6.9f, 3.9f, 6f, 5f, 6f); lineTo(7.5f, 6f)
            lineTo(9f, 4f); lineTo(15f, 4f); lineTo(16.5f, 6f); lineTo(19f, 6f)
            curveTo(20.1f, 6f, 21f, 6.9f, 21f, 8f); lineTo(21f, 18f)
            curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f); lineTo(5f, 20f)
            curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f); close()
            moveTo(15.5f, 13f); arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 13f)
            arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 13f)
        }
    }

    val scissors: ImageVector by lazy {
        strokeIcon("scissors") {
            moveTo(9f, 7f); arcTo(2.5f, 2.5f, 0f, true, true, 4f, 7f)
            arcTo(2.5f, 2.5f, 0f, true, true, 9f, 7f)
            moveTo(9f, 17f); arcTo(2.5f, 2.5f, 0f, true, true, 4f, 17f)
            arcTo(2.5f, 2.5f, 0f, true, true, 9f, 17f)
            moveTo(8.5f, 8.5f); lineTo(20f, 19f)
            moveTo(8.5f, 15.5f); lineTo(20f, 5f)
        }
    }

    // ---------------------------------------------------------------- Finance & Investment
    val trendingUp: ImageVector by lazy {
        strokeIcon("trending_up") {
            moveTo(3f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(21f, 7f)
            moveTo(15f, 7f); lineTo(21f, 7f); lineTo(21f, 13f)
        }
    }

    val landmark: ImageVector by lazy {
        strokeIcon("landmark") {
            moveTo(3f, 9f); lineTo(12f, 4f); lineTo(21f, 9f); close()
            moveTo(5f, 9f); lineTo(5f, 18f)
            moveTo(9.5f, 9f); lineTo(9.5f, 18f)
            moveTo(14.5f, 9f); lineTo(14.5f, 18f)
            moveTo(19f, 9f); lineTo(19f, 18f)
            moveTo(3f, 20f); lineTo(21f, 20f)
        }
    }

    val coins: ImageVector by lazy {
        strokeIcon("coins") {
            moveTo(15f, 10f); arcTo(5.5f, 5.5f, 0f, true, true, 4f, 10f)
            arcTo(5.5f, 5.5f, 0f, true, true, 15f, 10f)
            moveTo(14.5f, 10.5f); curveTo(17.5f, 10.8f, 20f, 13.1f, 20f, 16f)
            curveTo(20f, 19f, 17.5f, 21f, 14.5f, 21f)
            curveTo(12.2f, 21f, 10.2f, 19.6f, 9.4f, 17.6f)
        }
    }

    val gem: ImageVector by lazy {
        strokeIcon("gem") {
            moveTo(6f, 4f); lineTo(18f, 4f); lineTo(21.5f, 9.5f)
            lineTo(12f, 20.5f); lineTo(2.5f, 9.5f); close()
            moveTo(2.5f, 9.5f); lineTo(21.5f, 9.5f)
            moveTo(9f, 4f); lineTo(12f, 20.5f); lineTo(15f, 4f)
        }
    }

    val banknote: ImageVector by lazy {
        strokeIcon("banknote") {
            moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(3f, 18f); close()
            moveTo(14.5f, 12f); arcTo(2.5f, 2.5f, 0f, true, true, 9.5f, 12f)
            arcTo(2.5f, 2.5f, 0f, true, true, 14.5f, 12f)
            moveTo(6f, 12f); lineTo(6.5f, 12f)
            moveTo(17.5f, 12f); lineTo(18f, 12f)
        }
    }

    val creditCard: ImageVector by lazy {
        strokeIcon("credit_card") {
            moveTo(3f, 6f); curveTo(3f, 5.4f, 3.4f, 5f, 4f, 5f); lineTo(20f, 5f)
            curveTo(20.6f, 5f, 21f, 5.4f, 21f, 6f); lineTo(21f, 18f)
            curveTo(21f, 18.6f, 20.6f, 19f, 20f, 19f); lineTo(4f, 19f)
            curveTo(3.4f, 19f, 3f, 18.6f, 3f, 18f); close()
            moveTo(3f, 10f); lineTo(21f, 10f)
            moveTo(7f, 15f); lineTo(11f, 15f)
        }
    }

    // ---------------------------------------------------------------- Social & Business
    val gift: ImageVector by lazy {
        strokeIcon("gift") {
            moveTo(3f, 8f); lineTo(21f, 8f); lineTo(21f, 12f); lineTo(3f, 12f); close()
            moveTo(5f, 12f); lineTo(19f, 12f); lineTo(19f, 20f); lineTo(5f, 20f); close()
            moveTo(12f, 8f); lineTo(12f, 20f)
            moveTo(12f, 8f); curveTo(12f, 5.5f, 10.5f, 4f, 8.8f, 4f)
            curveTo(7.4f, 4f, 6.5f, 4.9f, 6.5f, 6f); curveTo(6.5f, 7.2f, 7.5f, 8f, 9f, 8f)
            moveTo(12f, 8f); curveTo(12f, 5.5f, 13.5f, 4f, 15.2f, 4f)
            curveTo(16.6f, 4f, 17.5f, 4.9f, 17.5f, 6f); curveTo(17.5f, 7.2f, 16.5f, 8f, 15f, 8f)
        }
    }

    val heart: ImageVector by lazy {
        strokeIcon("heart") {
            moveTo(12f, 20.5f)
            curveTo(6.5f, 16.5f, 3f, 13f, 3f, 8.8f)
            curveTo(3f, 5.8f, 5.3f, 3.8f, 8f, 3.8f)
            curveTo(9.7f, 3.8f, 11.2f, 4.8f, 12f, 6.2f)
            curveTo(12.8f, 4.8f, 14.3f, 3.8f, 16f, 3.8f)
            curveTo(18.7f, 3.8f, 21f, 5.8f, 21f, 8.8f)
            curveTo(21f, 13f, 17.5f, 16.5f, 12f, 20.5f); close()
        }
    }

    val store: ImageVector by lazy {
        strokeIcon("store") {
            moveTo(3f, 9f); lineTo(5f, 4f); lineTo(19f, 4f); lineTo(21f, 9f)
            moveTo(3f, 9f); curveTo(3f, 10.7f, 4.3f, 12f, 6f, 12f)
            curveTo(7.7f, 12f, 9f, 10.7f, 9f, 9f)
            curveTo(9f, 10.7f, 10.3f, 12f, 12f, 12f)
            curveTo(13.7f, 12f, 15f, 10.7f, 15f, 9f)
            curveTo(15f, 10.7f, 16.3f, 12f, 18f, 12f)
            curveTo(19.7f, 12f, 21f, 10.7f, 21f, 9f)
            moveTo(5f, 12f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 12f)
            moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
        }
    }

    val briefcase: ImageVector by lazy {
        strokeIcon("briefcase") {
            moveTo(3f, 8f); curveTo(3f, 7.4f, 3.4f, 7f, 4f, 7f); lineTo(20f, 7f)
            curveTo(20.6f, 7f, 21f, 7.4f, 21f, 8f); lineTo(21f, 19f)
            curveTo(21f, 19.6f, 20.6f, 20f, 20f, 20f); lineTo(4f, 20f)
            curveTo(3.4f, 20f, 3f, 19.6f, 3f, 19f); close()
            moveTo(8.5f, 7f); lineTo(8.5f, 5f); curveTo(8.5f, 4.4f, 8.9f, 4f, 9.5f, 4f)
            lineTo(14.5f, 4f); curveTo(15.1f, 4f, 15.5f, 4.4f, 15.5f, 5f); lineTo(15.5f, 7f)
            moveTo(3f, 13f); lineTo(21f, 13f)
        }
    }

    val megaphone: ImageVector by lazy {
        strokeIcon("megaphone") {
            moveTo(3f, 11f); lineTo(18f, 5f); lineTo(18f, 17f); lineTo(3f, 13f); close()
            moveTo(7f, 14f); lineTo(8.5f, 20f); lineTo(11f, 19.3f); lineTo(9.5f, 14.7f)
            moveTo(20.5f, 9f); lineTo(20.5f, 13f)
        }
    }

    val users: ImageVector by lazy {
        strokeIcon("users") {
            moveTo(12.5f, 8.5f); arcTo(3f, 3f, 0f, true, true, 6.5f, 8.5f)
            arcTo(3f, 3f, 0f, true, true, 12.5f, 8.5f)
            moveTo(4f, 20f); curveTo(4f, 16.7f, 6.5f, 14.5f, 9.5f, 14.5f)
            curveTo(12.5f, 14.5f, 15f, 16.7f, 15f, 20f)
            moveTo(16f, 6f); curveTo(17.7f, 6f, 19f, 7.3f, 19f, 9f)
            curveTo(19f, 10.3f, 18.2f, 11.4f, 17f, 11.8f)
            moveTo(17.5f, 15f); curveTo(19.6f, 15.5f, 21f, 17.3f, 21f, 20f)
        }
    }

    val award: ImageVector by lazy {
        strokeIcon("award") {
            moveTo(17f, 9f); arcTo(5f, 5f, 0f, true, true, 7f, 9f)
            arcTo(5f, 5f, 0f, true, true, 17f, 9f)
            moveTo(9f, 13.5f); lineTo(7.5f, 21f); lineTo(12f, 18.5f)
            lineTo(16.5f, 21f); lineTo(15f, 13.5f)
        }
    }

    val receipt: ImageVector by lazy {
        strokeIcon("receipt") {
            moveTo(5f, 3f); lineTo(19f, 3f); lineTo(19f, 21f)
            lineTo(16.5f, 19.2f); lineTo(14f, 21f); lineTo(12f, 19.2f)
            lineTo(10f, 21f); lineTo(7.5f, 19.2f); lineTo(5f, 21f); close()
            moveTo(8.5f, 8f); lineTo(15.5f, 8f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
            moveTo(8.5f, 16f); lineTo(12.5f, 16f)
        }
    }

    // ---------------------------------------------------------------- Transfer / Borrow / System
    val arrowLeftRight: ImageVector by lazy {
        strokeIcon("arrow_left_right") {
            moveTo(4f, 8f); lineTo(20f, 8f); lineTo(16f, 4f)
            moveTo(20f, 16f); lineTo(4f, 16f); lineTo(8f, 20f)
        }
    }

    val scale: ImageVector by lazy {
        strokeIcon("scale") {
            moveTo(12f, 4f); lineTo(12f, 20f)
            moveTo(7f, 20f); lineTo(17f, 20f)
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(5f, 7f); lineTo(2.5f, 13f); lineTo(7.5f, 13f); close()
            moveTo(19f, 7f); lineTo(16.5f, 13f); lineTo(21.5f, 13f); close()
        }
    }

    val rotateCcw: ImageVector by lazy {
        strokeIcon("rotate_ccw") {
            moveTo(4f, 4f); lineTo(4f, 9.5f); lineTo(9.5f, 9.5f)
            moveTo(4.5f, 9.5f); curveTo(5.8f, 5.8f, 9.5f, 3.5f, 13.5f, 4.2f)
            curveTo(17.8f, 5f, 20.6f, 9.1f, 19.8f, 13.5f)
            curveTo(19f, 17.8f, 14.9f, 20.6f, 10.5f, 19.8f)
            curveTo(7.4f, 19.2f, 5f, 16.9f, 4.3f, 14f)
        }
    }

    val tag: ImageVector by lazy {
        strokeIcon("tag") {
            moveTo(3.5f, 11.5f); lineTo(12f, 3f); lineTo(20f, 3f); lineTo(20f, 11f)
            lineTo(11.5f, 19.5f); curveTo(10.7f, 20.3f, 9.3f, 20.3f, 8.5f, 19.5f)
            lineTo(3.5f, 14.5f); curveTo(2.7f, 13.7f, 2.7f, 12.3f, 3.5f, 11.5f); close()
            moveTo(15.5f, 7.5f); lineTo(15.7f, 7.5f)
        }
    }

    /** Canonical picker options shown in CategoryManagePage icon picker grid (48 semantic icons). */
    val pickerChoices: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "utensils" to utensils,
            "coffee" to coffee,
            "cup_soda" to cupSoda,
            "apple" to apple,
            "basket" to basket,
            "wine" to wine,
            "cake" to cake,
            "bus" to bus,
            "car" to car,
            "train" to train,
            "plane" to plane,
            "fuel" to fuel,
            "bike" to bike,
            "ship" to ship,
            "parking" to parking,
            "truck" to truck,
            "shopping_bag" to shoppingBag,
            "shopping_cart" to shoppingCart,
            "shirt" to shirt,
            "smartphone" to smartphone,
            "sparkles" to sparkles,
            "baby" to baby,
            "glasses" to glasses,
            "sofa" to sofa,
            "crown" to crown,
            "tv" to tv,
            "film" to film,
            "gamepad" to gamepad,
            "dumbbell" to dumbbell,
            "paw_print" to pawPrint,
            "music" to music,
            "luggage" to luggage,
            "heart_pulse" to heartPulse,
            "pill" to pill,
            "medical_cross" to medicalCross,
            "graduation_cap" to graduationCap,
            "book_open" to bookOpen,
            "shield" to shield,
            "home" to home,
            "zap" to zap,
            "droplet" to droplet,
            "phone" to phone,
            "wifi" to wifi,
            "package_box" to packageBox,
            "wrench" to wrench,
            "camera" to camera,
            "scissors" to scissors,
            "trending_up" to trendingUp,
            "landmark" to landmark,
            "coins" to coins,
            "gem" to gem,
            "banknote" to banknote,
            "credit_card" to creditCard,
            "gift" to gift,
            "heart" to heart,
            "store" to store,
            "briefcase" to briefcase,
            "megaphone" to megaphone,
            "users" to users,
            "award" to award,
            "receipt" to receipt,
            "arrow_left_right" to arrowLeftRight,
            "scale" to scale,
            "rotate_ccw" to rotateCcw,
            "tag" to tag,
        )
    }

    private val byCanonicalId: Map<String, ImageVector> by lazy { pickerChoices.toMap() }

    /** Exact lookup for every Xiaoxing TypeIconUtil key, TypeEntity.ICON enum, and Starroad seed key. */
    private val exactMap: Map<String, ImageVector> by lazy {
        mapOf(
            // Food
            "餐饮" to utensils, "Food" to utensils, "food" to utensils,
            "早餐" to coffee, "breakfast" to coffee,
            "午餐" to utensils, "lunch" to utensils,
            "晚餐" to utensils, "dinner" to utensils,
            "夜宵" to utensils, "伙食费" to utensils, "小吃" to utensils, "餐饮其它" to utensils,
            "饮料" to cupSoda, "饮料水果" to cupSoda,
            "水果" to apple, "零食" to cake, "snack" to cake, "下午茶" to coffee,
            "买菜原料" to basket, "油盐酱醋" to basket,
            "餐卡充值" to creditCard, "外卖会员" to crown,
            "酒水" to wine, "茶酒咖啡" to coffee,
            // Transport
            "交通" to bus, "Car" to bus, "transport" to bus,
            "公交" to bus, "长途汽车" to bus, "公交卡充值" to bus, "交通其它" to bus,
            "打车" to car, "taxi" to car, "车款车贷" to car, "洗车" to car, "过路过桥" to car,
            "加油" to fuel, "充电" to zap, "停车费" to parking,
            "地铁" to train, "火车" to train, "commute" to train,
            "飞机" to plane, "自行车" to bike, "船舶" to ship,
            "保养维修" to wrench, "罚款赔偿" to receipt, "车险" to shield,
            // Shopping
            "购物" to shoppingBag, "Shopping" to shoppingBag, "shopping" to shoppingBag,
            "生活用品" to shoppingBag, "daily" to shoppingBag, "家居百货" to shoppingBag, "购物其它" to shoppingBag,
            "服饰鞋包" to shirt, "clothing" to shirt,
            "电器" to tv, "电子数码" to smartphone, "digital" to smartphone, "虚拟充值" to smartphone,
            "宝宝用品" to baby, "Baby" to baby,
            "化妆护肤" to sparkles, "烟酒" to wine,
            "软件会员" to crown, "文具玩具" to bookOpen, "报刊书籍" to bookOpen,
            "珠宝首饰" to gem, "家具家纺" to sofa, "保健用品" to pill,
            "摄影文印" to camera, "配眼镜" to glasses,
            // Entertainment
            "娱乐" to gamepad, "Play" to gamepad,
            "电影" to film, "歌舞演出" to film,
            "旅游度假" to luggage, "网游电玩" to gamepad, "麻将棋牌" to gamepad, "聚会玩乐" to gamepad, "娱乐其它" to gamepad,
            "影视会员" to crown, "洗浴足浴" to droplet,
            "运动健身" to dumbbell, "花鸟宠物" to pawPrint,
            "卡拉OK" to music, "KTV" to music, "亲子活动" to baby,
            // Medical & Education
            "医疗" to medicalCross, "医教" to medicalCross, "Medical" to medicalCross,
            "医疗药品" to pill, "挂号门诊" to medicalCross, "养身保健" to heartPulse,
            "疫苗费" to medicalCross, "住院费" to heartPulse, "体检费" to heartPulse,
            "产检费" to heartPulse, "养老院" to shield, "洗牙补牙" to medicalCross,
            "医疗其它" to medicalCross, "医教其它" to medicalCross,
            "教育" to graduationCap, "School" to graduationCap,
            "学杂教材" to bookOpen, "学费" to graduationCap, "培训考试" to graduationCap,
            "幼儿教育" to baby, "家教补习" to bookOpen, "出国留学" to plane,
            "助学贷款" to landmark, "教育其它" to graduationCap,
            // Home & Living
            "居家" to home, "Home" to home, "living" to home,
            "水电燃气" to zap, "utilities" to zap,
            "住宿房租" to home, "rent" to home, "房款房贷" to home, "物业费" to home,
            "居家其它" to home, "生活其它" to home,
            "话费" to phone, "电脑宽带" to wifi,
            "美发美容" to scissors, "材料建材" to wrench, "家政服务" to wrench,
            "快递邮政" to packageBox, "婚纱摄影" to camera, "运货搬家" to truck,
            "手续费" to receipt, "漏记款" to coins,
            // Investment
            "投资" to trendingUp, "Investment" to trendingUp,
            "利息支出" to coins, "保险" to shield, "出资" to banknote,
            "基金" to trendingUp, "股票" to trendingUp, "证券期货" to trendingUp, "投资其它" to trendingUp,
            "P2P" to landmark, "理财产品" to landmark, "投资贷款" to landmark, "银行存款" to landmark,
            "数字货币" to coins, "外汇" to coins,
            "不动产" to home, "贵金属" to gem, "收藏品" to gem,
            // Social
            "人情" to gift, "Money" to gift,
            "礼金红包" to gift, "物品" to gift, "人情其它" to gift,
            "孝敬" to heart, "给予" to heart, "慈善捐款" to heart,
            "请客" to utensils, "代付款" to creditCard,
            // Business
            "生意" to store, "Store" to store,
            "进货采购" to shoppingCart, "人工支出" to users, "材料辅助" to wrench,
            "办公费用" to briefcase, "交通运输" to truck, "工程付款" to wrench,
            "运营费" to tag, "会务费" to users, "营销广告" to megaphone,
            "店面租金" to store, "注册登记" to receipt, "生意其它" to store,
            // Income
            "收入" to banknote, "Income" to banknote, "income" to banknote,
            "工资薪水" to banknote, "salary" to banknote, "paycheck" to banknote,
            "兼职外快" to briefcase, "part_time" to briefcase,
            "营业收入" to store, "红包" to gift, "利息" to coins, "interest" to coins,
            "销售款" to megaphone, "退款返款" to rotateCcw, "报销款" to receipt,
            "福利补贴" to gift, "应收款" to banknote, "生活费" to banknote,
            "奖金" to award, "bonus" to award, "礼金" to gift, "租金" to home,
            "工程款" to wrench, "赔付款" to coins, "其它" to coins,
            // Transfer / Borrow / System
            "转账" to arrowLeftRight, "Transfer" to arrowLeftRight, "transfer" to arrowLeftRight,
            "账户互转" to arrowLeftRight, "信用还款" to creditCard, "repay" to creditCard,
            "理财买入" to trendingUp, "理财赎回" to trendingUp,
            "借贷" to scale, "Borrow" to scale, "借入" to scale, "借出" to scale, "还款" to creditCard, "收款" to banknote,
            "系统" to receipt, "system" to receipt, "余额变更" to scale, "balance" to scale,
            "退款" to rotateCcw, "refund" to rotateCcw, "账单分期" to creditCard, "installment" to creditCard,
            // Legacy Starroad picker keys
            "accounting" to receipt, "wallet" to banknote, "bank_card" to creditCard,
            "store" to store, "tags" to tag, "members" to users, "book" to bookOpen,
            "notes" to receipt, "date" to receipt, "refresh" to arrowLeftRight, "chart" to trendingUp,
        )
    }

    private val keywordRules: List<Pair<List<String>, ImageVector>> by lazy {
        listOf(
            listOf("早", "咖啡", "茶", "拿铁", "瑞幸", "星巴克") to coffee,
            listOf("奶茶", "饮", "可乐", "果汁", "水吧") to cupSoda,
            listOf("酒", "烟", "啤") to wine,
            listOf("果", "苹", "橙", "西瓜") to apple,
            listOf("零食", "甜品", "蛋糕", "面包", "烘焙") to cake,
            listOf("菜", "生鲜", "超市", "粮油", "调料") to basket,
            listOf("餐", "饭", "面", "粉", "外卖", "烧烤", "火锅", "请客", "吃", "宵") to utensils,
            listOf("地铁", "高铁", "火车", "轻轨", "通勤") to train,
            listOf("机票", "飞机", "航空") to plane,
            listOf("油", "汽") to fuel,
            listOf("停车") to parking,
            listOf("单车", "自行", "骑行", "电驴") to bike,
            listOf("船", "渡") to ship,
            listOf("打车", "滴滴", "出租", "车", "过路") to car,
            listOf("公交", "大巴", "交通") to bus,
            listOf("衣", "鞋", "包", "帽", "裤", "裙", "服饰") to shirt,
            listOf("手机", "电脑", "数码", "平板", "耳机", "相机", "充值", "电子") to smartphone,
            listOf("电器", "电视", "冰箱", "空调", "洗衣机") to tv,
            listOf("化妆", "护肤", "美容", "香水", "口红") to sparkles,
            listOf("理发", "美发", "剪发") to scissors,
            listOf("眼镜", "隐形") to glasses,
            listOf("猫", "狗", "宠", "花鸟") to pawPrint,
            listOf("宝宝", "母婴", "亲子", "孩子", "童", "幼") to baby,
            listOf("电影", "影院", "演出", "话剧", "音乐会") to film,
            listOf("游戏", "电玩", "Steam", "棋牌", "麻将", "玩", "娱乐") to gamepad,
            listOf("歌", "KTV", "ktv", "音乐") to music,
            listOf("健身", "运动", "球", "游泳", "跑") to dumbbell,
            listOf("旅", "酒店", "度假", "门票", "景区") to luggage,
            listOf("药", "保健") to pill,
            listOf("医", "医院", "门诊", "体检", "牙", "疫苗", "诊") to medicalCross,
            listOf("学", "考", "培训", "课", "教") to graduationCap,
            listOf("书", "文具", "教材", "杂志") to bookOpen,
            listOf("电费", "水电", "燃气", "充电", "电") to zap,
            listOf("水费", "洗浴", "足浴") to droplet,
            listOf("房", "租", "物业", "居家", "宿") to home,
            listOf("家具", "家纺", "沙发", "床") to sofa,
            listOf("话费", "流量", "通信") to phone,
            listOf("宽带", "网费", "WiFi", "wifi") to wifi,
            listOf("快递", "邮", "寄") to packageBox,
            listOf("搬家", "货运", "物流") to truck,
            listOf("修", "建材", "装修", "家政", "工程", "材料") to wrench,
            listOf("摄影", "照", "印") to camera,
            listOf("会员", "VIP", "vip", "订阅") to crown,
            listOf("险", "社保", "医保") to shield,
            listOf("股", "基金", "期货", "理财", "投资") to trendingUp,
            listOf("银行", "存款", "贷") to landmark,
            listOf("金", "珠宝", "首饰", "钻", "收藏") to gem,
            listOf("红包", "礼", "礼物", "送礼", "人情", "福利") to gift,
            listOf("孝", "捐", "爱", "慈善") to heart,
            listOf("店", "商", "营业", "生意") to store,
            listOf("进货", "采购") to shoppingCart,
            listOf("购物", "百货", "日用", "淘宝", "京东", "拼多多", "买") to shoppingBag,
            listOf("办公", "兼职", "外快", "工作") to briefcase,
            listOf("广告", "营销", "推广", "销售") to megaphone,
            listOf("人工", "会务", "员工", "团建") to users,
            listOf("奖金", "奖", "分红") to award,
            listOf("退款", "退货", "返款", "返现") to rotateCcw,
            listOf("工资", "薪", "收入", "生活费", "报销", "收款") to banknote,
            listOf("还款", "信用", "卡", "分期") to creditCard,
            listOf("转", "互转") to arrowLeftRight,
            listOf("借", "债", "余额") to scale,
            listOf("息", "币", "外汇", "税", "手续", "赔") to coins,
        )
    }

    /**
     * Resolves a semantic icon by:
     * 1. Explicit canonical ID (`"utensils"`, etc.)
     * 2. Exact match on `iconKey`, `smallName`, or `bigName` (covers all 168 Xiaoxing built-ins)
     * 3. Keyword match on `smallName`, `iconKey`, or `bigName`
     * 4. Fallback by `detailType`
     */
    fun resolve(
        iconKey: String? = null,
        smallName: String? = null,
        bigName: String? = null,
        detailType: Int = 0,
    ): ImageVector {
        val k = iconKey?.trim().orEmpty()
        if (k.isNotEmpty()) {
            byCanonicalId[k]?.let { return it }
            exactMap[k]?.let { return it }
        }
        val sn = smallName?.trim().orEmpty()
        if (sn.isNotEmpty()) {
            exactMap[sn]?.let { return it }
        }
        for (candidate in listOf(sn, k)) {
            if (candidate.isEmpty()) continue
            for ((keywords, vector) in keywordRules) {
                if (keywords.any { candidate.contains(it, ignoreCase = true) }) {
                    return vector
                }
            }
        }
        val bn = bigName?.trim().orEmpty()
        if (bn.isNotEmpty()) {
            exactMap[bn]?.let { return it }
            for ((keywords, vector) in keywordRules) {
                if (keywords.any { bn.contains(it, ignoreCase = true) }) {
                    return vector
                }
            }
        }
        return when (detailType) {
            1 -> banknote
            2 -> arrowLeftRight
            3 -> scale
            4 -> receipt
            else -> shoppingBag
        }
    }
}
