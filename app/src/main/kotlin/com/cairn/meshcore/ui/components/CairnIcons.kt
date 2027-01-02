package com.cairn.meshcore.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Geometric stroke icons modeled after CAIRN's icon set (`docs/Cairn_Firmware_Manual_Dark/index.html`).
 */
object CairnIcons {

    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = null,
            fillAlpha = 1f,
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathData
        )
    }

    val Home: ImageVector by lazy {
        strokeIcon("CairnHome") {
            strokePath {
                moveTo(3f, 11.5f); lineTo(12f, 4f); lineTo(21f, 11.5f)
                moveTo(5.5f, 10f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 10f)
                moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
            }
        }
    }

    val Chat: ImageVector by lazy {
        strokeIcon("CairnChat") {
            strokePath {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f)
                lineTo(5f, 20f); lineTo(5f, 16f); lineTo(4f, 16f); close()
            }
        }
    }

    val Nodes: ImageVector by lazy {
        strokeIcon("CairnNodes") {
            strokePath {
                // 3 mesh nodes connected by lines
                moveTo(6f, 4.1f); arcTo(2.4f, 2.4f, 0f, true, true, 5.99f, 4.1f)
                moveTo(18f, 6.6f); arcTo(2.4f, 2.4f, 0f, true, true, 17.99f, 6.6f)
                moveTo(9f, 15.6f); arcTo(2.4f, 2.4f, 0f, true, true, 8.99f, 15.6f)
                moveTo(8.3f, 7f); lineTo(15.7f, 8.6f)
                moveTo(6.7f, 8.8f); lineTo(8.3f, 15.7f)
                moveTo(16.3f, 10.7f); lineTo(10.7f, 16.3f)
            }
        }
    }

    val Radio: ImageVector by lazy {
        strokeIcon("CairnRadio") {
            strokePath {
                moveTo(2f, 12f); lineTo(6f, 12f); lineTo(8.5f, 6f); lineTo(12.5f, 18f)
                lineTo(15.5f, 9f); lineTo(17.5f, 12f); lineTo(22f, 12f)
            }
        }
    }

    val MapGps: ImageVector by lazy {
        strokeIcon("CairnMapGps") {
            strokePath {
                moveTo(12f, 5.5f); arcTo(6.5f, 6.5f, 0f, true, true, 11.99f, 5.5f)
                moveTo(12f, 10f); arcTo(2f, 2f, 0f, true, true, 11.99f, 10f)
                moveTo(12f, 2f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 22f)
                moveTo(2f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(22f, 12f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("CairnSettings") {
            strokePath {
                moveTo(12f, 8.8f); arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 8.8f)
                moveTo(12f, 5f); arcTo(7f, 7f, 0f, true, true, 11.99f, 5f)
                moveTo(12f, 2f); lineTo(12f, 5f)
                moveTo(12f, 19f); lineTo(12f, 22f)
                moveTo(2f, 12f); lineTo(5f, 12f)
                moveTo(19f, 12f); lineTo(22f, 12f)
                moveTo(4.9f, 4.9f); lineTo(7f, 7f)
                moveTo(17f, 17f); lineTo(19.1f, 19.1f)
                moveTo(4.9f, 19.1f); lineTo(7f, 17f)
                moveTo(17f, 7f); lineTo(19.1f, 4.9f)
            }
        }
    }

    val Power: ImageVector by lazy {
        strokeIcon("CairnPower") {
            strokePath {
                moveTo(12f, 3f); lineTo(12f, 11f)
                moveTo(7f, 6.5f); arcTo(7f, 7f, 0f, true, false, 17f, 6.5f)
            }
        }
    }

    val Bluetooth: ImageVector by lazy {
        strokeIcon("CairnBluetooth") {
            strokePath {
                moveTo(7f, 7.5f); lineTo(17f, 16.5f); lineTo(12f, 21f); lineTo(12f, 3f)
                lineTo(17f, 7.5f); lineTo(7f, 16.5f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        strokeIcon("CairnWifi") {
            strokePath {
                moveTo(3f, 9f); quadTo(12f, 3f, 21f, 9f)
                moveTo(6f, 12.5f); quadTo(12f, 8f, 18f, 12.5f)
                moveTo(9f, 16f); quadTo(12f, 13.5f, 15f, 16f)
                moveTo(12f, 19f); lineTo(12.01f, 19f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        strokeIcon("CairnPalette") {
            strokePath {
                moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, false, 20.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, false, false, 12f, 3.5f)
                moveTo(8.5f, 11f); lineTo(8.51f, 11f)
                moveTo(11.5f, 7.5f); lineTo(11.51f, 7.5f)
                moveTo(15.5f, 9f); lineTo(15.51f, 9f)
            }
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("CairnInfo") {
            strokePath {
                moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 11f); lineTo(12f, 16.5f)
                moveTo(12f, 7.8f); lineTo(12f, 8.2f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("CairnBell") {
            strokePath {
                moveTo(18f, 16f); lineTo(18f, 11f)
                arcTo(6f, 6f, 0f, false, false, 6f, 11f)
                lineTo(6f, 16f); lineTo(4f, 18f); lineTo(20f, 18f); close()
                moveTo(10f, 18f); arcTo(2f, 2f, 0f, false, false, 14f, 18f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("CairnShield") {
            strokePath {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16f, 15.8f, 19.5f, 12f, 21f)
                curveTo(8.2f, 19.5f, 5f, 16f, 5f, 11.5f)
                lineTo(5f, 6f); close()
            }
        }
    }

    val Clock: ImageVector by lazy {
        strokeIcon("CairnClock") {
            strokePath {
                moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15.5f, 14f)
            }
        }
    }

    val Screen: ImageVector by lazy {
        strokeIcon("CairnScreen") {
            strokePath {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(4f, 16f); close()
                moveTo(8f, 19.5f); lineTo(16f, 19.5f)
                moveTo(12f, 16f); lineTo(12f, 19.5f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("CairnRefresh") {
            strokePath {
                moveTo(19.5f, 12f); arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
                moveTo(19.5f, 4.5f); lineTo(19.5f, 8.5f); lineTo(15.5f, 8.5f)
            }
        }
    }

    val Backup: ImageVector by lazy {
        strokeIcon("CairnBackup") {
            strokePath {
                moveTo(5f, 4f); lineTo(16f, 4f); lineTo(19f, 7f); lineTo(19f, 20f); lineTo(5f, 20f); close()
                moveTo(8f, 4f); lineTo(8f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
                moveTo(8f, 14f); lineTo(16f, 14f); lineTo(16f, 20f); lineTo(8f, 20f); close()
            }
        }
    }

    val Mail: ImageVector by lazy {
        strokeIcon("CairnMail") {
            strokePath {
                moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 18f); lineTo(4f, 18f); close()
                moveTo(4f, 7f); lineTo(12f, 13f); lineTo(20f, 7f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("CairnGlobe") {
            strokePath {
                moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(3.8f, 12f); lineTo(20.2f, 12f)
                moveTo(12f, 3.5f); curveTo(15f, 7f, 15f, 17f, 12f, 20.5f)
                moveTo(12f, 3.5f); curveTo(9f, 7f, 9f, 17f, 12f, 20.5f)
            }
        }
    }

    val Document: ImageVector by lazy {
        strokeIcon("CairnDocument") {
            strokePath {
                moveTo(6f, 3.5f); lineTo(15f, 3.5f); lineTo(18.5f, 7f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                moveTo(9f, 11f); lineTo(15.5f, 11f)
                moveTo(9f, 14.5f); lineTo(15.5f, 14.5f)
                moveTo(9f, 18f); lineTo(13f, 18f)
            }
        }
    }
}
